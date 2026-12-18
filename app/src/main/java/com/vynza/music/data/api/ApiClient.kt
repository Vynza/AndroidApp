package com.vynza.music.data.api

import com.vynza.music.BuildConfig
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {
    val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    private val baseUrl by lazy {
        check(BuildConfig.API_URL.isNotBlank()) { "API URL is missing from this build." }
        BuildConfig.API_URL.toHttpUrl()
    }

    val apiService: VynzaApiService by lazy {
        Retrofit.Builder().baseUrl(baseUrl).client(http)
            .addConverterFactory(GsonConverterFactory.create())
            .build().create(VynzaApiService::class.java)
    }

    fun streamUrl(songId: Long) = baseUrl.resolve("songs/$songId/stream").toString()

    fun artwork(url: String?): String? {
        if (url.isNullOrBlank()) return null
        if (url.startsWith("https://")) return url
        if (url.startsWith("/") && !url.startsWith("//")) return baseUrl.resolve(url)?.toString()
        return null
    }
}
