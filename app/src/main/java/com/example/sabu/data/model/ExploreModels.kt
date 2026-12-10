package com.example.sabu.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Buku dari sumber eksternal (Project Gutenberg, Open Library, dsb.) yang tampil di Jelajah.
 * Server yang mencari ke sumber eksternal; app hanya menampilkan hasilnya.
 */
@Serializable
data class ExternalBook(
    /** ID dari server, mis. "gutenberg-12345". Dipakai saat menambahkan ke Pustaka. */
    val id: String,
    val title: String,
    val author: String? = null,
    /** Nama sumber untuk ditampilkan, mis. "Project Gutenberg". */
    @SerialName("source_name") val sourceName: String,
    /** "epub" / "pdf". */
    val format: String? = null,
    @SerialName("size_bytes") val sizeBytes: Long? = null,
    @SerialName("cover_url") val coverUrl: String? = null,
    @SerialName("cover_color") val coverColor: String? = null,
    /** ID buku di Pustaka user bila buku ini sudah pernah ditambahkan; null = belum. */
    @SerialName("library_book_id") val libraryBookId: Long? = null,
    /** Kategori tempat buku ini berada di Pustaka user (kosong bila belum ditambahkan). */
    @SerialName("category_ids") val categoryIds: List<Long> = emptyList(),
) {
    val isInLibrary: Boolean get() = libraryBookId != null
}

/** Satu rak di beranda Jelajah, mis. "Populer minggu ini". */
@Serializable
data class ExploreSection(
    val id: String,
    val title: String,
    val books: List<ExternalBook> = emptyList(),
)

/** Body `POST /api/books/external`. */
@Serializable
data class AddExternalBookRequest(
    @SerialName("external_id") val externalId: String,
    @SerialName("category_ids") val categoryIds: List<Long>,
)
