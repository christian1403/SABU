package com.example.sabu.data.remote

import com.example.sabu.BuildConfig
import com.example.sabu.data.SessionManager
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

/** Pembuat Retrofit untuk API Laravel. Base URL diatur lewat `API_BASE_URL` di app/build.gradle.kts. */
object ApiClient {

    val json = Json {
        ignoreUnknownKeys = true // Laravel sering mengirim field tambahan (created_at, dst.)
        explicitNulls = false    // field null tidak dikirim (mis. fcm_token sebelum Firebase dipasang)
        encodeDefaults = true    // nilai default tetap dikirim (mis. platform = "android")
        coerceInputValues = true
    }

    fun create(session: SessionManager, baseUrl: String = BuildConfig.API_BASE_URL): SabuApiService {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                    // Tanpa header ini Laravel bisa membalas redirect HTML, bukan JSON.
                    .header("Accept", "application/json")
                session.token?.let { builder.header("Authorization", "Bearer $it") }
                chain.proceed(builder.build())
            }
            .apply {
                if (BuildConfig.DEBUG) {
                    addInterceptor(HttpLoggingInterceptor().apply {
                        level = HttpLoggingInterceptor.Level.BODY
                        redactHeader("Authorization")
                    })
                }
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(okHttp)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(SabuApiService::class.java)
    }
}
