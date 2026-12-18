package com.vynza.music.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.vynza.music.data.Downloads
import com.vynza.music.data.SessionStore
import com.vynza.music.data.api.ApiClient
import com.vynza.music.data.model.*
import com.vynza.music.playback.PlaybackService
import com.vynza.music.playback.PlaybackSync
import com.vynza.music.playback.restoreQueue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import retrofit2.Response

class ListenerViewModel(app: Application) : AndroidViewModel(app) {
    private val store = SessionStore(app)
    private val downloads = Downloads(app)
    private val api get() = ApiClient.apiService
    private var token: String? = store.read()
    private val bearer get() = token?.let { "Bearer $it" }

    var songs by mutableStateOf<List<Song>>(emptyList())
        private set
    var downloaded by mutableStateOf<List<Song>>(emptyList())
        private set
    var favorites by mutableStateOf<List<Song>>(emptyList())
        private set
    var playlists by mutableStateOf<List<Playlist>>(emptyList())
        private set
    var recent by mutableStateOf<List<Long>>(emptyList())
        private set
    var discovery by mutableStateOf(Discovery(emptyList(), emptyList()))
        private set
    var user by mutableStateOf<User?>(null)
        private set
    var selectedPlaylist by mutableStateOf<Playlist?>(null)
        private set
    var saved by mutableStateOf<PlaybackSnapshot?>(null)
        private set
    var loading by mutableStateOf(true)
        private set
    var working by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var downloading by mutableStateOf<Long?>(null)
        private set
    var offline by mutableStateOf(false)
        private set
    val conflict = PlaybackSync.conflict

    private var controller: MediaController? = null
    private val connection = MediaController.Builder(app,
        SessionToken(app, ComponentName(app, PlaybackService::class.java))).buildAsync()
    var now by mutableStateOf(NowPlaying())
        private set
    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = readPlayer()
        override fun onPlayerError(error: PlaybackException) {
            message = "Lagu gagal diputar. Periksa koneksi atau pilih unduhan."
        }
    }

    init {
        connection.addListener({
            try {
                controller = connection.get().also { it.addListener(playerListener) }
                readPlayer()
            } catch (_: Exception) {
                message = "Pemutar belum bisa tersambung."
            }
        }, ContextCompat.getMainExecutor(app))
        viewModelScope.launch {
            while (true) {
                readPlayer()
                delay(350)
            }
        }
        refresh()
    }

    fun refresh() {
        if (working) return
        action {
            loading = true
            try {
                downloaded = withContext(Dispatchers.IO) { downloads.list() }
                try {
                    songs = api.getSongs().list()
                    offline = false
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { offline = true }
                if (!offline) {
                    val auth = bearer
                    if (auth != null) {
                        val me = api.me(auth)
                        if (me.code() == 401) signOut() else user = me.value()
                    }
                    loadAccount()
                }
            } finally { loading = false }
        }
    }

    fun signIn(email: String, password: String, name: String?) = action {
        val response = if (name == null) api.login(LoginRequest(email, password))
        else api.register(RegisterRequest(name, email, password))
        val account = response.value()
        store.write(account.token)
        token = account.token
        user = account.user
        loadAccount()
    }

    fun updateProfile(name: String, photo: String) = action {
        user = api.profile(requireAccount(), ProfileRequest(name, photo)).value()
    }

    fun signOut() {
        store.clear()
        token = null
        controller?.stop()
        controller?.clearMediaItems()
        user = null
        favorites = emptyList()
        playlists = emptyList()
        recent = emptyList()
        discovery = Discovery(emptyList(), emptyList())
        saved = null
        selectedPlaylist = null
    }

    fun toggleFavorite(song: Song) = action {
        val auth = requireAccount()
        if (favorites.any { it.id == song.id }) api.removeFavorite(auth, song.id).requireSuccess()
        else api.addFavorite(auth, song.id).requireSuccess()
        favorites = api.getFavorites(auth).list()
        discovery = api.discovery(auth).value()
    }

    fun createPlaylist(title: String) = action {
        val auth = requireAccount()
        api.createPlaylist(auth, CreatePlaylist(title)).value()
        playlists = api.playlists(auth).list()
    }

    fun openPlaylist(id: Long) = action { selectedPlaylist = api.playlist(requireAccount(), id).value() }
    fun closePlaylist() { selectedPlaylist = null }

    fun changePlaylist(playlist: Playlist, song: Song, remove: Boolean = false) = action {
        val auth = requireAccount()
        if (remove) api.removeFromPlaylist(auth, playlist.id, song.id).requireSuccess()
        else api.addToPlaylist(auth, playlist.id, SongRequest(song.id)).requireSuccess()
        if (selectedPlaylist?.id == playlist.id) selectedPlaylist = api.playlist(auth, playlist.id).value()
        message = if (remove) "Lagu dikeluarkan dari playlist." else "Lagu ditambahkan ke playlist."
    }

    fun toggleDownload(song: Song) {
        if (downloading != null) return
        downloading = song.id
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    if (downloads.contains(song.id)) downloads.remove(song.id) else downloads.add(song)
                }
                downloaded = withContext(Dispatchers.IO) { downloads.list() }
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { message = "Unduhan gagal. Periksa koneksi dan penyimpanan." }
            finally { downloading = null }
        }
    }

    fun resumeShared() = action {
        val session = token ?: error("Masuk untuk melanjutkan dari perangkat lain.")
        val snapshot = PlaybackSync.load(session)
        saved = snapshot
        if (snapshot == null) {
            message = "Belum ada posisi tersimpan."
            return@action
        }
        val queue = restoreQueue(snapshot, if (offline) downloaded else songs + downloaded)
        if (queue.isEmpty()) {
            message = "Lagu tersimpan sudah tidak tersedia di katalog."
            return@action
        }
        PlaybackSync.accept(session, snapshot)
        play(queue, 0, (snapshot.position * 1000).toLong())
    }

    fun play(queue: List<Song>, index: Int, position: Long = 0) {
        val player = controller
        if (player == null) {
            message = "Pemutar sedang bersiap."
            return
        }
        if (index !in queue.indices) return
        val items = queue.map(::mediaItem)
        player.setMediaItems(items, index, position.coerceAtLeast(0))
        player.prepare()
        player.play()
    }

    fun togglePlay() {
        val player = controller ?: return
        if (player.playWhenReady) player.pause()
        else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0)
            if (player.playbackState == Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }
    fun previous() { controller?.seekToPrevious() }
    fun next() { controller?.seekToNextMediaItem() }
    fun seek(ms: Long) { controller?.seekTo(ms) }
    fun shuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun repeat() {
        val player = controller ?: return
        player.repeatMode = if (player.repeatMode == Player.REPEAT_MODE_ONE) {
            Player.REPEAT_MODE_OFF
        } else {
            Player.REPEAT_MODE_ONE
        }
    }
    fun dismissMessage() { message = null }

    private fun mediaItem(song: Song): MediaItem {
        val metadata = MediaMetadata.Builder().setTitle(song.title).setArtist(song.artistName)
            .setAlbumTitle(song.albumTitle).setArtworkUri(ApiClient.artwork(song.coverUrl)?.let(Uri::parse)).build()
        return MediaItem.Builder().setMediaId(song.id.toString()).setMediaMetadata(metadata).build()
    }

    private suspend fun loadAccount() {
        val auth = bearer
        if (auth == null) {
            discovery = api.discovery(null).value()
            return
        }
        favorites = api.getFavorites(auth).list()
        playlists = api.playlists(auth).list()
        recent = api.history(auth).list()
        discovery = api.discovery(auth).value()
        token?.let { saved = PlaybackSync.load(it) }
    }

    private fun requireAccount() = bearer ?: error("Masuk untuk menggunakan fitur ini.")

    private fun action(block: suspend () -> Unit) {
        if (working) return
        working = true
        viewModelScope.launch {
            try { block() }
            catch (e: CancellationException) { throw e }
            catch (e: HttpException) {
                message = when (e.code()) {
                    401 -> "Sesi atau data masuk tidak valid."
                    409 -> "Data sudah dipakai. Coba nama atau email lain."
                    429 -> "Terlalu banyak percobaan. Coba lagi sebentar."
                    else -> "Server VYNZA tidak dapat memproses permintaan."
                }
            }
            catch (e: IllegalStateException) { message = e.message ?: "Permintaan tidak dapat diproses." }
            catch (_: Exception) { message = "Koneksi ke VYNZA terputus. Coba lagi." }
            finally { working = false }
        }
    }

    private fun readPlayer() {
        val player = controller ?: return
        val item = player.currentMediaItem
        now = if (item == null) NowPlaying() else NowPlaying(
            id = item.mediaId.toLongOrNull(),
            title = item.mediaMetadata.title.toString(),
            artist = item.mediaMetadata.artist?.toString().orEmpty(),
            cover = item.mediaMetadata.artworkUri?.toString(),
            playing = player.playWhenReady,
            buffering = player.playbackState == Player.STATE_BUFFERING,
            position = player.currentPosition.coerceAtLeast(0),
            duration = player.duration.takeIf { it != C.TIME_UNSET }?.coerceAtLeast(0) ?: 0,
            next = player.hasNextMediaItem(),
            shuffle = player.shuffleModeEnabled,
            repeat = player.repeatMode == Player.REPEAT_MODE_ONE
        )
    }

    override fun onCleared() {
        controller?.removeListener(playerListener)
        MediaController.releaseFuture(connection)
    }
}

data class NowPlaying(
    val id: Long? = null, val title: String = "", val artist: String = "", val cover: String? = null,
    val playing: Boolean = false, val buffering: Boolean = false, val position: Long = 0,
    val duration: Long = 0, val next: Boolean = false, val shuffle: Boolean = false, val repeat: Boolean = false
)

private fun Response<*>.requireSuccess() { if (!isSuccessful) throw HttpException(this) }
private fun <T> Response<T>.value(): T { requireSuccess(); return body() ?: error("Respons VYNZA kosong.") }
private fun <T> Response<List<T>>.list(): List<T> { requireSuccess(); return body().orEmpty() }
