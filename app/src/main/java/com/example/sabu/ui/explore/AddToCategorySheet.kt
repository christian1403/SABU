package com.example.sabu.ui.explore

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sabu.data.model.Category
import com.example.sabu.data.model.ExternalBook
import com.example.sabu.data.model.formatFileSize
import com.example.sabu.ui.components.SabuIcons
import com.example.sabu.ui.theme.SABUTheme

/** Sheet "Tambahkan ke kategori" (3C) dan "Kategori baru" (3D) di dalam sheet yang sama. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToCategorySheet(
    state: AddToCategoryState,
    onToggle: (Long) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onShowNewCategory: () -> Unit,
    onBackToList: () -> Unit,
    onNewCategoryNameChange: (String) -> Unit,
    onCreateAndAdd: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !state.isSaving },
    )
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        if (state.showNewCategory) {
            NewCategoryContent(state, onBackToList, onNewCategoryNameChange, onCreateAndAdd, onDismiss)
        } else {
            CategoryListContent(state, onToggle, onSave, onDismiss, onShowNewCategory)
        }
    }
}

@Composable
private fun CategoryListContent(
    state: AddToCategoryState,
    onToggle: (Long) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    onShowNewCategory: () -> Unit,
) {
    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            if (state.book.isInLibrary) "Atur kategori" else "Tambahkan ke kategori",
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.SemiBold,
        )
        BookSummary(state.book)

        Column {
            when {
                state.categoriesLoading -> Box(Modifier.fillMaxWidth().height(56.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
                }
                state.categories.isEmpty() -> Text(
                    "Belum ada kategori. Buat satu supaya buku mudah ditemukan.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                else -> state.categories.forEach { category ->
                    CategoryRow(
                        category = category,
                        checked = category.id in state.selectedIds,
                        enabled = !state.isSaving,
                        onToggle = { onToggle(category.id) },
                    )
                }
            }
            TextButton(
                onClick = onShowNewCategory,
                enabled = !state.isSaving && !state.categoriesLoading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 0.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Icon(SabuIcons.Plus, contentDescription = null)
                    Text("Kategori baru", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        state.saveError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }

        Button(
            onClick = onSave,
            enabled = !state.isSaving && !state.categoriesLoading,
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
            } else {
                Text("Simpan", fontWeight = FontWeight.SemiBold)
            }
        }
        TextButton(onClick = onDismiss, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth().height(40.dp)) {
            Text("Batal", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BookSummary(book: ExternalBook) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(12.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SmallCover(book, width = 40, height = 60)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(book.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                listOfNotNull(book.author, book.format?.uppercase(), formatFileSize(book.sizeBytes)).joinToString(" · "),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CategoryRow(category: Category, checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() }),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled, modifier = Modifier.padding(end = 12.dp))
        Text(category.name, fontSize = 16.sp, lineHeight = 24.sp, modifier = Modifier.weight(1f))
        Text("${category.booksCount} buku", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun NewCategoryContent(
    state: AddToCategoryState,
    onBack: () -> Unit,
    onNameChange: (String) -> Unit,
    onCreateAndAdd: () -> Unit,
    onDismiss: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Column(
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp)
            .navigationBarsPadding()
            .imePadding(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(Modifier.padding(start = 0.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, enabled = !state.isSaving, modifier = Modifier.padding(end = 4.dp)) {
                Icon(SabuIcons.ArrowBack, contentDescription = "Kembali ke daftar kategori")
            }
            Text("Kategori baru", fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold)
        }
        OutlinedTextField(
            value = state.newCategoryName,
            onValueChange = onNameChange,
            label = { Text("Nama kategori") },
            singleLine = true,
            enabled = !state.isSaving,
            isError = state.newCategoryError != null,
            supportingText = {
                Row(Modifier.fillMaxWidth()) {
                    Text(state.newCategoryError ?: "Contoh: Sejarah, Biografi", modifier = Modifier.weight(1f))
                    Text("${state.newCategoryName.length}/${ExploreViewModel.CATEGORY_NAME_MAX}")
                }
            },
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onCreateAndAdd() }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )
        Text(
            "“${state.book.title}” langsung masuk ke kategori ini.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Button(
            onClick = onCreateAndAdd,
            enabled = !state.isSaving && state.newCategoryName.isNotBlank(),
            modifier = Modifier.fillMaxWidth().height(48.dp),
        ) {
            if (state.isSaving) {
                CircularProgressIndicator(Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
            } else {
                Text("Buat & tambahkan", fontWeight = FontWeight.SemiBold)
            }
        }
        TextButton(onClick = onDismiss, enabled = !state.isSaving, modifier = Modifier.fillMaxWidth().height(40.dp)) {
            Text("Batal", fontWeight = FontWeight.SemiBold)
        }
    }
}

// ---------- Preview (isi sheet saja, tanpa ModalBottomSheet) ----------

private val previewBook = ExternalBook(
    "openlib-hikayat-abdullah", "Hikayat Abdullah", "Abdullah Munsyi", "Open Library", "pdf", 3_200_000, coverColor = "#5C4300",
)
private val previewCategories = listOf(Category(2, "Hikayat", 2), Category(1, "Novel", 4), Category(3, "Surat & Memoar", 1))

@Preview(name = "3C · Tambahkan ke kategori", showBackground = true, backgroundColor = 0xFFF5F2EC, widthDp = 390)
@Composable
private fun CategoryListPreview() = SABUTheme(darkTheme = false) {
    CategoryListContent(
        AddToCategoryState(previewBook, previewCategories, categoriesLoading = false, selectedIds = setOf(2)),
        {}, {}, {}, {},
    )
}

@Preview(name = "3D · Kategori baru", showBackground = true, backgroundColor = 0xFFF5F2EC, widthDp = 390)
@Composable
private fun NewCategoryPreview() = SABUTheme(darkTheme = false) {
    NewCategoryContent(
        AddToCategoryState(previewBook, previewCategories, categoriesLoading = false, showNewCategory = true, newCategoryName = "Sastra Melayu"),
        {}, {}, {}, {},
    )
}
