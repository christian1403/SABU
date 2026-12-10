package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.ImportRequest

/** Menambahkan satu file ebook ke Pustaka (fitur 4). */
interface ImportRepository {
    /**
     * Mengunggah/menyalin satu file. [onProgress] dipanggil dengan nilai 0f..1f
     * (bisa dari thread lain). Hasilnya buku yang baru masuk Pustaka.
     */
    suspend fun importBook(request: ImportRequest, onProgress: (Float) -> Unit): ApiResult<Book>
}
