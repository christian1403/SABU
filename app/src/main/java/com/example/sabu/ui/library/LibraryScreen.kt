package com.example.sabu.ui.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.BookSource
import com.example.sabu.data.model.Category
import com.example.sabu.data.model.User
import com.example.sabu.BuildConfig
import com.example.sabu.ui.components.MessageState
import com.example.sabu.ui.components.SabuIcons
import com.example.sabu.ui.components.UserTopBar
import com.example.sabu.ui.importbook.NewCategoryDialog
import com.example.sabu.ui.theme.SABUTheme

@Composable
fun LibraryRoute(
    user: User,
    onLogout: () -> Unit,
    onImportClick: () -> Unit,
    onBookClick: (Book) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = viewModel(key = "library-${user.id}", factory = LibraryViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryScreen(
        state = state,
        user = user,
        onQueryChange = viewModel::onQueryChange,
        onClearQuery = viewModel::clearQuery,
        onSelectCategory = viewModel::selectCategory,
        onRetry = viewModel::refresh,
        onBookClick = onBookClick,
        onDeleteBook = viewModel::requestDelete,
        onEditBookCategories = viewModel::editBookCategories,
        onManageCategories = viewModel::openCategoryManager,
        onImportClick = onImportClick,
        onLogout = onLogout,
        modifier = modifier,
    )

    state.pendingDelete?.let { book ->
        DeleteBookDialog(
            book = book,
            isDeleting = state.isDeleting,
            error = state.deleteError,
            onConfirm = viewModel::confirmDelete,
            onDismiss = viewModel::cancelDelete,
        )
    }

    if (state.isManagingCategories) {
        ManageCategoriesSheet(
            categories = state.categories,
            categoriesError = state.categoriesError,
            onNewCategory = viewModel::openNewCategory,
            onRename = viewModel::openRenameCategory,
            onDelete = viewModel::requestDeleteCategory,
            onDismiss = viewModel::closeCategoryManager,
        )
    }

    state.bookCategories?.let { editing ->
        BookCategoriesSheet(
            state = editing,
            categories = state.categories,
            categoriesError = state.categoriesError,
            onToggle = viewModel::toggleBookCategory,
            onNewCategory = viewModel::openNewCategory,
            onSave = viewModel::saveBookCategories,
            onDismiss = viewModel::closeBookCategories,
        )
    }

    state.categoryNameDialog?.let { dialog ->
        val renaming = state.renamingCategoryId != null
        NewCategoryDialog(
            state = dialog,
            onNameChange = viewModel::onCategoryNameChange,
            onSave = viewModel::saveCategoryName,
            onDismiss = viewModel::closeCategoryNameDialog,
            title = if (renaming) "Ubah nama kategori" else "Kategori baru",
            confirmLabel = if (renaming) "Simpan" else "Buat",
        )
    }

    state.deleteCategory?.let {
        DeleteCategoryDialog(it, onConfirm = viewModel::confirmDeleteCategory, onDismiss = viewModel::cancelDeleteCategory)
    }
}

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    user: User,
    onQueryChange: (String) -> Unit,
    onClearQuery: () -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onRetry: () -> Unit,
    onBookClick: (Book) -> Unit,
    onImportClick: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    onDeleteBook: (Book) -> Unit = {},
    onEditBookCategories: (Book) -> Unit = {},
    onManageCategories: () -> Unit = {},
) {
    val hasBooks = state.books.isNotEmpty()
    val selectedCategory = state.selectedCategory

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            if (hasBooks) {
                ExtendedFloatingActionButton(
                    onClick = onImportClick,
                    icon = { Icon(SabuIcons.Import, contentDescription = null) },
                    text = { Text("Impor buku", fontWeight = FontWeight.SemiBold) },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    shape = RoundedCornerShape(16.dp),
                )
            }
        },
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            UserTopBar(title = "Pustaka", user = user, onLogout = onLogout)

            SearchField(
                query = state.query,
                placeholder = "Cari di ${state.selectedCategory?.name ?: "Pustaka"}",
                onQueryChange = onQueryChange,
                onClear = onClearQuery,
            )

            CategoryChips(
                categories = state.categories,
                selectedId = state.selectedCategoryId,
                onSelect = onSelectCategory,
                onManage = onManageCategories,
            )

            if (hasBooks) {
                Text(
                    text = metaText(state),
                    style = MaterialTheme.typography.bodySmall,
                    letterSpacing = 0.4.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp),
                )
            }

            Box(Modifier.fillMaxWidth().weight(1f)) {
                when {
                    state.isLoading && !hasBooks -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    state.error != null -> MessageState(
                        icon = SabuIcons.Refresh,
                        title = "Pustaka belum bisa dimuat",
                        body = state.error,
                        primaryAction = "Coba lagi" to onRetry,
                    )
                    !hasBooks && state.query.isNotBlank() -> MessageState(
                        icon = SabuIcons.Search,
                        title = "Tidak ada yang cocok dengan “${state.query.trim()}”",
                        body = "Coba kata kunci lain, atau cari di semua kategori.",
                        secondaryAction = "Hapus pencarian" to onClearQuery,
                    )
                    !hasBooks && selectedCategory != null -> {
                        val name = selectedCategory.name
                        MessageState(
                            icon = SabuIcons.LibraryOutline,
                            title = "Belum ada buku di $name",
                            body = "Buka menu ⋮ pada buku lalu pilih Atur kategori, atau impor buku baru ke $name.",
                            primaryAction = "Impor buku" to onImportClick,
                            secondaryAction = "Lihat semua buku" to { onSelectCategory(null) },
                        )
                    }
                    !hasBooks -> MessageState(
                        icon = SabuIcons.LibraryOutline,
                        title = "Pustakamu masih kosong",
                        body = "Impor ebook dari HP-mu atau cari buku di Jelajah.",
                        primaryAction = "Impor buku" to onImportClick,
                    )
                    else -> {
                        BookGrid(
                            books = state.books,
                            newBookIds = state.newBookIds,
                            onBookClick = onBookClick,
                            onDeleteBook = onDeleteBook,
                            onEditCategories = onEditBookCategories,
                        )
                        if (state.isLoading) {
                            LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
                        }
                    }
                }
            }
        }
    }
}

private fun metaText(state: LibraryUiState): String {
    val n = state.books.size
    val category = state.selectedCategory
    return when {
        state.query.isNotBlank() -> "$n hasil untuk “${state.query.trim()}”"
        category != null -> "$n buku di ${category.name}"
        else -> if (BuildConfig.USE_DUMMY_LIBRARY) "$n buku · terakhir dibaca" else "$n buku · terbaru ditambahkan"
    }
}

@Composable
private fun SearchField(query: String, placeholder: String, onQueryChange: (String) -> Unit, onClear: () -> Unit) {
    val focus = LocalFocusManager.current
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .semantics { contentDescription = placeholder },
        decorationBox = { inner ->
            Row(
                modifier = Modifier
                    .height(56.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(SabuIcons.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    inner()
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = onClear) {
                        Icon(SabuIcons.Close, contentDescription = "Hapus pencarian", modifier = Modifier.size(20.dp))
                    }
                } else {
                    Spacer(Modifier.size(12.dp))
                }
            }
        },
    )
}

@Composable
private fun CategoryChips(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long?) -> Unit,
    onManage: () -> Unit,
) {
    val items = listOf<Pair<Long?, String>>(null to "Semua") + categories.map { it.id to it.name }
    LazyRow(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(items, key = { it.first ?: -1L }) { (id, name) ->
            val selected = id == selectedId
            FilterChip(
                selected = selected,
                onClick = { onSelect(id) },
                label = { Text(name, fontWeight = FontWeight.SemiBold) },
                leadingIcon = if (selected) {
                    { Icon(SabuIcons.Check, contentDescription = null, modifier = Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
            )
        }
        item(key = "manage") {
            AssistChip(
                onClick = onManage,
                label = { Text("Kelola kategori", fontWeight = FontWeight.SemiBold) },
                leadingIcon = {
                    Icon(SabuIcons.Folder, contentDescription = null, modifier = Modifier.size(AssistChipDefaults.IconSize))
                },
            )
        }
    }
}

@Composable
private fun BookGrid(
    books: List<Book>,
    newBookIds: Set<Long>,
    onBookClick: (Book) -> Unit,
    onDeleteBook: (Book) -> Unit,
    onEditCategories: (Book) -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(books, key = { it.id }) { book ->
            BookCard(
                book = book,
                onClick = { onBookClick(book) },
                isNew = book.id in newBookIds,
                onDelete = { onDeleteBook(book) },
                onEditCategories = { onEditCategories(book) },
            )
        }
    }
}

private val previewUser = User(1, "Christian", "demo@sabu.id")
private val previewCategories = listOf(
    Category(1, "Novel"), Category(2, "Hikayat"), Category(3, "Surat & Memoar"), Category(4, "Kuliah"), Category(5, "Puisi"),
)
private val previewBooks = listOf(
    Book(1, "Max Havelaar", "Multatuli", BookSource.EXTERNAL, coverColor = "#2F4B3A"),
    Book(2, "Habis Gelap Terbitlah Terang", "R.A. Kartini", BookSource.EXTERNAL, coverColor = "#6B3A0A"),
    Book(3, "Catatan Kuliah", null, BookSource.LOCAL, coverColor = "#47473F"),
    Book(4, "Hikayat Abdullah", "Abdullah Munsyi", BookSource.EXTERNAL, coverColor = "#1E5A6B"),
    Book(5, "Siti Nurbaya", "Marah Rusli", BookSource.EXTERNAL, coverColor = "#8A4B12"),
    Book(6, "Hikayat Hang Tuah", "Anonim", BookSource.EXTERNAL, coverColor = "#5C4300"),
)

@Composable
private fun PreviewLibrary(state: LibraryUiState) = SABUTheme(darkTheme = false) {
    LibraryScreen(state, previewUser, {}, {}, {}, {}, {}, {}, {})
}

@Preview(name = "2A · Semua buku", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LibraryAllPreview() =
    PreviewLibrary(LibraryUiState(categories = previewCategories, books = previewBooks, isLoading = false))

@Preview(name = "2B · Kategori Hikayat", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LibraryCategoryPreview() = PreviewLibrary(
    LibraryUiState(
        categories = previewCategories,
        selectedCategoryId = 2,
        books = previewBooks.filter { it.title.startsWith("Hikayat") },
        isLoading = false,
    )
)

@Preview(name = "2C · Kategori kosong", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LibraryEmptyPreview() =
    PreviewLibrary(LibraryUiState(categories = previewCategories, selectedCategoryId = 5, isLoading = false))
