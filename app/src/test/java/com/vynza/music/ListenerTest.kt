package com.vynza.music

import com.vynza.music.data.model.PlaybackSnapshot
import com.vynza.music.data.model.Song
import com.vynza.music.playback.restoreQueue
import com.vynza.music.data.searchSongs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ListenerTest {
    private val one = Song(1, "Électric Sunset", 1, "CyberPulse", 1, "Neon Horizon",
        14, "Synthwave", "", "", 0)
    private val two = one.copy(id = 2, title = "Cybernetic Highway", genre = "Electronic")
    private val three = one.copy(id = 3, title = "Raindrops", artistName = null, albumTitle = null)
    private val catalog = listOf(one, two, three)

    @Test fun searchMatchesAlbumAndTitleAcrossAccents() {
        assertEquals(listOf(one), searchSongs(catalog, " neon   electric "))
        assertEquals(listOf(one, two), searchSongs(catalog, "Neon Horizon"))
        assertEquals(catalog, searchSongs(catalog, " "))
        assertTrue(searchSongs(catalog, "not available").isEmpty())
    }

    @Test fun resumeSkipsRemovedSongsAndPreservesOrder() {
        val snapshot = PlaybackSnapshot(2, 8.0, listOf(3, 999, 1, 3), 4)
        assertEquals(listOf(two, three, one, three), restoreQueue(snapshot, catalog))
        assertTrue(restoreQueue(snapshot.copy(songId = 999), catalog).isEmpty())
    }
}
