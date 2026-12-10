package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.ExploreSection
import com.example.sabu.data.model.ExternalBook

/** Jelajah: rak rekomendasi, pencarian ebook eksternal, dan menambahkannya ke Pustaka (fitur 3). */
interface ExploreRepository {
    /** Rak di beranda Jelajah (mockup 3A), masing-masing berisi beberapa buku. */
    suspend fun getSections(): ApiResult<List<ExploreSection>>

    /** Semua buku di satu rak (tombol "Lihat semua"). */
    suspend fun getSectionBooks(sectionId: String): ApiResult<List<ExternalBook>>

    /** Cari judul atau penulis di sumber eksternal (mockup 3B). */
    suspend fun search(query: String): ApiResult<List<ExternalBook>>

    /**
     * Tambahkan buku eksternal ke Pustaka dengan kategori tertentu (mockup 3C/3D).
     * Bila sudah ada di Pustaka, kategorinya diganti dengan [categoryIds].
     */
    suspend fun addToLibrary(externalId: String, categoryIds: List<Long>): ApiResult<Book>
}
