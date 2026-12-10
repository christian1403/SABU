package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.AddExternalBookRequest
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.ExploreSection
import com.example.sabu.data.model.ExternalBook
import com.example.sabu.data.remote.SabuApiService
import com.example.sabu.data.remote.safeApiCall

/** Implementasi yang memanggil API Laravel. Aktif bila `USE_DUMMY_EXPLORE = false`. */
class RemoteExploreRepository(private val api: SabuApiService) : ExploreRepository {

    override suspend fun getSections(): ApiResult<List<ExploreSection>> =
        safeApiCall { api.getExploreSections() }.unwrapData()

    override suspend fun getSectionBooks(sectionId: String): ApiResult<List<ExternalBook>> =
        safeApiCall { api.getExploreSectionBooks(sectionId) }.unwrapData()

    override suspend fun search(query: String): ApiResult<List<ExternalBook>> =
        safeApiCall { api.searchExternalBooks(query.trim()) }.unwrapData()

    override suspend fun addToLibrary(externalId: String, categoryIds: List<Long>): ApiResult<Book> =
        safeApiCall { api.addExternalBook(AddExternalBookRequest(externalId, categoryIds)) }.unwrapData()
}
