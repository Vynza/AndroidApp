package com.vynza.music.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
internal fun MiniPlayer(model: ListenerViewModel, onExpand: () -> Unit) {
    val track = model.now
    Surface(tonalElevation = 6.dp) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).clickable(onClickLabel = "Buka pemutar", onClick = onExpand)
                .padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Cover(track.cover, Modifier.size(44.dp), 8)
                Column(Modifier.padding(horizontal = 10.dp)) {
                    Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                    Text(track.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                }
            }
            PlayerButton(if (track.playing) "Jeda" else "Putar", if (track.playing) "Ⅱ" else "▶", model::togglePlay)
            PlayerButton("Berikutnya", "⏭", model::next, track.next)
        }
    }
}

@Composable
internal fun PlayerScreen(model: ListenerViewModel, modifier: Modifier, onClose: () -> Unit) {
    val track = model.now
    var scrub by remember(track.id) { mutableStateOf<Float?>(null) }
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.ArrowBack, "Tutup pemutar") }
            Text("Sedang diputar", style = MaterialTheme.typography.titleMedium)
        }
        Cover(track.cover, Modifier.widthIn(max = 380.dp).fillMaxWidth().aspectRatio(1f), 24)
        Text(track.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(track.artist, style = MaterialTheme.typography.bodyLarge)
        if (track.buffering) LinearProgressIndicator(Modifier.fillMaxWidth())
        Slider(value = scrub ?: (track.position.toFloat() / track.duration.coerceAtLeast(1)).coerceIn(0f, 1f),
            onValueChange = { scrub = it }, enabled = track.duration > 0,
            onValueChangeFinished = { scrub?.let { model.seek((it * track.duration).toLong()) }; scrub = null },
            modifier = Modifier.semantics { contentDescription = "Posisi lagu" })
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(timeLabel(scrub?.let { (it * track.duration).toLong() } ?: track.position))
            Text(timeLabel(track.duration))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            PlayerButton("Sebelumnya", "⏮", model::previous)
            FilledIconButton(onClick = model::togglePlay, modifier = Modifier.size(60.dp)
                .semantics { contentDescription = if (track.playing) "Jeda" else "Putar" }) {
                Text(if (track.playing) "Ⅱ" else "▶", style = MaterialTheme.typography.headlineSmall)
            }
            PlayerButton("Berikutnya", "⏭", model::next, track.next)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FilterChip(track.shuffle, model::shuffle, label = { Text("Acak") })
            FilterChip(track.repeat, model::repeat, label = { Text("Ulang satu") })
        }
    }
}

@Composable
private fun PlayerButton(label: String, glyph: String, action: () -> Unit, enabled: Boolean = true) {
    IconButton(onClick = action, enabled = enabled, modifier = Modifier.semantics { contentDescription = label }) {
        Text(glyph, style = MaterialTheme.typography.titleLarge)
    }
}

private fun timeLabel(milliseconds: Long): String {
    val seconds = milliseconds.coerceAtLeast(0) / 1000
    return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60)
}
