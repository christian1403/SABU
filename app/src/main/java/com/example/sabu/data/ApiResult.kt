package com.example.sabu.data

/** Hasil pemanggilan API / repository, dipakai baik oleh implementasi dummy maupun remote. */
sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>

    sealed interface Failure : ApiResult<Nothing> {
        val message: String
    }

    /** Server menjawab dengan error (401, 422, 500, ...). [fieldErrors] berisi error per field dari validasi Laravel. */
    data class HttpError(
        val code: Int,
        override val message: String,
        val fieldErrors: Map<String, String> = emptyMap(),
    ) : Failure

    /** Tidak bisa menghubungi server (offline, server mati, timeout). */
    data class NetworkError(override val message: String) : Failure
}
