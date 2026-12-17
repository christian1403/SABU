package com.example.sabu.data.repository

import android.content.ContentResolver
import android.net.Uri
import com.example.sabu.data.ApiResult
import com.example.sabu.data.local.CoverImageEncoder
import com.example.sabu.data.local.LocalCategoryStore
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.ImportRequest
import com.example.sabu.data.model.toBook
import com.example.sabu.data.remote.ProgressRequestBody
import com.example.sabu.data.remote.SabuApiService
import com.example.sabu.data.remote.safeApiCall
import com.example.sabu.data.remote.unwrapEnvelope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class RemoteImportRepository(
    private val api: SabuApiService,
    private val resolver: ContentResolver,
    private val categoryStore: LocalCategoryStore,
) : ImportRepository {

    override suspend fun importBook(request: ImportRequest, onProgress: (Float) -> Unit): ApiResult<Book> {
        val file = request.file
        val uri = file.uri
            ?: return ApiResult.HttpError(400, "File contoh hanya bisa dipakai di mode dummy.")
        val format = file.format
            ?: return ApiResult.HttpError(415, "Format file tidak didukung. Gunakan EPUB atau PDF.")

        val body = ProgressRequestBody(
            resolver = resolver,
            uri = Uri.parse(uri),
            mediaType = format.mimeType.toMediaTypeOrNull(),
            length = file.sizeBytes ?: -1,
            onProgress = onProgress,
        )
        val text = "text/plain".toMediaType()

        val cover = request.coverUri?.let { coverUri ->
            val bytes = withContext(Dispatchers.IO) {
                runCatching { CoverImageEncoder.encodeJpeg(resolver, Uri.parse(coverUri)) }.getOrNull()
            } ?: return ApiResult.HttpError(422, "Gambar sampul tidak bisa dibaca. Pilih gambar lain atau hapus sampulnya.")
            MultipartBody.Part.createFormData("sampul", "sampul.jpg", bytes.toRequestBody("image/jpeg".toMediaType()))
        }

        val result = safeApiCall {
            api.uploadEbook(
                file = MultipartBody.Part.createFormData("file", file.name, body),
                judul = request.title.trim().toRequestBody(text),
                penulis = request.author?.trim()?.ifEmpty { null }?.toRequestBody(text),
                sampul = cover,
            )
        }.unwrapEnvelope()

        return when (result) {
            is ApiResult.Success -> {
                val categoryIds = categoryStore.setCategories(result.data.id, request.categoryIds)
                ApiResult.Success(result.data.toBook(categoryIds))
            }
            is ApiResult.HttpError -> result.copy(message = uploadErrorMessage(result))
            is ApiResult.NetworkError -> result
        }
    }
}

internal fun uploadErrorMessage(error: ApiResult.HttpError): String {
    val fileError = error.fieldErrors["file"]
    return when {
        fileError?.contains("failed to upload", ignoreCase = true) == true || error.code == 413 ->
            "File terlalu besar untuk diterima server. Coba file yang lebih kecil."
        fileError != null -> fileError
        else -> error.fieldErrors["sampul"]?.let { "Sampul: $it" }
            ?: error.fieldErrors["judul"] ?: error.fieldErrors["penulis"] ?: error.message
    }
}
