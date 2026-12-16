package com.example.sabu.data.remote

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.ApiEnvelope

fun <T> ApiResult<ApiEnvelope<T>>.unwrapEnvelope(): ApiResult<T> = when (this) {
    is ApiResult.Success -> data.data?.let { ApiResult.Success(it) }
        ?: ApiResult.HttpError(200, data.message ?: "Respons server tidak lengkap.")
    is ApiResult.Failure -> this
}
