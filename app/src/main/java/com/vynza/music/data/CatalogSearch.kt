package com.vynza.music.data

import com.vynza.music.data.model.Song
import java.text.Normalizer
import java.util.Locale

internal fun searchSongs(songs: List<Song>, query: String): List<Song> {
    fun normalized(value: String) = Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)
    val terms = normalized(query).trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (terms.isEmpty()) return songs
    return songs.filter { song ->
        val text = normalized(listOfNotNull(song.title, song.artistName, song.albumTitle, song.genre).joinToString(" "))
        terms.all { it in text }
    }
}
