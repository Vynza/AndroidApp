package com.vynza.music.playback

import com.vynza.music.data.model.PlaybackSnapshot
import com.vynza.music.data.model.Song

fun restoreQueue(snapshot: PlaybackSnapshot, catalog: List<Song>): List<Song> {
    val byId = catalog.associateBy(Song::id)
    val current = byId[snapshot.songId] ?: return emptyList()
    return listOf(current) + snapshot.queue.orEmpty().take(200).mapNotNull(byId::get)
}
