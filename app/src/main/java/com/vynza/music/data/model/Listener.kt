package com.vynza.music.data.model

import com.google.gson.annotations.SerializedName

data class RegisterRequest(val username: String, val email: String, val password: String)
data class ProfileRequest(val username: String, @SerializedName("avatar_url") val avatarUrl: String)
data class SongRequest(@SerializedName("song_id") val songId: Long)
data class CreatePlaylist(val title: String, val description: String = "")
data class Playlist(val id: Long, val title: String, val description: String?, val songs: List<Song>?)
data class Discovery(val trending: List<Long>, val recommended: List<Long>)
data class PlaybackSnapshot(
    @SerializedName("song_id") val songId: Long,
    val position: Double,
    val queue: List<Long>?,
    val revision: Long
)
