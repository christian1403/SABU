package com.example.sabu.data.remote

import com.example.sabu.BuildConfig
import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.ApiErrorBody
import kotlinx.coroutines.CancellationException
import retrofit2.Response
import java.io.IOException

/** Menjalankan panggilan Retrofit dan mengubah hasil/exception-nya menjadi [ApiResult]. */
suspend fun <T : Any> safeApiCall(call: suspend () -> Response<T>): ApiResult<T> {
    return try {
        val response = call()
        val body = response.body()
        when {
            response.isSuccessful && body != null -> ApiResult.Success(body)
            response.isSuccessful -> ApiResult.HttpError(response.code(), "Respons server kosong.")
            else -> parseError(response)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        if (LocalNetworkAccess.isMissing()) {
            return ApiResult.NetworkError(
                "SABU belum diizinkan mengakses jaringan lokal, jadi tidak bisa terhubung ke server di komputer. " +
                    "Buka Setelan › Aplikasi › SABU › Izin, lalu izinkan \"Perangkat di sekitar\" (jaringan lokal)."
            )
        }
        // Build debug: tampilkan penyebab teknis (mis. timeout ke 10.0.2.2:8000) supaya mudah dilacak.
        val detail = if (BuildConfig.DEBUG) "\n(${e::class.simpleName}: ${e.message})" else ""
        ApiResult.NetworkError("Tidak bisa terhubung ke server. Periksa koneksi internetmu.$detail")
    } catch (e: Exception) {
        ApiResult.NetworkError("Terjadi kesalahan: ${e.message ?: e::class.simpleName}")
    }
}

private fun parseError(response: Response<*>): ApiResult.HttpError {
    val parsed = runCatching {
        response.errorBody()?.string()?.let { ApiClient.json.decodeFromString<ApiErrorBody>(it) }
    }.getOrNull()

    val message = parsed?.message ?: when (response.code()) {
        401 -> "Sesi tidak valid. Silakan masuk lagi."
        422 -> "Data yang dikirim belum valid."
        in 500..599 -> "Server sedang bermasalah. Coba lagi nanti."
        else -> "Permintaan gagal (${response.code()})."
    }
    return ApiResult.HttpError(
        code = response.code(),
        message = message,
        fieldErrors = parsed?.errors.orEmpty().mapValues { it.value.firstOrNull().orEmpty() },
    )
}
