package com.example.sabu.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Satu ebook dari API SABU v1 (`EbookResource` di Laravel): `GET /ebooks`, `POST /ebooks`, `GET /ebooks/{id}`.
 * Nama field mengikuti server (bahasa Indonesia); app memakai [toBook] untuk mengubahnya ke model [Book].
 */
@Serializable
data class EbookDto(
    val id: Long,
    @SerialName("owner_id") val ownerId: Long? = null,
    val judul: String,
    val penulis: String? = null,
    val tahun: Int? = null,
    val deskripsi: String? = null,
    /** "lokal" (diunggah user) / "eksternal" (katalog server). */
    @SerialName("sumber_tipe") val sumberTipe: String? = null,
    @SerialName("sumber_nama") val sumberNama: String? = null,
    /** "pdf" / "epub". */
    @SerialName("format_file") val formatFile: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("mime_type") val mimeType: String? = null,
    @SerialName("ukuran_byte") val ukuranByte: Long? = null,
    @SerialName("ukuran_label") val ukuranLabel: String? = null,
    /** URL bertanda tangan (berlaku 24 jam); null = belum ada sampul. */
    @SerialName("sampul_url") val sampulUrl: String? = null,
    @SerialName("download_url") val downloadUrl: String? = null,
    @SerialName("read_url") val readUrl: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
)

/** `meta` pada respons daftar terpaginasi. */
@Serializable
data class PageMeta(
    @SerialName("current_page") val currentPage: Int = 1,
    @SerialName("per_page") val perPage: Int = 15,
    val total: Int = 0,
    @SerialName("last_page") val lastPage: Int = 1,
)

/** Teks penulis bawaan server bila kosong; di app ditampilkan sebagai "Penulis belum diketahui" juga. */
private const val SERVER_UNKNOWN_AUTHOR = "Penulis belum diketahui"

/** Warna sampul polos (server belum menyimpan warna sampul), dipilih tetap dari ID. */
private val COVER_COLORS = listOf("#2F4B3A", "#6B3A0A", "#1E5A6B", "#8A4B12", "#5C4300", "#004E5D", "#47473F")

fun EbookDto.toBook(categoryIds: List<Long> = emptyList()): Book = Book(
    id = id,
    title = judul,
    author = penulis?.trim()?.takeIf { it.isNotEmpty() && it != SERVER_UNKNOWN_AUTHOR },
    source = if (sumberTipe.equals("eksternal", ignoreCase = true)) BookSource.EXTERNAL else BookSource.LOCAL,
    coverUrl = sampulUrl,
    coverColor = COVER_COLORS[(id % COVER_COLORS.size).toInt()],
    categoryIds = categoryIds,
    format = formatFile,
    addedAt = createdAt,
)
