package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.Category

/** Data Pustaka (buku & kategori milik user). UI tidak peduli sumbernya dummy atau API. */
interface LibraryRepository {
    suspend fun getCategories(): ApiResult<List<Category>>

    /**
     * Buku urut dari yang paling baru dibaca atau ditambahkan.
     * @param categoryId null = semua kategori.
     * @param query null/kosong = tanpa pencarian (cocokkan judul & penulis).
     */
    suspend fun getBooks(categoryId: Long? = null, query: String? = null): ApiResult<List<Book>>

    /** Membuat kategori baru (tombol "Kategori baru" di mockup 4C). Nama ganda → error 422 di field `name`. */
    suspend fun createCategory(name: String): ApiResult<Category>
}
