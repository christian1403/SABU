package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.ImportRequest

interface ImportRepository {
    suspend fun importBook(request: ImportRequest, onProgress: (Float) -> Unit): ApiResult<Book>
}
