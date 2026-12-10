package com.example.sabu.data.model

import java.util.Locale

/** Format ebook yang bisa dibuka SABU (mockup 4A). */
enum class BookFormat(val label: String, val extension: String, val mimeType: String) {
    EPUB("EPUB", "epub", "application/epub+zip"),
    PDF("PDF", "pdf", "application/pdf");

    /** Nilai field `format` di API. */
    val apiValue: String get() = extension

    companion object {
        /** Deteksi dari ekstensi nama file, lalu dari MIME type. Null = tidak didukung. */
        fun detect(fileName: String, mimeType: String?): BookFormat? {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { it.extension == ext }
                ?: entries.firstOrNull { it.mimeType.equals(mimeType, ignoreCase = true) }
        }

        fun fromApi(value: String?): BookFormat? = entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
    }
}

/**
 * File yang dipilih user dari penyimpanan.
 * @param uri `content://...` dari pemilih file Android; null untuk file contoh di mode dummy.
 */
data class PickedFile(
    val uri: String?,
    val name: String,
    val sizeBytes: Long?,
    val mimeType: String?,
) {
    val format: BookFormat? get() = BookFormat.detect(name, mimeType)
    val isSupported: Boolean get() = format != null
}

/** Data yang dikirim saat menambahkan buku ke Pustaka. */
data class ImportRequest(
    val file: PickedFile,
    val title: String,
    val author: String?,
    val categoryIds: List<Long> = emptyList(),
)

/** "catatan-kuliah.epub" → "Catatan Kuliah". Dipakai sebagai judul awal sebelum diedit user. */
fun titleFromFileName(fileName: String): String {
    val base = fileName.substringBeforeLast('.', fileName)
    val words = base.replace(Regex("[-_.]+"), " ").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return "Tanpa judul"
    return words.joinToString(" ") { w -> w.replaceFirstChar { it.titlecase(Locale.ROOT) } }
}

/** Ukuran file ala Indonesia: "820 KB", "2,4 MB". */
fun formatFileSize(bytes: Long?): String? {
    if (bytes == null || bytes < 0) return null
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0)).replace('.', ',')
    }
}
