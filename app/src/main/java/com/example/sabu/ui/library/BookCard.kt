package com.example.sabu.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.BookSource
import com.example.sabu.ui.theme.SabuInk
import com.example.sabu.ui.theme.SabuPaper
import com.example.sabu.ui.theme.SabuTeal

const val UNKNOWN_AUTHOR = "Penulis belum diketahui"

val BookSource.label: String
    get() = when (this) {
        BookSource.LOCAL -> "Lokal"
        BookSource.EXTERNAL -> "Eksternal"
    }

/** Warna sampul dari "#RRGGBB"; teal SABU bila kosong atau tidak valid. */
fun Book.coverColorOrDefault(): Color =
    coverColor?.let { runCatching { Color(it.toColorInt()) }.getOrNull() } ?: SabuTeal

/**
 * Kartu buku di grid Pustaka (mockup 2A): sampul berwarna 166dp dengan label sumber
 * dan judul serif, lalu judul (maks 2 baris) & penulis di bawahnya.
 * TODO: tampilkan gambar [Book.coverUrl] (mis. dengan Coil) bila tersedia.
 */
@Composable
fun BookCard(book: Book, onClick: () -> Unit, modifier: Modifier = Modifier, isNew: Boolean = false) {
    val author = book.author ?: UNKNOWN_AUTHOR
    val badge = if (isNew) "Baru · ${book.source.label}" else book.source.label
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        // Buku baru diimpor diberi bingkai teal (mockup 4E).
        border = if (isNew) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = buildString {
                if (isNew) append("Baru. ")
                append("${book.title}, $author, sumber ${book.source.label.lowercase()}")
            }
        },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp)
                .background(book.coverColorOrDefault())
                .padding(8.dp),
        ) {
            Text(
                text = badge,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = SabuInk,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .background(SabuPaper, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .clearAndSetSemantics { },
            )
            Text(
                text = book.title,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = SabuPaper,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).clearAndSetSemantics { },
            )
        }
        Column(Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = author,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
