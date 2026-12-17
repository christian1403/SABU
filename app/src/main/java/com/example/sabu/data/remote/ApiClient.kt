package com.example.sabu.data.remote

import com.example.sabu.BuildConfig
import com.example.sabu.data.SessionManager
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        encodeDefaults = true
        coerceInputValues = true
    }

    fun create(session: SessionManager, baseUrl: String = BuildConfig.API_BASE_URL): SabuApiService {
        val okHttp = OkHttpClient.Builder()
            .addInterceptor { chain ->
                val builder = chain.request().newBuilder()
                    .header("Accept", "application/json")
                val token = session.token
                token?.let { builder.header("Authorization", "Bearer $it") }
                val response = chain.proceed(builder.build())
                if (response.code == 401 && token != null) session.expire(token)
                response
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

    fun mediaClient(session: SessionManager, baseUrl: String = BuildConfig.API_BASE_URL): OkHttpClient {
        val apiHost = baseUrl.toHttpUrlOrNull()?.host
        return OkHttpClient.Builder()
            .addInterceptor { chain ->
                val request = chain.request()
                val token = session.token
                if (token == null || request.url.host != apiHost) return@addInterceptor chain.proceed(request)
                chain.proceed(request.newBuilder().header("Authorization", "Bearer $token").build())
            }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
    }
}
