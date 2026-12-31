package com.example.sabu

import com.example.sabu.data.local.InMemoryKeyValueStore
import com.example.sabu.data.local.LocalCategoryStore
import com.example.sabu.data.model.ApiEnvelope
import com.example.sabu.data.model.CategoryDto
import com.example.sabu.data.model.CreateCategoryRequest
import com.example.sabu.data.model.EbookDto
import com.example.sabu.data.model.LibraryItemDto
import com.example.sabu.data.model.SetCategoriesRequest
import com.example.sabu.data.remote.SabuApiService
import com.example.sabu.data.repository.LegacyCategoryMigrator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.Response
import java.io.IOException
import java.lang.reflect.Proxy

class LegacyCategoryMigratorTest {

    private val unused = Proxy.newProxyInstance(
        SabuApiService::class.java.classLoader, arrayOf(SabuApiService::class.java),
    ) { _, method, _ -> error("Unexpected call: ${method.name}") } as SabuApiService

    private inner class FakeApi : SabuApiService by unused {
        val categories = mutableListOf(CategoryDto(10, "Novel"), CategoryDto(11, "Favorit"))
        val books = mutableMapOf(1L to listOf(11L), 2L to emptyList())
        var failAssign = false
        var writes = 0

        override suspend fun getCategories() = Response.success(ApiEnvelope(data = categories.toList()))

        override suspend fun createCategory(body: CreateCategoryRequest): Response<ApiEnvelope<CategoryDto>> {
            writes++
            val created = CategoryDto(20L + categories.size, body.nama).also { categories += it }
            return Response.success(ApiEnvelope(data = created))
        }

        override suspend fun getLibrary(query: String?, categoryId: Long?, page: Int, perPage: Int) =
            Response.success(ApiEnvelope(data = books.keys.map(::item)))

        override suspend fun setBookCategories(
            ebookId: Long,
            body: SetCategoriesRequest,
        ): Response<ApiEnvelope<LibraryItemDto>> {
            if (failAssign) throw IOException("putus")
            writes++
            books[ebookId] = body.categoryIds
            return Response.success(ApiEnvelope(data = item(ebookId)))
        }

        private fun item(id: Long) =
            LibraryItemDto(EbookDto(id, judul = "Buku $id"), categories.filter { it.id in books.getValue(id) })
    }

    private val api = FakeApi()
    private var user: Long? = 1
    private val store = LocalCategoryStore(InMemoryKeyValueStore(), userId = { user })
    private val migrator = LegacyCategoryMigrator(api, store, userId = { user })

    private suspend fun seed() {
        val novel = store.create("novel")!!
        val sejarah = store.create("Sejarah")!!
        store.setCategories(1, listOf(novel.id, sejarah.id))
        store.setCategories(99, listOf(novel.id)) // no longer on the server
    }

    @Test
    fun mergesByName_keepsServerCategories_andRunsOnce() = runBlocking {
        seed()
        migrator.migrateIfNeeded()

        assertEquals(listOf("Novel", "Favorit", "Sejarah"), api.categories.map { it.nama })
        assertEquals(setOf(11L, 10L, api.categories.last().id), api.books.getValue(1).toSet())
        assertTrue(api.books.getValue(2).isEmpty())
        assertTrue(store.isMigrated(1))
        assertEquals(2, store.categories().size)

        val writes = api.writes
        migrator.migrateIfNeeded()
        assertEquals(writes, api.writes)
    }

    @Test
    fun interruptedRun_isRetriedWithoutDuplicates() = runBlocking {
        seed()
        api.failAssign = true
        migrator.migrateIfNeeded()
        assertFalse(store.isMigrated(1))

        api.failAssign = false
        migrator.migrateIfNeeded()
        assertTrue(store.isMigrated(1))
        assertEquals(3, api.categories.size)
        assertEquals(3, api.books.getValue(1).size)
    }

    @Test
    fun loggedOut_doesNothing() = runBlocking {
        seed()
        user = null
        migrator.migrateIfNeeded()
        assertEquals(0, api.writes)
        assertFalse(store.isMigrated(1))
    }
}
