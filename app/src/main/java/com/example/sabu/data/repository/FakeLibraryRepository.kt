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

    override suspend fun renameCategory(id: Long, name: String): ApiResult<Category> {
        delay(networkDelayMs / 2)
        val trimmed = name.trim()
        return mutex.withLock {
            val index = categories.indexOfFirst { it.id == id }
            val error = when {
                index < 0 -> return ApiResult.HttpError(404, "Kategori tidak ditemukan.")
                trimmed.isEmpty() -> "Nama kategori wajib diisi."
                categories.any { it.id != id && it.name.equals(trimmed, ignoreCase = true) } -> "Kategori “$trimmed” sudah ada."
                else -> null
            }
            if (error != null) {
                ApiResult.HttpError(422, error, mapOf("name" to error))
            } else {
                categories[index] = categories[index].copy(name = trimmed)
                ApiResult.Success(categories[index])
            }
        }
    }

    override suspend fun deleteCategory(id: Long): ApiResult<Unit> {
        delay(networkDelayMs / 2)
        mutex.withLock {
            categories.removeAll { it.id == id }
            books.replaceAll { it.copy(categoryIds = it.categoryIds - id) }
        }
        return ApiResult.Success(Unit)
    }

    override suspend fun setBookCategories(bookId: Long, categoryIds: List<Long>): ApiResult<Book> {
        delay(networkDelayMs / 2)
        return mutex.withLock {
            val index = books.indexOfFirst { it.id == bookId }
            if (index < 0) return ApiResult.HttpError(404, "Buku tidak ditemukan.")
            books[index] = books[index].copy(categoryIds = categoryIds.filter { id -> categories.any { it.id == id } })
            ApiResult.Success(books[index])
        }
    }

    suspend fun addImportedBook(
        title: String,
        author: String?,
        categoryIds: List<Long>,
        format: BookFormat,
        coverUrl: String? = null,
    ): Book =
        mutex.withLock {
            val id = nextBookId++
            Book(
                id = id,
                title = title,
                author = author,
                source = BookSource.LOCAL,
                coverUrl = coverUrl,
                coverColor = COVER_PALETTE[(id % COVER_PALETTE.size).toInt()],
                categoryIds = categoryIds.filter { cid -> categories.any { it.id == cid } },
                format = format.apiValue,
                addedAt = nowIso(),
            ).also { books += it }
        }

    override suspend fun deleteBook(id: Long): ApiResult<Unit> {
        delay(networkDelayMs)
        mutex.withLock { books.removeAll { it.id == id } }
        return ApiResult.Success(Unit)
    }

    suspend fun booksByExternalId(): Map<String, Book> =
        mutex.withLock { books.filter { it.externalId != null }.associateBy { it.externalId!! } }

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
