package com.example.sabu.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Model Pustaka. Bentuk JSON mengikuti kontrak API di PROGRESS.md (bagian "Kontrak API › Pustaka"). */

@Serializable
enum class BookSource {
    /** Diimpor dari penyimpanan HP (fitur 4). */
    @SerialName("local") LOCAL,

    /** Ditambahkan dari pencarian ebook eksternal (fitur 3). */
    @SerialName("external") EXTERNAL,
}

@Serializable
data class Book(
    val id: Long,
    val title: String,
    /** Null bila metadata penulis tidak ada (UI menampilkan "Penulis belum diketahui"). */
    val author: String? = null,
    val source: BookSource = BookSource.LOCAL,
    /** URL gambar sampul. Bila null, UI memakai [coverColor] sebagai sampul polos. */
    @SerialName("cover_url") val coverUrl: String? = null,
    /** Warna sampul cadangan, format "#RRGGBB". */
    @SerialName("cover_color") val coverColor: String? = null,
    @SerialName("category_ids") val categoryIds: List<Long> = emptyList(),
    /** Waktu terakhir dibaca, ISO-8601 (mis. "2026-12-05T10:15:00Z"). */
    @SerialName("last_read_at") val lastReadAt: String? = null,
    /** "epub" / "pdf". */
    val format: String? = null,
    /** Waktu ditambahkan ke Pustaka, ISO-8601. */
    @SerialName("created_at") val addedAt: String? = null,
    /** ID di sumber eksternal (hanya untuk source = external), sama dengan [ExternalBook.id]. */
    @SerialName("external_id") val externalId: String? = null,
)

@Serializable
data class Category(
    val id: Long,
    val name: String,
    @SerialName("books_count") val booksCount: Int = 0,
)

@Serializable
data class CreateCategoryRequest(val name: String)

/** Pembungkus bawaan Laravel API Resource: `{"data": ...}`. */
@Serializable
data class DataResponse<T>(val data: T)
