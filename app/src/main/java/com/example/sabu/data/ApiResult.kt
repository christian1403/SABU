package com.example.sabu.data

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    sealed interface Failure : ApiResult<Nothing> {
        val message: String
    }

    data class HttpError(
        val code: Int,
        override val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
    ) : Failure

    data class NetworkError(override val message: String) : Failure
}
