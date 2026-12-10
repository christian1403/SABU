package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.ImportRequest

/**
 * Impor dummy: progres disimulasikan (makin besar file makin lama), lalu buku
 * ditambahkan ke [FakeLibraryRepository] sehingga langsung muncul di Pustaka.
 * Isi file tidak dibaca.
 *
 * Trik untuk mencoba kondisi gagal: file yang namanya mengandung "rusak"
 * akan gagal di tengah jalan.
 */
class FakeImportRepository(
    private val library: FakeLibraryRepository,
    private val minDurationMs: Long = 900,
    private val msPerMb: Long = 350,
) : ImportRepository {

    override suspend fun importBook(request: ImportRequest, onProgress: (Float) -> Unit): ApiResult<Book> {
        val format = request.file.format
            ?: return ApiResult.HttpError(422, "Format file tidak didukung. Gunakan EPUB atau PDF.")

        val sizeMb = (request.file.sizeBytes ?: 1_000_000L) / 1_000_000.0
        val totalMs = (minDurationMs + sizeMb * msPerMb).toLong().coerceAtMost(4_000)
        val failAt = if (request.file.name.contains("rusak", ignoreCase = true)) STEPS / 2 else -1

        onProgress(0f)
        for (step in 1..STEPS) {
            kotlinx.coroutines.delay(totalMs / STEPS)
            if (step == failAt) {
                return ApiResult.HttpError(422, "File rusak atau terkunci, tidak bisa dibuka.")
            }
            onProgress(step / STEPS.toFloat())
        }

        val book = library.addImportedBook(
            title = request.title.trim(),
            author = request.author?.trim()?.ifEmpty { null },
            categoryIds = request.categoryIds,
            format = format,
        )
        return ApiResult.Success(book)
    }

    private companion object {
        const val STEPS = 20
    }
}
