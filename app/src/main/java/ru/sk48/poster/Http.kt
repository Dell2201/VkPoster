package ru.sk48.poster

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** One shared HTTP client for VK API, photo upload and DeepSeek. */
object Http {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(120, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()
}
