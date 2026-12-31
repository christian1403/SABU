package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.local.LocalCategoryStore
import com.example.sabu.data.model.Category
import com.example.sabu.data.model.CreateCategoryRequest
import com.example.sabu.data.model.SetCategoriesRequest
import com.example.sabu.data.remote.SabuApiService
import com.example.sabu.data.remote.safeApiCall
import com.example.sabu.data.remote.unwrapEnvelope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Copies categories saved on the phone by older versions to the server, once per user.
 * Everything is merged with what the server already has, so an interrupted run can safely start over.
 * The local data is only marked as migrated, never deleted.
 */
class LegacyCategoryMigrator(
    private val api: SabuApiService,
    private val store: LocalCategoryStore,
    private val userId: () -> Long?,
) {
    private val mutex = Mutex()

    @Volatile private var finishedRuns = 0

    suspend fun migrateIfNeeded() {
        val runsBefore = finishedRuns
        mutex.withLock {
            // Another caller finished a run while this one waited; don't repeat a failing run right away.
            if (finishedRuns != runsBefore) return
            val user = userId() ?: return
            if (store.isMigrated(user)) return
            val local = store.categories()
            if (local.isEmpty() || upload(user, local, store.assignments())) store.markMigrated(user)
            finishedRuns++
        }
    }

    private suspend fun upload(user: Long, local: List<Category>, assignments: Map<Long, List<Long>>): Boolean {
        val remote = safeApiCall { api.getCategories() }.unwrapEnvelope()
        if (remote !is ApiResult.Success) return false

        val remoteIds = mutableMapOf<Long, Long>()
        for (category in local) {
            val existing = remote.data.firstOrNull { it.nama.equals(category.name, ignoreCase = true) }
            if (existing != null) {
                remoteIds[category.id] = existing.id
                continue
            }
            if (userId() != user) return false
            val created = safeApiCall { api.createCategory(CreateCategoryRequest(category.name)) }.unwrapEnvelope()
            when {
                created is ApiResult.Success -> remoteIds[category.id] = created.data.id
                !created.isPermanentRejection() -> return false
            }
        }
        if (assignments.isEmpty()) return true

        val books = api.fetchLibrary()
        if (books !is ApiResult.Success) return false
        for (book in books.data) {
            val wanted = assignments[book.id].orEmpty().mapNotNull { remoteIds[it] }
            if (book.categoryIds.containsAll(wanted)) continue
            if (userId() != user) return false
            val merged = (book.categoryIds + wanted).distinct()
            val saved = safeApiCall { api.setBookCategories(book.id, SetCategoriesRequest(merged)) }
            if (saved !is ApiResult.Success && !saved.isPermanentRejection()) return false
        }
        return true
    }

    private fun ApiResult<*>.isPermanentRejection() = this is ApiResult.HttpError && (code == 404 || code == 422)
}
