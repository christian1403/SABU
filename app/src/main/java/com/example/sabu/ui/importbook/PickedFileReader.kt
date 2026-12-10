package com.example.sabu.ui.importbook

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.sabu.data.model.PickedFile

/** Membaca nama, ukuran, dan tipe file dari URI hasil pemilih file Android (mockup 4B). */
fun readPickedFile(context: Context, uri: Uri): PickedFile {
    var name: String? = null
    var size: Long? = null
    runCatching {
        context.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null,
        )?.use { c ->
            if (c.moveToFirst()) {
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0 && !c.isNull(nameIdx)) name = c.getString(nameIdx)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (sizeIdx >= 0 && !c.isNull(sizeIdx)) size = c.getLong(sizeIdx)
            }
        }
    }
    return PickedFile(
        uri = uri.toString(),
        name = name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "file",
        sizeBytes = size,
        mimeType = context.contentResolver.getType(uri),
    )
}

/**
 * File contoh untuk mode dummy (emulator biasanya tidak punya file EPUB/PDF).
 * Hanya muncul bila `USE_DUMMY_LIBRARY = true`.
 */
object SampleFiles {
    /** Satu file → langsung ke layar "Periksa detail buku" (4C). */
    val single = listOf(PickedFile(null, "catatan-kuliah.epub", 2_516_582, "application/epub+zip"))

    /** Lima file, satu .docx → dialog format tidak didukung (4F), lalu progres 4 file (4D). */
    val multiple = listOf(
        PickedFile(null, "modul-algoritma.pdf", 5_400_000, "application/pdf"),
        PickedFile(null, "salah-asuhan.epub", 1_200_000, "application/epub+zip"),
        PickedFile(null, "catatan-bab-3.docx", 300_000, "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
        PickedFile(null, "siti-nurbaya.epub", 1_800_000, "application/epub+zip"),
        PickedFile(null, "azab-dan-sengsara.pdf", 3_100_000, "application/pdf"),
    )
}
