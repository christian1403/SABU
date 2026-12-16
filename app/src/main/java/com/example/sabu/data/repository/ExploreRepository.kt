package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.ExploreSection
import com.example.sabu.data.model.ExternalBook

interface ExploreRepository {
    suspend fun getSections(): ApiResult<List<ExploreSection>>

    suspend fun getSectionBooks(sectionId: String): ApiResult<List<ExternalBook>>

    suspend fun search(query: String): ApiResult<List<ExternalBook>>

    suspend fun addToLibrary(externalId: String, categoryIds: List<Long>): ApiResult<Book>
}
