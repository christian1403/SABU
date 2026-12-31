package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.ApiEnvelope
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.Category
import com.example.sabu.data.model.CategoryDto
import com.example.sabu.data.model.CreateCategoryRequest
import com.example.sabu.data.model.DataResponse
import com.example.sabu.data.model.SetCategoriesRequest
import com.example.sabu.data.model.toBook
import com.example.sabu.data.model.toCategory
import com.example.sabu.data.remote.SabuApiService
import com.example.sabu.data.remote.safeApiCall
import com.example.sabu.data.remote.unwrapEnvelope
import retrofit2.Response

class RemoteLibraryRepository(
    private val api: SabuApiService,
    private val legacyCategories: LegacyCategoryMigrator? = null,
) : LibraryRepository {

    override suspend fun getCategories(): ApiResult<List<Category>> {
        legacyCategories?.migrateIfNeeded()
        return when (val result = safeApiCall { api.getCategories() }.unwrapEnvelope()) {
            is ApiResult.Success -> ApiResult.Success(result.data.map { it.toCategory() })
            is ApiResult.Failure -> result
        }
    }

    override suspend fun getBooks(categoryId: Long?, query: String?): ApiResult<List<Book>> {
        legacyCategories?.migrateIfNeeded()
        return api.fetchLibrary(query = query?.trim()?.ifEmpty { null }, categoryId = categoryId)
    }

    override suspend fun createCategory(name: String): ApiResult<Category> =
        saveCategory(name) { api.createCategory(it) }

    override suspend fun renameCategory(id: Long, name: String): ApiResult<Category> =
        saveCategory(name) { api.renameCategory(id, it) }

    override suspend fun deleteCategory(id: Long): ApiResult<Unit> =
        when (val result = safeApiCall { api.deleteCategory(id) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.HttpError -> if (result.code == 404) ApiResult.Success(Unit) else result
            is ApiResult.NetworkError -> result
        }

    override suspend fun setBookCategories(bookId: Long, categoryIds: List<Long>): ApiResult<Book> =
        when (val result = safeApiCall { api.setBookCategories(bookId, SetCategoriesRequest(categoryIds)) }.unwrapEnvelope()) {
            is ApiResult.Success -> ApiResult.Success(result.data.toBook())
            is ApiResult.HttpError -> result.copy(message = result.fieldErrors.values.firstOrNull() ?: result.message)
            is ApiResult.NetworkError -> result
        }

    private suspend fun saveCategory(
        name: String,
        call: suspend (CreateCategoryRequest) -> Response<ApiEnvelope<CategoryDto>>,
    ): ApiResult<Category> {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) {
            val message = "Nama kategori wajib diisi"
            return ApiResult.HttpError(422, message, fieldErrors = mapOf("name" to message))
        }
        return when (val result = safeApiCall { call(CreateCategoryRequest(trimmed)) }.unwrapEnvelope()) {
            is ApiResult.Success -> ApiResult.Success(result.data.toCategory())
            is ApiResult.HttpError -> result.fieldErrors["nama"]
                ?.let { result.copy(fieldErrors = result.fieldErrors + ("name" to it)) }
                ?: result
            is ApiResult.NetworkError -> result
        }
    }

    override suspend fun deleteBook(id: Long): ApiResult<Unit> =
        when (val result = safeApiCall { api.removeFromLibrary(id) }) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.HttpError -> when (result.code) {
                404 -> ApiResult.Success(Unit)
                403 -> result.copy(message = "Kamu tidak punya akses untuk menghapus buku ini.")
                else -> result
            }
            is ApiResult.NetworkError -> result
        }

}

private const val PER_PAGE = 100
private const val MAX_PAGES = 20

internal suspend fun SabuApiService.fetchLibrary(query: String? = null, categoryId: Long? = null): ApiResult<List<Book>> {
    val all = mutableListOf<Book>()
    var page = 1
    while (page <= MAX_PAGES) {
        when (val result = safeApiCall { getLibrary(query, categoryId, page, PER_PAGE) }) {
            is ApiResult.Success -> {
                all += result.data.data.orEmpty().map { it.toBook() }
                val lastPage = result.data.meta?.lastPage ?: page
                if (page >= lastPage) break
                page++
            }
            is ApiResult.Failure -> return result
        }
    }
    return ApiResult.Success(all)
}

fun <T> ApiResult<DataResponse<T>>.unwrapData(): ApiResult<T> = when (this) {
    is ApiResult.Success -> ApiResult.Success(data.data)
    is ApiResult.Failure -> this
}
