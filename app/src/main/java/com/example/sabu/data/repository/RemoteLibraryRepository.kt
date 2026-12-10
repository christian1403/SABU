package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.local.LocalCategoryStore
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.Category
import com.example.sabu.data.model.DataResponse
import com.example.sabu.data.model.EbookDto
import com.example.sabu.data.model.toBook
import com.example.sabu.data.remote.SabuApiService
import com.example.sabu.data.remote.safeApiCall

/**
 * Pustaka dari API SABU v1 (`GET /ebooks`). Aktif bila `USE_DUMMY_LIBRARY = false`.
 *
 * Kategori belum ada di server, jadi disimpan di HP lewat [LocalCategoryStore]
 * dan dipasangkan ke buku berdasarkan ID ebook.
 */
class RemoteLibraryRepository(
    private val api: SabuApiService,
    private val categoryStore: LocalCategoryStore,
) : LibraryRepository {

    override suspend fun getCategories(): ApiResult<List<Category>> =
        ApiResult.Success(categoryStore.categories())

    override suspend fun getBooks(categoryId: Long?, query: String?): ApiResult<List<Book>> {
        val q = query?.trim()?.ifEmpty { null }
        val ebooks = when (val result = fetchAllEbooks(q)) {
            is ApiResult.Success -> result.data
            is ApiResult.Failure -> return result
        }
        // Daftar lengkap (tanpa pencarian) = sumber kebenaran: buang kategori untuk buku yang sudah dihapus.
        if (q == null) categoryStore.retainBooks(ebooks.map { it.id }.toSet())

        val assignments = categoryStore.assignments()
        val books = ebooks.map { it.toBook(assignments[it.id].orEmpty()) }
        return ApiResult.Success(if (categoryId == null) books else books.filter { categoryId in it.categoryIds })
    }

    override suspend fun createCategory(name: String): ApiResult<Category> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return nameError("Nama kategori wajib diisi")
        return categoryStore.create(trimmed)?.let { ApiResult.Success(it) }
            ?: nameError("Kategori “$trimmed” sudah ada")
    }

    /** Ambil semua halaman `GET /ebooks` (100 per halaman, paling banyak [MAX_PAGES] halaman). */
    private suspend fun fetchAllEbooks(query: String?): ApiResult<List<EbookDto>> {
        val all = mutableListOf<EbookDto>()
        var page = 1
        while (page <= MAX_PAGES) {
            when (val result = safeApiCall { api.getEbooks(query = query, page = page, perPage = PER_PAGE) }) {
                is ApiResult.Success -> {
                    all += result.data.data.orEmpty()
                    val lastPage = result.data.meta?.lastPage ?: page
                    if (page >= lastPage) break
                    page++
                }
                is ApiResult.Failure -> return result
            }
        }
        return ApiResult.Success(all)
    }

    private fun nameError(message: String) =
        ApiResult.HttpError(422, message, fieldErrors = mapOf("name" to message))

    private companion object {
        const val PER_PAGE = 100
        const val MAX_PAGES = 20
    }
}

/** Mengambil isi `data` dari respons `{"data": ...}` (dipakai rancangan endpoint Jelajah). */
fun <T> ApiResult<DataResponse<T>>.unwrapData(): ApiResult<T> = when (this) {
    is ApiResult.Success -> ApiResult.Success(data.data)
    is ApiResult.Failure -> this
}
