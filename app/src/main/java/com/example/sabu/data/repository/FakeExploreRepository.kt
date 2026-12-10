package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.ExploreSection
import com.example.sabu.data.model.ExternalBook
import kotlinx.coroutines.delay

/**
 * Jelajah dummy. Katalog berisi karya sastra Indonesia/Melayu lama, isinya sama dengan mockup 3A–3C.
 * Status "sudah di Pustaka" diambil dari [FakeLibraryRepository] lewat `externalId`, dan menambahkan
 * buku ke kategori langsung mengubah dummy Pustaka.
 *
 * Kata kunci khusus untuk mencoba tampilan:
 * - mengandung "offline" → gagal koneksi (mockup 3G)
 * - mengandung "error"   → server error
 */
class FakeExploreRepository(
    private val library: FakeLibraryRepository,
    private val networkDelayMs: Long = 900,
) : ExploreRepository {

    private val catalog = listOf(
        ext("gutenberg-max-havelaar", "Max Havelaar", "Multatuli", GUTENBERG, "epub", 2_100_000, "#2F4B3A"),
        ext("gutenberg-siti-nurbaya", "Siti Nurbaya", "Marah Rusli", GUTENBERG, "epub", 1_600_000, "#8A4B12"),
        ext("openlib-habis-gelap", "Habis Gelap Terbitlah Terang", "R.A. Kartini", OPEN_LIBRARY, "pdf", 4_300_000, "#6B3A0A"),
        ext("gutenberg-salah-asuhan", "Salah Asuhan", "Abdoel Moeis", GUTENBERG, "epub", 1_300_000, "#004E5D"),
        ext("openlib-layar-terkembang", "Layar Terkembang", "Sutan Takdir Alisjahbana", OPEN_LIBRARY, "epub", 1_500_000, "#1E5A6B"),
        ext("gutenberg-azab-sengsara", "Azab dan Sengsara", "Merari Siregar", GUTENBERG, "epub", 1_000_000, "#2F4B3A"),

        ext("gutenberg-hang-tuah", "Hikayat Hang Tuah", "Anonim", GUTENBERG, "epub", 1_800_000, "#2F4B3A"),
        ext("openlib-hikayat-abdullah", "Hikayat Abdullah", "Abdullah Munsyi", OPEN_LIBRARY, "pdf", 3_200_000, "#5C4300"),
        ext("gutenberg-raja-pasai", "Hikayat Raja-Raja Pasai", "Anonim", GUTENBERG, "epub", 900_000, "#1E5A6B"),
        ext("openlib-bayan-budiman", "Hikayat Bayan Budiman", "Anonim", OPEN_LIBRARY, "epub", 1_100_000, "#8A4B12"),
        ext("gutenberg-indera-bangsawan", "Hikayat Indera Bangsawan", "Anonim", GUTENBERG, "epub", 1_400_000, "#004E5D"),

        ext("gutenberg-gurindam", "Gurindam Dua Belas", "Raja Ali Haji", GUTENBERG, "epub", 300_000, "#47473F"),
        ext("openlib-syair-bidasari", "Syair Bidasari", "Anonim", OPEN_LIBRARY, "pdf", 2_000_000, "#6B3A0A"),
        ext("gutenberg-abdul-muluk", "Syair Abdul Muluk", "Raja Ali Haji", GUTENBERG, "epub", 700_000, "#5C4300"),
        ext("openlib-ken-tambuhan", "Syair Ken Tambuhan", "Anonim", OPEN_LIBRARY, "epub", 800_000, "#2F4B3A"),
    ).associateBy { it.id }

    private val sections = listOf(
        Triple(
            "popular", "Populer minggu ini",
            listOf(
                "gutenberg-max-havelaar", "gutenberg-siti-nurbaya", "openlib-habis-gelap",
                "gutenberg-salah-asuhan", "openlib-layar-terkembang", "gutenberg-azab-sengsara",
            ),
        ),
        Triple(
            "hikayat", "Hikayat & sastra lama",
            listOf(
                "gutenberg-hang-tuah", "openlib-hikayat-abdullah", "gutenberg-raja-pasai",
                "openlib-bayan-budiman", "gutenberg-indera-bangsawan",
            ),
        ),
        Triple(
            "syair", "Syair & gurindam",
            listOf("gutenberg-gurindam", "openlib-syair-bidasari", "gutenberg-abdul-muluk", "openlib-ken-tambuhan"),
        ),
    )

    override suspend fun getSections(): ApiResult<List<ExploreSection>> {
        delay(networkDelayMs)
        val owned = library.booksByExternalId()
        return ApiResult.Success(
            sections.map { (id, title, ids) ->
                ExploreSection(id, title, ids.take(SECTION_PREVIEW_SIZE).map { catalog.getValue(it).withLibrary(owned) })
            }
        )
    }

    override suspend fun getSectionBooks(sectionId: String): ApiResult<List<ExternalBook>> {
        delay(networkDelayMs)
        val section = sections.firstOrNull { it.first == sectionId }
            ?: return ApiResult.HttpError(404, "Rak tidak ditemukan.")
        val owned = library.booksByExternalId()
        return ApiResult.Success(section.third.map { catalog.getValue(it).withLibrary(owned) })
    }

    override suspend fun search(query: String): ApiResult<List<ExternalBook>> {
        delay(networkDelayMs)
        val q = query.trim().lowercase()
        if ("offline" in q) {
            return ApiResult.NetworkError("Pencarian eksternal butuh internet.")
        }
        if ("error" in q) {
            return ApiResult.HttpError(500, "Server sumber eksternal sedang bermasalah. Coba lagi nanti.")
        }
        // Semua kata harus cocok di judul atau penulis, jadi "hikayat kancil 3" tidak menemukan apa-apa (mockup 3F).
        val words = q.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val owned = library.booksByExternalId()
        val results = catalog.values.filter { book ->
            val haystack = "${book.title} ${book.author.orEmpty()}".lowercase()
            words.isNotEmpty() && words.all { it in haystack }
        }
        return ApiResult.Success(results.map { it.withLibrary(owned) })
    }

    override suspend fun addToLibrary(externalId: String, categoryIds: List<Long>): ApiResult<Book> {
        delay(networkDelayMs / 2)
        val book = catalog[externalId] ?: return ApiResult.HttpError(404, "Buku tidak ditemukan di sumber eksternal.")
        return ApiResult.Success(
            library.upsertExternalBook(
                externalId = book.id,
                title = book.title,
                author = book.author,
                format = book.format,
                coverColor = book.coverColor,
                categoryIds = categoryIds,
            )
        )
    }

    private fun ExternalBook.withLibrary(owned: Map<String, Book>): ExternalBook {
        val mine = owned[id] ?: return this
        return copy(libraryBookId = mine.id, categoryIds = mine.categoryIds)
    }

    private companion object {
        const val GUTENBERG = "Project Gutenberg"
        const val OPEN_LIBRARY = "Open Library"
        const val SECTION_PREVIEW_SIZE = 4

        fun ext(id: String, title: String, author: String, source: String, format: String, size: Long, color: String) =
            ExternalBook(id, title, author, source, format, size, coverColor = color)
    }
}
