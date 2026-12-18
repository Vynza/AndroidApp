package com.vynza.music.playback

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.vynza.music.data.Downloads
import com.vynza.music.data.SessionStore
import com.vynza.music.data.api.ApiClient
import com.vynza.music.data.model.PlaybackSnapshot
import com.vynza.music.data.model.SongRequest
import com.vynza.music.ui.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var player: ExoPlayer
    private lateinit var store: SessionStore
    private var session: MediaSession? = null
    private var playedMillis = 0L
    private var trackedSong: Long? = null
    private var recorded = false
    private var wasPlaying = false

    override fun onCreate() {
        super.onCreate()
        store = SessionStore(this)
        val dataSource = DefaultDataSource.Factory(this, OkHttpDataSource.Factory(ApiClient.http))
        player = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        val openApp = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val downloads = Downloads(this)
        val callback = object : MediaSession.Callback {
            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: List<MediaItem>
            ): ListenableFuture<List<MediaItem>> {
                if (controller.packageName != packageName) {
                    return Futures.immediateFailedFuture(SecurityException("Only VYNZA can load tracks"))
                }
                val tracks = mutableListOf<MediaItem>()
                for (item in mediaItems) {
                    val id = item.mediaId.toLongOrNull()?.takeIf { it > 0 }
                        ?: return Futures.immediateFailedFuture(IllegalArgumentException("Invalid track ID"))
                    val uri = if (downloads.contains(id)) Uri.fromFile(downloads.file(id))
                    else Uri.parse(ApiClient.streamUrl(id))
                    tracks.add(item.buildUpon().setUri(uri).build())
                }
                return Futures.immediateFuture(tracks)
            }
        }
        session = MediaSession.Builder(this, player).setSessionActivity(openApp).setCallback(callback).build()
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                playedMillis = 0
                trackedSong = mediaItem?.mediaId?.toLongOrNull()
                recorded = false
                if (player.playWhenReady && wasPlaying) save()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (wasPlaying && !isPlaying && !player.playWhenReady) save()
                wasPlaying = isPlaying
            }
        })
        serviceScope.launch {
            var nextSave = 0L
            while (isActive) {
                delay(1_000)
                if (!player.isPlaying) continue
                playedMillis += 1_000
                val id = trackedSong
                val token = store.read()
                if (token != null && id != null && !recorded && playedMillis >= 3_000) {
                    recorded = true
                    launch {
                        request {
                            val response = ApiClient.apiService.recordPlay("Bearer $token", SongRequest(id))
                            if (!response.isSuccessful && trackedSong == id) recorded = false
                        }
                    }
                }
                val now = android.os.SystemClock.elapsedRealtime()
                if (now >= nextSave) {
                    save()
                    nextSave = now + 10_000
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo) = session

    override fun onDestroy() {
        serviceScope.cancel()
        session?.release()
        player.release()
        session = null
        super.onDestroy()
    }

    private fun save() {
        val token = store.read() ?: return
        val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val queue = (player.currentMediaItemIndex + 1 until player.mediaItemCount)
            .take(200).mapNotNull { player.getMediaItemAt(it).mediaId.toLongOrNull() }
        val state = PlaybackSnapshot(id, player.currentPosition.coerceAtLeast(0) / 1000.0, queue, 0)
        serviceScope.launch { request { PlaybackSync.save(token, state) } }
    }

    private suspend fun request(block: suspend () -> Unit) {
        try { block() } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { /* Later checkpoints can retry when the connection returns. */ }
    }
}
