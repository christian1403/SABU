package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.BookFormat
import com.example.sabu.data.model.BookSource
import com.example.sabu.data.model.Category
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Data Pustaka dummy, sama dengan isi mockup 2A–2C:
 * 9 buku, 5 kategori; "Hikayat" berisi 2 buku, "Puisi" sengaja kosong (empty state 2C).
 * Buku hasil impor dan kategori baru ditambahkan ke sini (hanya di memori).
 */
class FakeLibraryRepository(private val networkDelayMs: Long = 700) : LibraryRepository {

    private val mutex = Mutex()

    private val categories = mutableListOf(
        Category(1, "Novel"),
        Category(2, "Hikayat"),
        Category(3, "Surat & Memoar"),
        Category(4, "Kuliah"),
        Category(5, "Puisi"),
    )
    private var nextCategoryId = 6L

    // Urutan awal = terakhir dibaca (paling atas paling baru).
    private val books = mutableListOf(
        book(1, "Max Havelaar", "Multatuli", BookSource.EXTERNAL, "#2F4B3A", 1, "gutenberg-max-havelaar"),
        book(2, "Habis Gelap Terbitlah Terang", "R.A. Kartini", BookSource.EXTERNAL, "#6B3A0A", 3, "openlib-habis-gelap"),
        book(3, "Catatan Kuliah", null, BookSource.LOCAL, "#47473F", 4),
        book(4, "Hikayat Abdullah", "Abdullah Munsyi", BookSource.EXTERNAL, "#1E5A6B", 2, "openlib-hikayat-abdullah"),
        book(5, "Siti Nurbaya", "Marah Rusli", BookSource.EXTERNAL, "#8A4B12", 1, "gutenberg-siti-nurbaya"),
        book(6, "Hikayat Hang Tuah", "Anonim", BookSource.EXTERNAL, "#5C4300", 2, "gutenberg-hang-tuah"),
        book(7, "Salah Asuhan", "Abdoel Moeis", BookSource.LOCAL, "#004E5D", 1),
        book(8, "Azab dan Sengsara", "Merari Siregar", BookSource.LOCAL, "#2F4B3A", 1),
        book(9, "Modul Algoritma", null, BookSource.LOCAL, "#47473F", 4),
    )
    private var nextBookId = 10L

    override suspend fun getCategories(): ApiResult<List<Category>> {
        delay(networkDelayMs)
        return mutex.withLock {
            ApiResult.Success(categories.map { c -> c.copy(booksCount = books.count { c.id in it.categoryIds }) })
        }
    }

    override suspend fun getBooks(categoryId: Long?, query: String?): ApiResult<List<Book>> {
        delay(networkDelayMs)
        val q = query?.trim().orEmpty()
        val result = mutex.withLock { books.toList() }
            .filter { categoryId == null || categoryId in it.categoryIds }
            .filter {
                q.isEmpty() ||
                    it.title.contains(q, ignoreCase = true) ||
                    it.author.orEmpty().contains(q, ignoreCase = true)
            }
            // Paling baru dibaca ATAU ditambahkan di atas (buku hasil impor langsung muncul pertama, mockup 4E).
            .sortedByDescending { maxOf(it.lastReadAt.orEmpty(), it.addedAt.orEmpty()) }
        return ApiResult.Success(result)
    }

    override suspend fun createCategory(name: String): ApiResult<Category> {
        delay(networkDelayMs / 2)
        val trimmed = name.trim()
        return mutex.withLock {
            val error = when {
                trimmed.isEmpty() -> "Nama kategori wajib diisi."
                categories.any { it.name.equals(trimmed, ignoreCase = true) } -> "Kategori “$trimmed” sudah ada."
                else -> null
            }
            if (error != null) {
                ApiResult.HttpError(422, error, mapOf("name" to error))
            } else {
                val category = Category(nextCategoryId++, trimmed)
                categories += category
                ApiResult.Success(category)
            }
        }
    }

    /** Dipakai [FakeImportRepository]: menyimpan buku hasil impor. */
    suspend fun addImportedBook(title: String, author: String?, categoryIds: List<Long>, format: BookFormat): Book =
        mutex.withLock {
            val id = nextBookId++
            Book(
                id = id,
                title = title,
                author = author,
                source = BookSource.LOCAL,
                coverColor = COVER_PALETTE[(id % COVER_PALETTE.size).toInt()],
                categoryIds = categoryIds.filter { cid -> categories.any { it.id == cid } },
                format = format.apiValue,
                addedAt = nowIso(),
            ).also { books += it }
        }

    /** Dipakai [FakeExploreRepository]: buku di Pustaka berdasarkan ID eksternalnya. */
    suspend fun booksByExternalId(): Map<String, Book> =
        mutex.withLock { books.filter { it.externalId != null }.associateBy { it.externalId!! } }

    /**
     * Dipakai [FakeExploreRepository]: tambahkan buku eksternal ke Pustaka,
     * atau ganti kategorinya bila sudah ada. Kembali dengan buku hasilnya.
     */
    suspend fun upsertExternalBook(
        externalId: String,
        title: String,
        author: String?,
        format: String?,
        coverColor: String?,
        categoryIds: List<Long>,
    ): Book = mutex.withLock {
        val validCategories = categoryIds.filter { cid -> categories.any { it.id == cid } }.distinct()
        val index = books.indexOfFirst { it.externalId == externalId }
        if (index >= 0) {
            books[index] = books[index].copy(categoryIds = validCategories)
            books[index]
        } else {
            Book(
                id = nextBookId++,
                title = title,
                author = author,
                source = BookSource.EXTERNAL,
                coverColor = coverColor,
                categoryIds = validCategories,
                format = format,
                addedAt = nowIso(),
                externalId = externalId,
            ).also { books += it }
        }
    }

    private fun book(
        id: Long,
        title: String,
        author: String?,
        source: BookSource,
        color: String,
        categoryId: Long,
        externalId: String? = null,
    ) =
        Book(
            externalId = externalId,
            id = id,
            title = title,
            author = author,
            source = source,
            coverColor = color,
            categoryIds = listOf(categoryId),
            // Dihitung mundur dari sekarang (id 1 = 1 jam lalu, id 2 = 2 jam lalu, ...) supaya urutan
            // "terakhir dibaca" konsisten dan buku hasil impor (sekarang) selalu paling atas.
            lastReadAt = isoAt(System.currentTimeMillis() - id * HOUR_MS),
            format = if (source == BookSource.LOCAL && id % 2 == 1L) "pdf" else "epub",
            addedAt = isoAt(System.currentTimeMillis() - 30 * 24 * HOUR_MS),
        )

    private companion object {
        val COVER_PALETTE = listOf("#2F4B3A", "#6B3A0A", "#1E5A6B", "#8A4B12", "#5C4300", "#004E5D", "#47473F")

        const val HOUR_MS = 3_600_000L

        fun isoAt(epochMs: Long): String =
            SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT)
                .apply { timeZone = TimeZone.getTimeZone("UTC") }
                .format(Date(epochMs))

        fun nowIso(): String = isoAt(System.currentTimeMillis())
    }
}
