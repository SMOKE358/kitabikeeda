package com.kitabikeeda.app.data.remote

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

object HttpClient {
    const val USER_AGENT = "Kitabikeeda/1.0 (Android; Open-Access Book Reader)"

    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .addInterceptor { chain ->
                val req = chain.request().newBuilder()
                    .header("User-Agent", USER_AGENT)
                    .build()
                chain.proceed(req)
            }
            .build()
    }

    suspend fun getString(url: String, accept: String? = null): String = withContext(Dispatchers.IO) {
        val builder = Request.Builder().url(url).get()
        if (!accept.isNullOrBlank()) {
            builder.header("Accept", accept)
        }
        client.newCall(builder.build()).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}: ${response.message} for $url")
            }
            response.body?.string() ?: throw IOException("Empty response body from $url")
        }
    }
}
