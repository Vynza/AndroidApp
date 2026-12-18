package com.vynza.music.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.vynza.music.data.api.ApiClient
import com.vynza.music.data.model.Playlist
import com.vynza.music.data.model.Song
import com.vynza.music.data.searchSongs

private val Midnight = Color(0xFF09090B)
private val Panel = Color(0xFF171420)
private val Violet = Color(0xFFA78BFA)
private val TextMuted = Color(0xFFB8B2C3)
private val Palette = darkColorScheme(
    primary = Violet, onPrimary = Color(0xFF200F40), primaryContainer = Color(0xFF392463),
    onPrimaryContainer = Color(0xFFF2E9FF), background = Midnight, surface = Panel,
    onBackground = Color(0xFFF9F6FA), onSurface = Color(0xFFF9F6FA), onSurfaceVariant = TextMuted
)

private enum class Destination(val title: String, val icon: ImageVector) {
    Home("Beranda", Icons.Default.Home), Search("Cari", Icons.Default.Search),
    Library("Koleksi", Icons.Default.Favorite), Account("Akun", Icons.Default.Person)
}

@Composable
fun VynzaApp(model: ListenerViewModel) {
    MaterialTheme(colorScheme = Palette) {
        var page by rememberSaveable { mutableStateOf(Destination.Home) }
        var query by rememberSaveable { mutableStateOf("") }
        var expandedPlayer by rememberSaveable { mutableStateOf(false) }
        var playlistSong by remember { mutableStateOf<Song?>(null) }
        var newPlaylist by rememberSaveable { mutableStateOf(false) }
        val snackbar = remember { SnackbarHostState() }
        val conflict by model.conflict.collectAsStateWithLifecycle()
        LaunchedEffect(model.message) {
            val message = model.message ?: return@LaunchedEffect
            snackbar.showSnackbar(message)
            model.dismissMessage()
        }
        BackHandler(expandedPlayer || model.selectedPlaylist != null || page != Destination.Home) {
            when {
                expandedPlayer -> expandedPlayer = false
                model.selectedPlaylist != null -> model.closePlaylist()
                else -> page = Destination.Home
            }
        }
        Scaffold(
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                if (!expandedPlayer) Column {
                    if (model.now.id != null) MiniPlayer(model, onExpand = { expandedPlayer = true })
                    NavigationBar(containerColor = Panel) {
                        Destination.entries.forEach { tab ->
                            NavigationBarItem(selected = tab == page, onClick = {
                                model.closePlaylist()
                                page = tab
                            }, icon = { Icon(tab.icon, contentDescription = null) }, label = { Text(tab.title) })
                        }
                    }
                }
            }
        ) { padding ->
            if (expandedPlayer && model.now.id != null) {
                PlayerScreen(model, Modifier.padding(padding)) { expandedPlayer = false }
                return@Scaffold
            }
            val catalog = if (model.offline) model.downloaded else model.songs
            val results = remember(query, catalog) { searchSongs(catalog, query) }
            val selected = model.selectedPlaylist
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding)
                    .background(Brush.verticalGradient(listOf(Color(0xFF221539), Midnight, Midnight))),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selected != null) IconButton(onClick = model::closePlaylist) {
                            Icon(Icons.Default.ArrowBack, "Kembali")
                        }
                        Text(selected?.title ?: if (page == Destination.Home) "VYNZA" else page.title,
                            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = model::refresh, enabled = !model.working) {
                            Icon(Icons.Default.Refresh, "Muat ulang")
                        }
                    }
                    if (model.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (model.offline) Text("Offline · hanya lagu yang diunduh", color = Violet)
                }
                if (selected != null) {
                    val tracks = selected.songs.orEmpty().filter { song -> !model.offline || model.downloaded.any { it.id == song.id } }
                    item {
                        if (!selected.description.isNullOrBlank()) Text(selected.description, color = TextMuted)
                        if (tracks.isEmpty()) Text("Playlist ini belum berisi lagu yang bisa diputar.")
                    }
                    items(tracks, key = Song::id) { song ->
                        SongRow(model, song, { model.play(tracks, tracks.indexOf(song)) }, { playlistSong = song },
                            { model.changePlaylist(selected, song, remove = true) })
                    }
                } else when (page) {
                    Destination.Home -> {
                        item {
                            val headline = model.user?.let { "Halo, " + it.username } ?: "Jelajahi musik"
                            Text(headline, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            if (model.saved != null || conflict) {
                                if (conflict) Text("Posisi berubah di perangkat lain.", color = Violet)
                                FilledTonalButton(onClick = model::resumeShared, enabled = !model.working) { Text("Lanjutkan dari akun") }
                            }
                        }
                        val byId = catalog.associateBy(Song::id)
                        val recent = model.recent.mapNotNull(byId::get)
                        val recommends = model.discovery.recommended.mapNotNull(byId::get)
                        val trending = model.discovery.trending.mapNotNull(byId::get)
                        if (recent.isNotEmpty()) item { Rail("Baru diputar", recent, model::play) }
                        if (recommends.isNotEmpty()) item { Rail("Untuk kamu", recommends, model::play) }
                        if (trending.isNotEmpty()) item { Rail("Tren minggu ini", trending, model::play) }
                        if (recent.isEmpty() && recommends.isEmpty() && trending.isEmpty() && catalog.isNotEmpty()) {
                            val picks = catalog.sortedByDescending { it.playCount }.take(8)
                            item { Rail("Paling sering diputar", picks, model::play) }
                        }
                        item { SectionTitle(if (model.offline) "Unduhan" else "Katalog lagu") }
                        if (catalog.isEmpty() && !model.loading) item { Text("Belum ada lagu yang tersedia.") }
                        items(catalog, key = Song::id) { song ->
                            SongRow(model, song, { model.play(catalog, catalog.indexOf(song)) }, { playlistSong = song })
                        }
                    }
                    Destination.Search -> {
                        item {
                            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(),
                                leadingIcon = { Icon(Icons.Default.Search, null) },
                                label = { Text("Lagu, artis, album atau genre") }, singleLine = true)
                            if (results.isEmpty() && !model.loading) Text("Lagu tidak ditemukan.", color = TextMuted)
                        }
                        items(results, key = Song::id) { song ->
                            SongRow(model, song, { model.play(results, results.indexOf(song)) }, { playlistSong = song })
                        }
                    }
                    Destination.Library -> {
                        val local = model.downloaded
                        val liked = model.favorites.filter { !model.offline || local.any { song -> song.id == it.id } }
                        item { SectionTitle("Unduhan") }
                        if (local.isEmpty()) item { Text("Gunakan menu lagu untuk mengunduh.", color = TextMuted) }
                        items(local, key = { "download-" + it.id }) { song ->
                            SongRow(model, song, { model.play(local, local.indexOf(song)) }, { playlistSong = song })
                        }
                        item { SectionTitle("Favorit") }
                        if (liked.isEmpty()) item { Text("Belum ada lagu favorit.", color = TextMuted) }
                        items(liked, key = { "favorite-" + it.id }) { song ->
                            SongRow(model, song, { model.play(liked, liked.indexOf(song)) }, { playlistSong = song })
                        }
                        item {
                            SectionTitle("Playlist")
                            if (model.user == null) TextButton(onClick = { page = Destination.Account }) { Text("Masuk ke akun") }
                            else Button(onClick = { newPlaylist = true }, enabled = !model.working) { Text("Playlist baru") }
                        }
                        items(model.playlists, key = { "playlist-" + it.id }) { list ->
                            Surface(shape = RoundedCornerShape(14.dp), color = Panel,
                                onClick = { model.openPlaylist(list.id) }, enabled = !model.working) {
                                Text(list.title, modifier = Modifier.fillMaxWidth().padding(16.dp))
                            }
                        }
                    }
                    Destination.Account -> item { AccountScreen(model) }
                }
            }
        }
        if (newPlaylist) {
            PlaylistNameDialog(onClose = { newPlaylist = false }, onSave = {
                model.createPlaylist(it)
                newPlaylist = false
            })
        }
        playlistSong?.let { song ->
            PlaylistPicker(song, model.playlists, onClose = { playlistSong = null }, onPick = {
                model.changePlaylist(it, song)
                playlistSong = null
            })
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
}

@Composable
private fun Rail(title: String, tracks: List<Song>, play: (List<Song>, Int, Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle(title)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(tracks.take(12), key = Song::id) { song ->
                Column(Modifier.width(132.dp).clip(RoundedCornerShape(16.dp))
                    .clickable { play(tracks, tracks.indexOf(song), 0) }) {
                    Cover(ApiClient.artwork(song.coverUrl), Modifier.size(132.dp), 16)
                    Spacer(Modifier.height(6.dp))
                    Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                    Text(song.artistName.orEmpty(), color = TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SongRow(model: ListenerViewModel, song: Song, play: () -> Unit, pick: () -> Unit, remove: (() -> Unit)? = null) {
    var menu by remember { mutableStateOf(false) }
    val cached = model.downloaded.any { it.id == song.id }
    val liked = model.favorites.any { it.id == song.id }
    val active = song.id == model.now.id
    Surface(shape = RoundedCornerShape(14.dp), color = if (active) Color(0xFF392463) else Panel) {
        Row(Modifier.fillMaxWidth().heightIn(min = 70.dp).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable(onClick = play).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(ApiClient.artwork(song.coverUrl), Modifier.size(46.dp), 9)
                Column(Modifier.padding(horizontal = 10.dp)) {
                    Text(song.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val subtitle = listOfNotNull(song.artistName?.takeIf(String::isNotBlank),
                        song.albumTitle?.takeIf(String::isNotBlank)).joinToString(" · ")
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextMuted,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (cached) Text("↓", color = Violet)
            if (liked) Icon(Icons.Default.Favorite, "Favorit", tint = Violet, modifier = Modifier.size(16.dp))
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Opsi " + song.title) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(if (cached) "Hapus unduhan" else "Unduh lagu") },
                        enabled = model.downloading == null && (cached || !model.offline),
                        onClick = { menu = false; model.toggleDownload(song) })
                    DropdownMenuItem(text = { Text(if (liked) "Hapus dari favorit" else "Tambah ke favorit") },
                        enabled = model.user != null && !model.working && !model.offline,
                        onClick = { menu = false; model.toggleFavorite(song) })
                    DropdownMenuItem(text = { Text("Tambahkan ke playlist") },
                        enabled = model.playlists.isNotEmpty() && !model.working && !model.offline,
                        onClick = { menu = false; pick() })
                    if (remove != null) DropdownMenuItem(text = { Text("Keluarkan dari playlist") },
                        enabled = !model.working && !model.offline, onClick = { menu = false; remove() })
                }
            }
        }
    }
}

@Composable
internal fun Cover(url: String?, modifier: Modifier, radius: Int) {
    Box(modifier.clip(RoundedCornerShape(radius.dp)).background(
        Brush.linearGradient(listOf(Color(0xFF452775), Color(0xFF211333)))),
        contentAlignment = Alignment.Center) {
        Icon(Icons.Default.PlayArrow, null, tint = Violet.copy(alpha = .65f), modifier = Modifier.fillMaxSize(.38f))
        if (!url.isNullOrBlank()) AsyncImage(model = url, contentDescription = null,
            modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
    }
}
