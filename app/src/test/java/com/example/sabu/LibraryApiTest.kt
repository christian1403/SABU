package com.example.sabu

import com.example.sabu.data.ApiResult
import com.example.sabu.data.SessionManager
import com.example.sabu.data.local.InMemoryKeyValueStore
import com.example.sabu.data.local.LocalCategoryStore
import com.example.sabu.data.model.ApiEnvelope
import com.example.sabu.data.model.BookSource
import com.example.sabu.data.model.EbookDto
import com.example.sabu.data.model.toBook
import com.example.sabu.data.remote.ApiClient
import com.example.sabu.data.remote.safeApiCall
import com.example.sabu.data.remote.unwrapEnvelope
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

/** Pustaka & Impor dengan API SABU v1 (`/ebooks`) + kategori yang disimpan di HP. */
class LibraryApiTest {

    // ---------- Parsing respons server ----------

    @Test
    fun ebookList_parsesAndMapsToBook() {
        // Disalin dari `GET /api/v1/ebooks?per_page=1` server lokal.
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

    // ---------- Kategori di HP ----------

    private var currentUser: Long? = 1
    private val store = LocalCategoryStore(InMemoryKeyValueStore(), userId = { currentUser })

    @Test
    fun categoryStore_createRejectsDuplicates_andCountsBooks() = runBlocking {
        val novel = store.create("Novel")!!
        assertNull(store.create("novel"))
        store.setCategories(bookId = 5, categoryIds = listOf(novel.id, 999))   // 999 tidak dikenal → dibuang
        store.setCategories(bookId = 4, categoryIds = listOf(novel.id))

        assertEquals(listOf(novel.id), store.assignments()[5])
        assertEquals(2, store.categories().single().booksCount)

        store.retainBooks(setOf(4))   // buku 5 dihapus di server
        assertEquals(1, store.categories().single().booksCount)
    }

    @Test
    fun categoryStore_isSeparatedPerUser() = runBlocking {
        store.create("Kuliah")
        currentUser = 2
        assertTrue(store.categories().isEmpty())
        currentUser = null
        assertNull(store.create("Tanpa login"))
    }

    // ---------- Langsung ke server lokal (SABU_LIVE_API=1) ----------

    /** Login `cpz`, unggah PDF kecil, cek muncul di Pustaka dengan kategori, lalu hapus lagi dan logout. */
    @Test
    fun live_uploadThenListWithCategory_thenCleanUp() = runBlocking {
        assumeTrue(System.getenv("SABU_LIVE_API") == "1")
        val session = SessionManager()
        val api = ApiClient.create(session, System.getenv("SABU_API_URL") ?: "http://127.0.0.1:8000/api/v1/")
        val auth = RemoteAuthRepository(api, session, deviceName = "Unit test")
        assertTrue(auth.login("cpz", "password") is ApiResult.Success)

        val liveStore = LocalCategoryStore(InMemoryKeyValueStore(), userId = { session.user?.id })
        val library = RemoteLibraryRepository(api, liveStore)
        val category = (library.createCategory("Uji otomatis") as ApiResult.Success).data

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
            liveStore.setCategories(id, listOf(category.id))
            val inCategory = (library.getBooks(categoryId = category.id) as ApiResult.Success).data
            assertEquals(listOf("Uji Otomatis SABU"), inCategory.map { it.title })
            assertNull(inCategory.single().author)   // server: "Penulis belum diketahui"

            val searched = (library.getBooks(query = "uji otomatis") as ApiResult.Success).data
            assertTrue(searched.any { it.id == id })
        } finally {
            safeApiCall { api.deleteEbook(id) }
            auth.logout()
        }
    }

    private companion object {
        /** PDF terkecil yang lolos pengecekan tanda tangan `%PDF-` di server. */
        const val MINIMAL_PDF = "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n" +
            "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n" +
            "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\n" +
            "trailer<</Root 1 0 R>>\n%%EOF\n"
    }
}
