package com.example.sabu.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Model data autentikasi, mengikuti API SABU v1 (`SABU_API.postman_collection.json`).
 * Semua respons API dibungkus [ApiEnvelope]: `{"success": true, "message": "...", "data": {...}}`.
 */

@Serializable
data class User(
    val id: Long,
    val name: String,
    val email: String,
    val username: String? = null,
    /** "user" / "admin". */
    val role: String? = null,
    @SerialName("avatar_url") val avatarUrl: String? = null,
)

/** Pembungkus standar respons API SABU. */
@Serializable
data class ApiEnvelope<T>(
    val success: Boolean = true,
    val message: String? = null,
    val data: T? = null,
    /** Hanya pada daftar terpaginasi (mis. `GET /ebooks`). */
    val meta: PageMeta? = null,
)

/**
 * Body `POST /api/v1/auth/login`. Field `username` menerima **email atau username**
 * (server mencocokkan keduanya; error validasinya dikirim dengan kunci `email`).
 */
@Serializable
data class LoginRequest(
    val username: String,
    val password: String,
    @SerialName("device_name") val deviceName: String,
    val platform: String = PLATFORM_ANDROID,
    /** Token Firebase Cloud Messaging; null (tidak dikirim) sampai Firebase dipasang. */
    @SerialName("fcm_token") val fcmToken: String? = null,
)

/** Body `POST /api/v1/auth/register`. `password_confirmation` dipakai aturan `confirmed` di Laravel. */
@Serializable
data class RegisterRequest(
    val name: String,
    val email: String,
    val password: String,
    @SerialName("password_confirmation") val passwordConfirmation: String,
    @SerialName("device_name") val deviceName: String,
    /** Opsional; null = tidak dikirim. */
    val username: String? = null,
    val platform: String = PLATFORM_ANDROID,
    @SerialName("fcm_token") val fcmToken: String? = null,
)

/** Body `POST /api/v1/auth/logout`: melepas token FCM perangkat ini (bila ada). */
@Serializable
data class LogoutRequest(
    @SerialName("fcm_token") val fcmToken: String? = null,
)

/** Body `POST /api/v1/fcm/token`: simpan/perbarui token FCM perangkat ini (mis. saat token berganti). */
@Serializable
data class FcmTokenRequest(
    @SerialName("fcm_token") val fcmToken: String,
    @SerialName("device_name") val deviceName: String,
    val platform: String = PLATFORM_ANDROID,
)

/** `data` pada respons sukses login & register: token Laravel Sanctum + data user. */
@Serializable
data class AuthData(
    val user: User,
    val token: String,
    @SerialName("token_type") val tokenType: String = "Bearer",
)

/** `data` pada respons `GET /api/v1/auth/me`. */
@Serializable
data class MeData(
    val user: User,
    @SerialName("devices_count") val devicesCount: Int = 0,
)

/**
 * Bentuk error API SABU:
 * - 401: `{"success": false, "message": "Email/username atau kata sandi salah."}`
 * - 422: `{"success": false, "message": "Validasi gagal.", "errors": {"email": ["..."], "password": ["..."]}}`
 */
@Serializable
data class ApiErrorBody(
    val message: String? = null,
    val errors: Map<String, List<String>> = emptyMap(),
)

const val PLATFORM_ANDROID = "android"
