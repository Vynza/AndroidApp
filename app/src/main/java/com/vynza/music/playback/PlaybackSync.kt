package com.vynza.music.playback

import com.vynza.music.data.api.ApiClient
import com.vynza.music.data.model.PlaybackSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object PlaybackSync {
    private val mutex = Mutex()
    private var owner: String? = null
    private var revision: Long? = null
    private var blocked = false
    private val _conflict = MutableStateFlow(false)
    val conflict = _conflict.asStateFlow()

    suspend fun load(token: String): PlaybackSnapshot? = mutex.withLock {
        selectAccount(token)
        read(token)
    }

    suspend fun accept(token: String, snapshot: PlaybackSnapshot) = mutex.withLock {
        selectAccount(token)
        revision = snapshot.revision
        blocked = false
        _conflict.value = false
    }

    suspend fun save(token: String, snapshot: PlaybackSnapshot) = mutex.withLock {
        selectAccount(token)
        if (blocked) return@withLock
        if (revision == null) read(token)
        val response = ApiClient.apiService.savePlayback(
            "Bearer $token", snapshot.copy(revision = revision ?: return@withLock)
        )
        if (response.code() == 409) {
            blocked = true
            _conflict.value = true
        } else if (response.isSuccessful) {
            revision = response.body()?.revision
        }
    }

    private fun selectAccount(token: String) {
        if (owner == token) return
        owner = token
        revision = null
        blocked = false
        _conflict.value = false
    }

    private suspend fun read(token: String): PlaybackSnapshot? {
        val response = ApiClient.apiService.playback("Bearer $token")
        check(response.isSuccessful) { "Playback sync is unavailable" }
        val saved = response.body()
        if (revision != null && revision != (saved?.revision ?: 0L)) {
            blocked = true
            _conflict.value = true
        }
        revision = saved?.revision ?: 0
        return saved
    }
}
