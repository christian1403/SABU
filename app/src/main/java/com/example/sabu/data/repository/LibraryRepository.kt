package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.Category

interface LibraryRepository {
    suspend fun getCategories(): ApiResult<List<Category>>

    suspend fun getBooks(categoryId: Long? = null, query: String? = null): ApiResult<List<Book>>

    suspend fun createCategory(name: String): ApiResult<Category>

    suspend fun renameCategory(id: Long, name: String): ApiResult<Category>

    suspend fun deleteCategory(id: Long): ApiResult<Unit>

    suspend fun setBookCategories(bookId: Long, categoryIds: List<Long>): ApiResult<Book>

    suspend fun deleteBook(id: Long): ApiResult<Unit>
}
