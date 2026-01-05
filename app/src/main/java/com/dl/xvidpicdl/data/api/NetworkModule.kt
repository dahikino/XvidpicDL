package com.dl.xvidpicdl.data.api

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

object NetworkModule {

    // FxTwitter API
    private const val FXTWITTER_API_URL = "https://api.fxtwitter.com/"

    // TikWM API
    private const val TIKWM_API_URL = "https://www.tikwm.com/api/"

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        encodeDefaults = true
    }

    private val loggingInterceptor = HttpLoggingInterceptor().apply {
        level = HttpLoggingInterceptor.Level.BODY
    }

    private val okHttpClient = OkHttpClient.Builder()
        .addInterceptor(loggingInterceptor)
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    // Retrofit pour FxTwitter
    private val fxTwitterRetrofit = Retrofit.Builder()
        .baseUrl(FXTWITTER_API_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    // Retrofit pour TikWM
    private val tikWmRetrofit = Retrofit.Builder()
        .baseUrl(TIKWM_API_URL)
        .client(okHttpClient)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    val fxTwitterApi: FxTwitterApi = fxTwitterRetrofit.create(FxTwitterApi::class.java)
    val tikWmApi: TikWmApi = tikWmRetrofit.create(TikWmApi::class.java)

    val downloadClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
}
