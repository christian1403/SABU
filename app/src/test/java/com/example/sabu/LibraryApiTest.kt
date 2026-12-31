package com.example.sabu

import com.example.sabu.data.ApiResult
import com.example.sabu.data.SessionManager
import com.example.sabu.data.local.InMemoryKeyValueStore
import com.example.sabu.data.local.LocalCategoryStore
import com.example.sabu.data.model.ApiEnvelope
import com.example.sabu.data.model.BookSource
import com.example.sabu.data.model.CategoryDto
import com.example.sabu.data.model.EbookDto
import com.example.sabu.data.model.LibraryItemDto
import com.example.sabu.data.model.SetCategoriesRequest
import com.example.sabu.data.model.toBook
import com.example.sabu.data.model.toCategory
import com.example.sabu.data.remote.ApiClient
import com.example.sabu.data.remote.safeApiCall
import com.example.sabu.data.remote.unwrapEnvelope
import com.example.sabu.data.repository.LegacyCategoryMigrator
import com.example.sabu.data.repository.RemoteAuthRepository
import com.example.sabu.data.repository.RemoteLibraryRepository
import com.example.sabu.data.repository.uploadErrorMessage
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class LibraryApiTest {

    @Test
    fun ebookList_parsesAndMapsToBook() {
        val body = """
            {"success":true,"message":"Daftar e-book berhasil diambil.","data":[{"id":5,"owner_id":1,
            "judul":"Hikayat Abdullah","penulis":"Abdullah Munsyi","tahun":1849,"deskripsi":"Catatan.",
            "sumber_tipe":"lokal","sumber_nama":"Data Dummy SABU","format_file":"pdf",
            "original_name":"hikayat-abdullah.pdf","mime_type":"application/pdf","ukuran_byte":799,
            "ukuran_label":"799 B","sampul_url":null,"download_url":"http://127.0.0.1:8000/api/v1/ebooks/5/download",
            "read_url":"http://127.0.0.1:8000/api/v1/ebooks/5/read","created_at":"2026-12-05T17:57:39+00:00",
            "updated_at":"2026-12-05T17:57:39+00:00"}],"meta":{"current_page":1,"per_page":1,"total":5,"last_page":5}}
        """.trimIndent()
        val envelope = ApiClient.json.decodeFromString<ApiEnvelope<List<EbookDto>>>(body)
        assertEquals(5, envelope.meta!!.lastPage)

        val book = envelope.data!!.single().toBook(categoryIds = listOf(2))
        assertEquals("Hikayat Abdullah", book.title)
        assertEquals("Abdullah Munsyi", book.author)
        assertEquals(BookSource.LOCAL, book.source)
        assertEquals("pdf", book.format)
        assertEquals(listOf(2L), book.categoryIds)
    }

    @Test
    fun libraryItem_parsesCategories() {
        val body = """
            {"success":true,"message":"Pustaka berhasil diambil.","data":[{"ebook":{"id":18,"owner_id":1,
            "judul":"Uji","penulis":"Penulis belum diketahui","sumber_tipe":"lokal","format_file":"pdf",
            "created_at":"2026-12-01T00:00:00+00:00"},"is_favorite":false,"last_page":0,"last_read_at":null,
            "categories":[{"id":3,"nama":"Hikayat","created_at":"2026-12-31T07:46:34+00:00"}],
            "created_at":"2026-12-31T07:46:34+00:00"}],"meta":{"current_page":1,"per_page":100,"total":1,"last_page":1}}
        """.trimIndent()
        val book = ApiClient.json.decodeFromString<ApiEnvelope<List<LibraryItemDto>>>(body).data!!.single().toBook()
        assertEquals(18L, book.id)
        assertEquals(listOf(3L), book.categoryIds)
        assertEquals("2026-12-31T07:46:34+00:00", book.addedAt)
        assertNull(book.lastReadAt)
    }

    @Test
    fun category_mapsNamaToName() {
        val dto = ApiClient.json.decodeFromString<CategoryDto>("""{"id":3,"nama":"Hikayat","books_count":2}""")
        assertEquals("Hikayat", dto.toCategory().name)
        assertEquals(2, dto.toCategory().booksCount)
    }

    @Test
    fun serverDefaultAuthor_becomesUnknown() {
        val dto = EbookDto(id = 9, judul = "Catatan", penulis = "Penulis belum diketahui", sumberTipe = "eksternal")
        val book = dto.toBook()
        assertNull(book.author)
        assertEquals(BookSource.EXTERNAL, book.source)
    }

    @Test
    fun uploadErrors_areTranslated() {
        val tooBig = ApiResult.HttpError(422, "Validasi gagal.", mapOf("file" to "The file failed to upload."))
        assertTrue(uploadErrorMessage(tooBig).startsWith("File terlalu besar"))
        val badFormat = ApiResult.HttpError(415, "Format berkas tidak didukung. Gunakan file PDF atau EPUB yang valid.")
        assertEquals(badFormat.message, uploadErrorMessage(badFormat))
    }

    private var currentUser: Long? = 1
    private val store = LocalCategoryStore(InMemoryKeyValueStore(), userId = { currentUser })

    @Test
    fun categoryStore_createRejectsDuplicates_andCountsBooks() = runBlocking {
        val novel = store.create("Novel")!!
        assertNull(store.create("novel"))
        store.setCategories(bookId = 5, categoryIds = listOf(novel.id, 999))
        store.setCategories(bookId = 4, categoryIds = listOf(novel.id))

        assertEquals(listOf(novel.id), store.assignments()[5])
        assertEquals(2, store.categories().single().booksCount)

    }

    @Test
    fun categoryStore_isSeparatedPerUser() = runBlocking {
        store.create("Kuliah")
        currentUser = 2
        assertTrue(store.categories().isEmpty())
        currentUser = null
        assertNull(store.create("Tanpa login"))
    }

    @Test
    fun live_uploadThenListWithCategory_thenCleanUp() = runBlocking {
        assumeTrue(System.getenv("SABU_LIVE_API") == "1")
        val session = SessionManager()
        val api = ApiClient.create(session, System.getenv("SABU_API_URL") ?: "http://127.0.0.1:8000/api/v1/")
        val auth = RemoteAuthRepository(api, session, deviceName = "Unit test")
        assertTrue(auth.login("cpz", "password") is ApiResult.Success)

        val library = RemoteLibraryRepository(api)
        val category = (library.createCategory("Uji otomatis ${System.currentTimeMillis()}") as ApiResult.Success).data

        val pdf = MINIMAL_PDF.toByteArray().toRequestBody("application/pdf".toMediaType())
        val text = "text/plain".toMediaType()
        val uploaded = safeApiCall {
            api.uploadEbook(
                file = MultipartBody.Part.createFormData("file", "uji-otomatis-sabu.pdf", pdf),
                judul = "Uji Otomatis SABU".toRequestBody(text),
                penulis = null,
            )
        }.unwrapEnvelope()
        assertTrue(uploaded.toString(), uploaded is ApiResult.Success)
        val id = (uploaded as ApiResult.Success).data.id
        try {
            val duplicate = library.createCategory(category.name) as ApiResult.HttpError
            assertTrue(duplicate.fieldErrors["name"].orEmpty().isNotEmpty())

            val assigned = safeApiCall { api.setBookCategories(id, SetCategoriesRequest(listOf(category.id))) }
            assertTrue(assigned.toString(), assigned is ApiResult.Success)
            val counted = (library.getCategories() as ApiResult.Success).data.single { it.id == category.id }
            assertEquals(1, counted.booksCount)
            val inCategory = (library.getBooks(categoryId = category.id) as ApiResult.Success).data
            assertEquals(listOf("Uji Otomatis SABU"), inCategory.map { it.title })
            assertNull(inCategory.single().author)

            val renamed = (library.renameCategory(category.id, "${category.name} baru") as ApiResult.Success).data
            assertEquals("${category.name} baru", renamed.name)

            val phoneStore = LocalCategoryStore(InMemoryKeyValueStore(), userId = { session.user?.id })
            val old = phoneStore.create(renamed.name.uppercase())!!
            phoneStore.setCategories(id, listOf(old.id))
            assertTrue((library.setBookCategories(id, emptyList()) as ApiResult.Success).data.categoryIds.isEmpty())
            val migrating = RemoteLibraryRepository(api, LegacyCategoryMigrator(api, phoneStore) { session.user?.id })
            val migrated = (migrating.getBooks() as ApiResult.Success).data.single { it.id == id }
            assertEquals(listOf(category.id), migrated.categoryIds)

            assertTrue(library.deleteCategory(category.id) is ApiResult.Success)
            val kept = (library.getBooks() as ApiResult.Success).data.single { it.id == id }
            assertTrue(kept.categoryIds.isEmpty())

            val searched = (library.getBooks(query = "uji otomatis") as ApiResult.Success).data
            assertTrue(searched.any { it.id == id })
        } finally {
            val categoryDeleted = library.deleteCategory(category.id)
            val bookDeleted = library.deleteBook(id)
            assertTrue(categoryDeleted.toString(), categoryDeleted is ApiResult.Success)
            assertTrue(bookDeleted.toString(), bookDeleted is ApiResult.Success)
            auth.logout()
        }
    }

    private companion object {
        const val MINIMAL_PDF = "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n" +
            "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n" +
            "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\n" +
            "trailer<</Root 1 0 R>>\n%%EOF\n"
    }
}
