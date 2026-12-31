package com.example.sabu.data.repository

import android.content.ContentResolver
import android.net.Uri
import com.example.sabu.data.ApiResult
import com.example.sabu.data.local.CoverImageEncoder
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.ImportRequest
import com.example.sabu.data.model.SetCategoriesRequest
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
            is ApiResult.Success -> ApiResult.Success(assignCategories(result.data.toBook(), request.categoryIds))
            is ApiResult.HttpError -> result.copy(message = uploadErrorMessage(result))
            is ApiResult.NetworkError -> result
        }
    }

    // The upload already succeeded, so a failure here must not fail the import: retrying would upload a duplicate.
    // The book is returned without categories and the import summary reports it.
    private suspend fun assignCategories(book: Book, categoryIds: List<Long>): Book {
        if (categoryIds.isEmpty()) return book
        val result = safeApiCall { api.setBookCategories(book.id, SetCategoriesRequest(categoryIds)) }.unwrapEnvelope()
        return if (result is ApiResult.Success) result.data.toBook() else book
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
