package com.example.sabu.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class User(
    val id: Long,
    val name: String,
    val email: String,
    val username: String? = null,
    val role: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

@Serializable
data class ApiEnvelope<T>(
    val success: Boolean = true,
    val message: String? = null,
    val data: T? = null,
    val meta: PageMeta? = null,
)

@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
    @SerialName("device_name") val deviceName: String,
    val platform: String = PLATFORM_ANDROID,
    @SerialName("fcm_token") val fcmToken: String? = null,
)

@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    @SerialName("password_confirmation") val passwordConfirmation: String,
    @SerialName("device_name") val deviceName: String,
    val username: String? = null,
    val platform: String = PLATFORM_ANDROID,
    @SerialName("fcm_token") val fcmToken: String? = null,
)

@Serializable
data class LogoutRequest(
    @SerialName("fcm_token") val fcmToken: String? = null,
)

@Serializable
data class FcmTokenRequest(
    @SerialName("fcm_token") val fcmToken: String,
    @SerialName("device_name") val deviceName: String,
    val platform: String = PLATFORM_ANDROID,
)

@Serializable
data class AuthData(
    val user: User,
    val token: String,
    @SerialName("token_type") val tokenType: String = "Bearer",
)

@Serializable
data class MeData(
    val user: User,
    @SerialName("devices_count") val devicesCount: Int = 0,
)

@Serializable
data class ApiErrorBody(
    val message: String? = null,
    val errors: Map<String, List<String>> = emptyMap(),
)

const val PLATFORM_ANDROID = "android"
