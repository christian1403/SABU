package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.User

/** Kontrak autentikasi. UI hanya mengenal interface ini, tidak peduli datanya dummy atau dari API. */
interface AuthRepository {
    /** [identifier] = email **atau** username. */
    suspend fun login(identifier: String, password: String): ApiResult<User>

    /** Membuat akun baru. Bila berhasil, user langsung dianggap masuk (sesi tersimpan). */
    suspend fun register(
        name: String,
        username: String?,
        email: String,
        password: String,
        passwordConfirmation: String,
    ): ApiResult<User>

    suspend fun logout()
}
