package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.User

interface AuthRepository {
    suspend fun login(identifier: String, password: String): ApiResult<User>

    suspend fun register(
        name: String,
        username: String?,
        email: String,
        password: String,
        passwordConfirmation: String,
    ): ApiResult<User>

    suspend fun logout()
}
