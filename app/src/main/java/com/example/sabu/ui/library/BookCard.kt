package com.example.sabu.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import com.example.sabu.BuildConfig
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.BookSource
import com.example.sabu.data.remote.ServerUrls
import com.example.sabu.ui.components.SabuIcons
import com.example.sabu.ui.theme.SabuInk
import com.example.sabu.ui.theme.SabuPaper
import com.example.sabu.ui.theme.SabuTeal

const val UNKNOWN_AUTHOR = "Penulis belum diketahui"

val BookSource.label: String
    get() = when (this) {
        BookSource.LOCAL -> "Lokal"
        BookSource.EXTERNAL -> "Eksternal"
    }

fun Book.coverColorOrDefault(): Color =
    coverColor?.let { runCatching { Color(it.toColorInt()) }.getOrNull() } ?: SabuTeal

fun Book.coverImageUrl(): String? =
    coverUrl?.takeIf { it.isNotBlank() }?.let { ServerUrls.reachable(it, BuildConfig.API_BASE_URL) }

@Composable
fun BookCard(
    book: Book,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
    onDelete: (() -> Unit)? = null,
    onEditCategories: () -> Unit = {},
) {
    val author = book.author ?: UNKNOWN_AUTHOR
    val badge = if (isNew) "Baru · ${book.source.label}" else book.source.label
    val shape = RoundedCornerShape(12.dp)
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = if (isNew) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = modifier
            .clip(shape)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onDelete?.let { { menuOpen = true } },
                onLongClickLabel = onDelete?.let { "Buka aksi buku" },
            )
            .semantics(mergeDescendants = true) {
                contentDescription = buildString {
                    if (isNew) append("Baru. ")
                    append("${book.title}, $author, sumber ${book.source.label.lowercase()}")
                }
                if (onDelete != null) {
                    customActions = listOf(
                        CustomAccessibilityAction("Atur kategori") { onEditCategories(); true },
                        CustomAccessibilityAction("Hapus") { onDelete(); true },
                    )
                }
            },
    ) {
        val coverUrl = book.coverImageUrl()
        var coverLoaded by remember(coverUrl) { mutableStateOf(false) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp)
                .background(book.coverColorOrDefault()),
        ) {
            if (!coverLoaded) {
                Text(
                    text = book.title,
                    fontFamily = FontFamily.Serif,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    color = SabuPaper,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).clearAndSetSemantics { },
                )
            }
            if (coverUrl != null) {
                AsyncImage(
                    model = coverUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onState = { coverLoaded = it is AsyncImagePainter.State.Success },
                    modifier = Modifier.matchParentSize(),
                )
            }
            Text(
                text = badge,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = SabuInk,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .background(SabuPaper, RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .clearAndSetSemantics { },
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = author,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (onDelete != null) {
                    Box {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                            IconButton(
                                onClick = { menuOpen = true },
                                modifier = Modifier.size(28.dp).offset(x = 6.dp).clearAndSetSemantics { },
                            ) {
                                Icon(
                                    SabuIcons.MoreVert,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        BookActionsMenu(
                            expanded = menuOpen,
                            onDismiss = { menuOpen = false },
                            onEditCategories = onEditCategories,
                            onDelete = onDelete,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BookActionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEditCategories: () -> Unit,
    onDelete: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        DropdownMenuItem(
            text = { Text("Atur kategori") },
            leadingIcon = { Icon(SabuIcons.Folder, contentDescription = null) },
            onClick = {
                onDismiss()
                onEditCategories()
            },
        )
        DropdownMenuItem(
            text = { Text("Hapus", color = MaterialTheme.colorScheme.error) },
            leadingIcon = { Icon(SabuIcons.Trash, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            onClick = {
                onDismiss()
                onDelete()
            },
        )
    }
}

@Composable
fun DeleteBookDialog(book: Book, isDeleting: Boolean, error: String?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        icon = { Icon(SabuIcons.Trash, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Hapus buku ini?", textAlign = TextAlign.Center) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("“${book.title}” akan dihapus dari Pustaka dan dari server. Tindakan ini tidak bisa dibatalkan.")
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDeleting) {
                if (isDeleting) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        if (error != null) "Coba lagi" else "Hapus",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) { Text("Batal", fontWeight = FontWeight.SemiBold) }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    )
}
