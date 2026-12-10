package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.SessionManager
import com.example.sabu.data.model.ApiEnvelope
import com.example.sabu.data.model.AuthData
import com.example.sabu.data.model.LoginRequest
import com.example.sabu.data.model.LogoutRequest
import com.example.sabu.data.model.RegisterRequest
import com.example.sabu.data.model.User
import com.example.sabu.data.remote.SabuApiService
import com.example.sabu.data.remote.safeApiCall

/**
 * Memanggil API SABU v1 (Laravel). Aktif bila `USE_DUMMY_AUTH = false`.
 *
 * @param deviceName nama perangkat yang dikirim sebagai `device_name` (nama token Sanctum).
 * @param fcmToken token Firebase; null bila Firebase belum dipasang (field tidak dikirim).
 */
class RemoteAuthRepository(
    private val api: SabuApiService,
    private val session: SessionManager,
    private val deviceName: String,
    private val fcmToken: suspend () -> String? = { null },
) : AuthRepository {

    override suspend fun login(identifier: String, password: String): ApiResult<User> =
        saveSession(
            safeApiCall {
                api.login(LoginRequest(identifier, password, deviceName, fcmToken = fcmToken()))
            }
        )

    override suspend fun register(
        name: String,
        username: String?,
        email: String,
        password: String,
        passwordConfirmation: String,
    ): ApiResult<User> =
        saveSession(
            safeApiCall {
                api.register(
                    RegisterRequest(
                        name = name,
                        email = email,
                        password = password,
                        passwordConfirmation = passwordConfirmation,
                        deviceName = deviceName,
                        username = username?.takeIf { it.isNotBlank() },
                        fcmToken = fcmToken(),
                    )
                )
            }
        )

    override suspend fun logout() {
        // Hapus token di server; sesi lokal tetap dibersihkan walau server tidak bisa dihubungi.
        if (session.token != null) safeApiCall { api.logout(LogoutRequest(fcmToken())) }
        session.clear()
    }

    private fun saveSession(result: ApiResult<ApiEnvelope<AuthData>>): ApiResult<User> = when (result) {
        is ApiResult.Success -> {
            val data = result.data.data
            if (data == null) {
                ApiResult.HttpError(200, result.data.message ?: "Respons server tidak lengkap.")
            } else {
                session.save(data.token, data.user)
                ApiResult.Success(data.user)
            }
        }
        is ApiResult.Failure -> result
    }
}
