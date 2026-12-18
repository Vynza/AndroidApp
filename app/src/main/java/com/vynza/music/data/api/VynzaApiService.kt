package com.vynza.music.data.api

import com.vynza.music.data.model.*
import retrofit2.Response
import retrofit2.http.*

interface VynzaApiService {

    @POST("auth/login")
    suspend fun login(@Body req: LoginRequest): Response<AuthResponse>

    @GET("songs")
    suspend fun getSongs(
        @Query("search") search: String? = null,
        @Query("genre") genre: String? = null
    ): Response<List<Song>>

    @GET("artists")
    suspend fun getArtists(): Response<List<Artist>>

    @GET("favorites")
    suspend fun getFavorites(@Header("Authorization") token: String): Response<List<Song>>

    @POST("favorites/{songId}")
    suspend fun addFavorite(
        @Header("Authorization") token: String,
        @Path("songId") songId: Long
    ): Response<Map<String, String>>

    @DELETE("favorites/{songId}")
    suspend fun removeFavorite(
        @Header("Authorization") token: String,
        @Path("songId") songId: Long
    ): Response<Map<String, String>>

    @POST("auth/register")
    suspend fun register(@Body request: RegisterRequest): Response<AuthResponse>

    @GET("auth/me")
    suspend fun me(@Header("Authorization") token: String): Response<User>

    @PUT("profile")
    suspend fun profile(@Header("Authorization") token: String, @Body request: ProfileRequest): Response<User>

    @GET("discovery")
    suspend fun discovery(@Header("Authorization") token: String?): Response<Discovery>

    @GET("history")
    suspend fun history(@Header("Authorization") token: String): Response<List<Long>>

    @POST("history")
    suspend fun recordPlay(@Header("Authorization") token: String, @Body song: SongRequest): Response<Void>

    @GET("playback")
    suspend fun playback(@Header("Authorization") token: String): Response<PlaybackSnapshot>

    @PUT("playback")
    suspend fun savePlayback(@Header("Authorization") token: String, @Body state: PlaybackSnapshot): Response<PlaybackSnapshot>

    @GET("playlists")
    suspend fun playlists(@Header("Authorization") token: String): Response<List<Playlist>>

    @POST("playlists")
    suspend fun createPlaylist(@Header("Authorization") token: String, @Body playlist: CreatePlaylist): Response<Playlist>

    @GET("playlists/{id}")
    suspend fun playlist(@Header("Authorization") token: String, @Path("id") id: Long): Response<Playlist>

    @POST("playlists/{id}/songs")
    suspend fun addToPlaylist(@Header("Authorization") token: String, @Path("id") id: Long, @Body song: SongRequest): Response<Void>

    @DELETE("playlists/{id}/songs/{song}")
    suspend fun removeFromPlaylist(@Header("Authorization") token: String, @Path("id") id: Long,
        @Path("song") song: Long): Response<Void>
}
