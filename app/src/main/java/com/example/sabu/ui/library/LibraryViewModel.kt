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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryUiState(
    val categories: List<Category> = emptyList(),
    val selectedCategoryId: Long? = null,
    val query: String = "",
    val books: List<Book> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val newBookIds: Set<Long> = emptySet(),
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
                is ApiResult.Success -> _uiState.update { s ->
                    val stillExists = result.data.any { it.id == s.selectedCategoryId }
                    s.copy(categories = result.data, selectedCategoryId = s.selectedCategoryId.takeIf { stillExists })
                }
                is ApiResult.Failure -> Unit
            }
        }
        loadBooks()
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
