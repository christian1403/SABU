package com.example.sabu.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.Category
import com.example.sabu.ui.components.SabuIcons
import com.example.sabu.ui.explore.CategoryRow
import com.example.sabu.ui.theme.SABUTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorySheet(isBusy: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val busy by rememberUpdatedState(isBusy)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true, confirmValueChange = { !busy }),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        SheetColumn(content)
    }
}

@Composable
private fun SheetColumn(content: @Composable ColumnScope.() -> Unit) = Column(
    modifier = Modifier
        .verticalScroll(rememberScrollState())
        .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
        .navigationBarsPadding(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    content = content,
)

@Composable
fun BookCategoriesSheet(
    state: BookCategoriesState,
    categories: List<Category>,
    categoriesError: String?,
    onToggle: (Long) -> Unit,
    onNewCategory: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) = CategorySheet(state.isSaving, onDismiss) {
    BookCategoriesContent(state, categories, categoriesError, onToggle, onNewCategory, onSave, onDismiss)
}

@Composable
private fun BookCategoriesContent(
    state: BookCategoriesState,
    categories: List<Category>,
    categoriesError: String?,
    onToggle: (Long) -> Unit,
    onNewCategory: () -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
) {
    SheetTitle("Atur kategori")
    Text(
        state.book.title,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    Column {
        CategoriesPlaceholder(categories, categoriesError)
        categories.forEach { category ->
            CategoryRow(
                category = category,
                checked = category.id in state.selectedIds,
                enabled = !state.isSaving,
                onToggle = { onToggle(category.id) },
            )
        }
        NewCategoryButton(enabled = !state.isSaving, onClick = onNewCategory)
    }
    state.error?.let { ErrorText(it) }
    Button(onClick = onSave, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth().height(48.dp)) {
        if (state.isSaving) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Text("Simpan", fontWeight = FontWeight.SemiBold)
        }
    }
    TextButton(onClick = onDismiss, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth()) {
        Text("Batal", fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ManageCategoriesSheet(
    categories: List<Category>,
    categoriesError: String?,
    onNewCategory: () -> Unit,
    onRename: (Category) -> Unit,
    onDelete: (Category) -> Unit,
    onDismiss: () -> Unit,
) = CategorySheet(isBusy = false, onDismiss = onDismiss) {
    ManageCategoriesContent(categories, categoriesError, onNewCategory, onRename, onDelete)
}

@Composable
private fun ManageCategoriesContent(
    categories: List<Category>,
    categoriesError: String?,
    onNewCategory: () -> Unit,
    onRename: (Category) -> Unit,
    onDelete: (Category) -> Unit,
) {
    SheetTitle("Kelola kategori")
    Column {
        CategoriesPlaceholder(categories, categoriesError)
        categories.forEach { category ->
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(category.name, fontSize = 16.sp, lineHeight = 24.sp)
                    Text(
                        "${category.booksCount} buku",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = { onRename(category) },
                    modifier = Modifier.semantics { contentDescription = "Ubah nama ${category.name}" },
                ) { Text("Ubah", fontWeight = FontWeight.SemiBold) }
                IconButton(onClick = { onDelete(category) }) {
                    Icon(
                        SabuIcons.Trash,
                        contentDescription = "Hapus kategori ${category.name}",
                        tint = MaterialTheme.colorScheme.error,
                    )
                }
            }
        }
        NewCategoryButton(enabled = true, onClick = onNewCategory)
    }
}

@Composable
fun DeleteCategoryDialog(state: DeleteCategoryState, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(SabuIcons.Trash, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
        title = { Text("Hapus kategori ini?", textAlign = TextAlign.Center) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Kategori “${state.category.name}” akan dihapus. Buku di dalamnya tetap ada di Pustaka.")
                state.error?.let { ErrorText(it) }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !state.isDeleting) {
                if (state.isDeleting) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                } else {
                    Text("Hapus", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isDeleting) { Text("Batal", fontWeight = FontWeight.SemiBold) }
        },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    )
}

@Composable
private fun SheetTitle(text: String) =
    Text(text, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)

@Composable
private fun ErrorText(text: String) =
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)

@Composable
private fun CategoriesPlaceholder(categories: List<Category>, error: String?) {
    when {
        error != null -> ErrorText("Kategori belum bisa dimuat. $error")
        categories.isEmpty() -> Text(
            "Belum ada kategori. Buat satu supaya buku mudah ditemukan.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NewCategoryButton(enabled: Boolean, onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        contentPadding = PaddingValues(horizontal = 0.dp),
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(SabuIcons.Plus, contentDescription = null)
            Text("Kategori baru", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

private val previewCategories = listOf(Category(1, "Novel", 4), Category(2, "Hikayat", 2))

@Preview(name = "Atur kategori buku", showBackground = true, widthDp = 390)
@Composable
private fun BookCategoriesPreview() = SABUTheme(darkTheme = false) {
    SheetColumn {
        BookCategoriesContent(
            BookCategoriesState(Book(1, "Hikayat Abdullah"), setOf(2)), previewCategories, null, {}, {}, {}, {},
        )
    }
}

@Preview(name = "Kelola kategori", showBackground = true, widthDp = 390)
@Composable
private fun ManageCategoriesPreview() = SABUTheme(darkTheme = false) {
    SheetColumn { ManageCategoriesContent(previewCategories, null, {}, {}, {}) }
}
