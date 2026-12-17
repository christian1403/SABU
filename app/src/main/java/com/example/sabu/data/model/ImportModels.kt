package com.example.sabu.data.model

import java.util.Locale

enum class BookFormat(val label: String, val extension: String, val mimeType: String) {
    EPUB("EPUB", "epub", "application/epub+zip"),
    PDF("PDF", "pdf", "application/pdf");

    val apiValue: String get() = extension

    companion object {
        fun detect(fileName: String, mimeType: String?): BookFormat? {
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return entries.firstOrNull { it.extension == ext }
                ?: entries.firstOrNull { it.mimeType.equals(mimeType, ignoreCase = true) }
        }

        fun fromApi(value: String?): BookFormat? = entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) }
    }
}

data class PickedFile(
    val uri: String?,
    val name: String,
    val sizeBytes: Long?,
    val mimeType: String?,
) {
    val format: BookFormat? get() = BookFormat.detect(name, mimeType)
    val isSupported: Boolean get() = format != null
}

data class ImportRequest(
    val file: PickedFile,
    val title: String,
    val author: String?,
    val categoryIds: List<Long> = emptyList(),
    val coverUri: String? = null,
)

fun titleFromFileName(fileName: String): String {
    val base = fileName.substringBeforeLast('.', fileName)
    val words = base.replace(Regex("[-_.]+"), " ").trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return "Tanpa judul"
    return words.joinToString(" ") { w -> w.replaceFirstChar { it.titlecase(Locale.ROOT) } }
}

fun formatFileSize(bytes: Long?): String? {
    if (bytes == null || bytes < 0) return null
    return when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "${bytes / 1024} KB"
        else -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0)).replace('.', ',')
    }
}
