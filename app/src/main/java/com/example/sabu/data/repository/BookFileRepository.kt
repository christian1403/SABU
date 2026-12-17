package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.Call
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import kotlin.coroutines.coroutineContext

interface BookFileRepository {
    suspend fun pdfFile(book: Book, onProgress: (Float?) -> Unit): ApiResult<File>
}

class RemoteBookFileRepository(
    private val client: OkHttpClient,
    private val baseUrl: String,
    private val cacheDir: File,
) : BookFileRepository {

    private val booksDir get() = File(cacheDir, BOOKS_DIR)

    override suspend fun pdfFile(book: Book, onProgress: (Float?) -> Unit): ApiResult<File> = withContext(Dispatchers.IO) {
        val target = File(booksDir, "ebook_${book.id}.pdf")
        if (target.isFile && target.length() > 0) return@withContext ApiResult.Success(target)

        val url = baseUrl.toHttpUrlOrNull()?.resolve("ebooks/${book.id}/download")
            ?: return@withContext ApiResult.NetworkError("Alamat server tidak valid.")
        booksDir.mkdirs()
        val partial = File(booksDir, "ebook_${book.id}.part")
        val call = client.newCall(Request.Builder().url(url).header("Accept", "application/pdf").build())
        try {
            download(call, partial, onProgress)?.let { return@withContext it }
            if (!partial.renameTo(target)) {
                return@withContext ApiResult.NetworkError("File buku tidak bisa disimpan di perangkat.")
            }
            ApiResult.Success(target)
        } catch (e: CancellationException) {
            call.cancel()
            throw e
        } catch (e: IOException) {
            ApiResult.NetworkError("Buku gagal diunduh. Periksa koneksimu lalu coba lagi.")
        } finally {
            partial.delete()
        }
    }

    private suspend fun download(call: Call, partial: File, onProgress: (Float?) -> Unit): ApiResult.Failure? {
        call.execute().use { response ->
            if (!response.isSuccessful) return httpError(response.code)
            val body = response.body ?: return ApiResult.HttpError(response.code, "Server tidak mengirim file buku.")
            val total = body.contentLength().takeIf { it > 0 }
            onProgress(if (total == null) null else 0f)
            body.byteStream().use { input ->
                partial.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    var written = 0L
                    var checkedHeader = false
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        if (!checkedHeader) {
                            if (!buffer.startsWithPdfMagic(read)) {
                                return ApiResult.HttpError(415, "File ini bukan PDF, jadi belum bisa dibaca di SABU.")
                            }
                            checkedHeader = true
                        }
                        output.write(buffer, 0, read)
                        written += read
                        if (total != null) onProgress((written.toFloat() / total).coerceAtMost(1f))
                    }
                    if (written == 0L) return ApiResult.HttpError(response.code, "File buku kosong.")
                }
            }
        }
        return null
    }

    private fun httpError(code: Int): ApiResult.HttpError = ApiResult.HttpError(
        code,
        when (code) {
            401 -> "Sesi tidak valid. Silakan masuk lagi."
            403 -> "Kamu tidak punya akses ke buku ini."
            404 -> "File buku tidak ditemukan di server."
            in 500..599 -> "Server sedang bermasalah. Coba lagi nanti."
            else -> "Buku gagal diunduh ($code)."
        },
    )

    private companion object {
        const val BOOKS_DIR = "books"
        const val BUFFER_SIZE = 32 * 1024
    }
}

class FakeBookFileRepository : BookFileRepository {
    override suspend fun pdfFile(book: Book, onProgress: (Float?) -> Unit): ApiResult<File> =
        ApiResult.HttpError(400, "Mode dummy tidak punya file buku sungguhan untuk dibaca.")
}

internal fun ByteArray.startsWithPdfMagic(length: Int): Boolean {
    val magic = "%PDF".toByteArray()
    var start = 0
    while (start < length && start < 1024 && this[start] != magic[0]) start++
    if (start + magic.size > length) return false
    return magic.indices.all { this[start + it] == magic[it] }
}
