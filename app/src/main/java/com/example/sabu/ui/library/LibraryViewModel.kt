package com.example.sabu.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.sabu.SabuApplication
import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.Category
import com.example.sabu.data.repository.LibraryRepository
import com.example.sabu.ui.importbook.NewCategoryDialogState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BookCategoriesState(
    val book: Book,
    val selectedIds: Set<Long>,
    val isSaving: Boolean = false,
    val error: String? = null,
)

data class DeleteCategoryState(
    val category: Category,
    val isDeleting: Boolean = false,
    val error: String? = null,
)

data class LibraryUiState(
    val categories: List<Category> = emptyList(),
    val categoriesError: String? = null,
    val isManagingCategories: Boolean = false,
    val bookCategories: BookCategoriesState? = null,
    val categoryNameDialog: NewCategoryDialogState? = null,
    val renamingCategoryId: Long? = null,
    val deleteCategory: DeleteCategoryState? = null,
    val selectedCategoryId: Long? = null,
    val query: String = "",
    val books: List<Book> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val newBookIds: Set<Long> = emptySet(),
    val pendingDelete: Book? = null,
    val isDeleting: Boolean = false,
    val deleteError: String? = null,
    val message: String? = null,
) {
    val selectedCategory: Category? get() = categories.firstOrNull { it.id == selectedCategoryId }
}

class LibraryViewModel(private val repository: LibraryRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(LibraryUiState())
    val uiState: StateFlow<LibraryUiState> = _uiState.asStateFlow()

    private var booksJob: Job? = null

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            when (val result = repository.getCategories()) {
                is ApiResult.Success -> {
                    val selected = _uiState.value.selectedCategoryId
                    val selectionGone = selected != null && result.data.none { it.id == selected }
                    _uiState.update {
                        it.copy(
                            categories = result.data,
                            categoriesError = null,
                            selectedCategoryId = if (selectionGone) null else it.selectedCategoryId,
                        )
                    }
                    if (selectionGone) loadBooks()
                }
                is ApiResult.Failure -> _uiState.update { it.copy(categoriesError = result.message) }
            }
        }
        loadBooks()
    }

    fun openCategoryManager() = _uiState.update { it.copy(isManagingCategories = true) }

    fun closeCategoryManager() = _uiState.update { it.copy(isManagingCategories = false) }

    fun editBookCategories(book: Book) =
        _uiState.update { it.copy(bookCategories = BookCategoriesState(book, book.categoryIds.toSet())) }

    fun closeBookCategories() =
        _uiState.update { if (it.bookCategories?.isSaving == true) it else it.copy(bookCategories = null) }

    fun toggleBookCategory(categoryId: Long) = _uiState.update { s ->
        val editing = s.bookCategories?.takeIf { !it.isSaving } ?: return@update s
        val ids = editing.selectedIds
        s.copy(
            bookCategories = editing.copy(
                selectedIds = if (categoryId in ids) ids - categoryId else ids + categoryId,
                error = null,
            )
        )
    }

    fun saveBookCategories() {
        val state = _uiState.value
        val editing = state.bookCategories ?: return
        if (editing.isSaving) return
        _uiState.update { it.copy(bookCategories = editing.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            when (val result = repository.setBookCategories(editing.book.id, editing.selectedIds.toList())) {
                is ApiResult.Success -> {
                    _uiState.update {
                        it.copy(bookCategories = null, message = "Kategori “${editing.book.title}” diperbarui.")
                    }
                    refresh()
                }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(bookCategories = editing.copy(isSaving = false, error = result.message))
                }
            }
        }
    }

    fun openNewCategory() =
        _uiState.update { it.copy(categoryNameDialog = NewCategoryDialogState(), renamingCategoryId = null) }

    fun openRenameCategory(category: Category) = _uiState.update {
        it.copy(categoryNameDialog = NewCategoryDialogState(name = category.name), renamingCategoryId = category.id)
    }

    fun closeCategoryNameDialog() = _uiState.update {
        if (it.categoryNameDialog?.isSaving == true) it else it.copy(categoryNameDialog = null, renamingCategoryId = null)
    }

    fun onCategoryNameChange(name: String) =
        _uiState.update { it.copy(categoryNameDialog = it.categoryNameDialog?.copy(name = name, error = null)) }

    fun saveCategoryName() {
        val state = _uiState.value
        val dialog = state.categoryNameDialog ?: return
        if (dialog.isSaving) return
        val renamingId = state.renamingCategoryId
        _uiState.update { it.copy(categoryNameDialog = dialog.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            val result = if (renamingId != null) {
                repository.renameCategory(renamingId, dialog.name)
            } else {
                repository.createCategory(dialog.name)
            }
            when (result) {
                is ApiResult.Success -> {
                    val saved = result.data
                    _uiState.update { s ->
                        s.copy(
                            categories = if (renamingId != null) {
                                s.categories.map { if (it.id == renamingId) it.copy(name = saved.name) else it }
                            } else {
                                s.categories + saved
                            },
                            // A category created while editing a book is meant for that book.
                            bookCategories = if (renamingId != null) s.bookCategories else {
                                s.bookCategories?.let { it.copy(selectedIds = it.selectedIds + saved.id) }
                            },
                            categoryNameDialog = null,
                            renamingCategoryId = null,
                        )
                    }
                }
                is ApiResult.Failure -> {
                    val error = (result as? ApiResult.HttpError)?.fieldErrors?.get("name") ?: result.message
                    _uiState.update { it.copy(categoryNameDialog = dialog.copy(isSaving = false, error = error)) }
                }
            }
        }
    }

    fun requestDeleteCategory(category: Category) =
        _uiState.update { it.copy(deleteCategory = DeleteCategoryState(category)) }

    fun cancelDeleteCategory() =
        _uiState.update { if (it.deleteCategory?.isDeleting == true) it else it.copy(deleteCategory = null) }

    fun confirmDeleteCategory() {
        val pending = _uiState.value.deleteCategory ?: return
        if (pending.isDeleting) return
        _uiState.update { it.copy(deleteCategory = pending.copy(isDeleting = true, error = null)) }
        viewModelScope.launch {
            val id = pending.category.id
            when (val result = repository.deleteCategory(id)) {
                is ApiResult.Success -> {
                    _uiState.update { s ->
                        s.copy(
                            categories = s.categories.filterNot { it.id == id },
                            selectedCategoryId = s.selectedCategoryId.takeIf { it != id },
                            deleteCategory = null,
                        )
                    }
                    refresh()
                }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(deleteCategory = pending.copy(isDeleting = false, error = result.message))
                }
            }
        }
    }

    fun selectCategory(categoryId: Long?) {
        if (categoryId == _uiState.value.selectedCategoryId) return
        _uiState.update { it.copy(selectedCategoryId = categoryId, newBookIds = emptySet()) }
        loadBooks()
    }

    fun onBooksImported(bookIds: Set<Long>) {
        _uiState.update { it.copy(newBookIds = bookIds) }
        refresh()
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query, newBookIds = emptySet()) }
        loadBooks(debounceMs = SEARCH_DEBOUNCE_MS)
    }

    fun clearQuery() {
        _uiState.update { it.copy(query = "") }
        loadBooks()
    }

    fun requestDelete(book: Book) =
        _uiState.update { it.copy(pendingDelete = book, isDeleting = false, deleteError = null) }

    fun cancelDelete() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(pendingDelete = null, deleteError = null) }
    }

    fun confirmDelete() {
        val state = _uiState.value
        val book = state.pendingDelete ?: return
        if (state.isDeleting) return
        _uiState.update { it.copy(isDeleting = true, deleteError = null) }
        viewModelScope.launch {
            when (val result = repository.deleteBook(book.id)) {
                is ApiResult.Success -> {
                    _uiState.update { s ->
                        s.copy(
                            books = s.books.filterNot { it.id == book.id },
                            newBookIds = s.newBookIds - book.id,
                            pendingDelete = null,
                            isDeleting = false,
                            message = "“${book.title}” dihapus dari Pustaka.",
                        )
                    }
                    refresh()
                }
                is ApiResult.Failure -> _uiState.update { it.copy(isDeleting = false, deleteError = result.message) }
            }
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    private fun loadBooks(debounceMs: Long = 0) {
        booksJob?.cancel()
        booksJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            _uiState.update { it.copy(isLoading = true, error = null) }
            val s = _uiState.value
            when (val result = repository.getBooks(s.selectedCategoryId, s.query.trim().ifEmpty { null })) {
                is ApiResult.Success -> _uiState.update { it.copy(books = result.data, isLoading = false) }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(books = emptyList(), isLoading = false, error = result.message)
                }
            }
        }
    }

    companion object {
        const val SEARCH_DEBOUNCE_MS = 350L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as SabuApplication
                LibraryViewModel(app.container.libraryRepository)
            }
        }
    }
}
