package com.vynza.music.data

import android.content.Context
import android.util.AtomicFile
import com.google.gson.Gson
import com.vynza.music.BuildConfig
import com.vynza.music.data.api.ApiClient
import com.vynza.music.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

class Downloads(context: Context) {
    private val directory = File(context.filesDir, "downloads-" +
        java.util.UUID.nameUUIDFromBytes(BuildConfig.API_URL.encodeToByteArray())).apply { mkdirs() }
    private val gson = Gson()

    fun file(id: Long) = File(directory, "$id.audio")
    private fun metadata(id: Long) = AtomicFile(File(directory, "$id.json"))

    fun contains(id: Long) = file(id).length() > 0
    fun list(): List<Song> = directory.listFiles().orEmpty()
        .filter { it.extension == "json" }
        .mapNotNull { entry ->
            val id = entry.nameWithoutExtension.toLongOrNull() ?: return@mapNotNull null
            if (!contains(id)) return@mapNotNull null
            runCatching { gson.fromJson(metadata(id).readFully().decodeToString(), Song::class.java) }.getOrNull()
        }
        .sortedBy { it.title.lowercase() }

    suspend fun add(song: Song) = withContext(Dispatchers.IO) {
        if (contains(song.id)) return@withContext
        val destination = AtomicFile(file(song.id))
        val request = Request.Builder().url(ApiClient.streamUrl(song.id)).build()
        val info = metadata(song.id)
        ApiClient.http.newCall(request).execute().use { response ->
            val body = response.body ?: error("Empty download")
            check(response.code == 200 && body.contentType()?.type in setOf("audio", "application"))
            val output = destination.startWrite()
            try {
                val length = body.contentLength()
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                body.byteStream().use { input ->
                    while (true) {
                        ensureActive()
                        val size = input.read(buffer)
                        if (size < 0) break
                        total += size
                        check(total <= MAX_BYTES) { "Track exceeds the download limit" }
                        output.write(buffer, 0, size)
                    }
                }
                check(total > 0 && (length < 0 || length == total)) { "Incomplete download" }
                val details = info.startWrite()
                try {
                    details.write(gson.toJson(song).encodeToByteArray())
                    info.finishWrite(details)
                } catch (e: Exception) {
                    info.failWrite(details)
                    throw e
                }
                destination.finishWrite(output)
            } catch (e: Exception) {
                destination.failWrite(output)
                throw e
            }
        }
    }

    fun remove(id: Long) {
        AtomicFile(file(id)).delete()
        metadata(id).delete()
    }

    private companion object { const val MAX_BYTES = 128L * 1024 * 1024 }
}
