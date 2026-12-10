package com.example.sabu.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.sabu.SabuApplication
import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.Category
import com.example.sabu.data.model.ExploreSection
import com.example.sabu.data.model.ExternalBook
import com.example.sabu.data.repository.ExploreRepository
import com.example.sabu.data.repository.LibraryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Tampilan yang sedang aktif di tab Jelajah. */
sealed interface ExploreMode {
    /** 3A: rak-rak rekomendasi. */
    data object Home : ExploreMode

    /** 3B/3E/3F/3G: pencarian. */
    data object Search : ExploreMode

    /** "Lihat semua" satu rak. */
    data class Section(val id: String, val title: String) : ExploreMode
}

/** Error daftar: offline (3G) dibedakan dari error lain supaya pesannya tepat. */
sealed interface ListError {
    data object Offline : ListError
    data class Other(val message: String) : ListError
}

/** Sheet "Tambahkan ke kategori" (3C) dan halaman "Kategori baru" di dalamnya (3D). */
data class AddToCategoryState(
    val book: ExternalBook,
    val categories: List<Category> = emptyList(),
    val categoriesLoading: Boolean = true,
    val selectedIds: Set<Long> = book.categoryIds.toSet(),
    val showNewCategory: Boolean = false,
    val newCategoryName: String = "",
    val newCategoryError: String? = null,
    val isSaving: Boolean = false,
    val saveError: String? = null,
)

/** Event satu kali untuk snackbar setelah buku disimpan. */
data class ExploreMessage(val text: String, val book: Book, val isNewInLibrary: Boolean)

data class ExploreUiState(
    val sections: List<ExploreSection> = emptyList(),
    val sectionsLoading: Boolean = true,
    val sectionsError: ListError? = null,

    val mode: ExploreMode = ExploreMode.Home,
    val query: String = "",
    /** Kata kunci yang hasilnya sedang ditampilkan (bisa beda dengan [query] saat user masih mengetik). */
    val searchedQuery: String = "",
    val results: List<ExternalBook> = emptyList(),
    val resultsLoading: Boolean = false,
    val resultsError: ListError? = null,

    val sheet: AddToCategoryState? = null,
    val message: ExploreMessage? = null,
)

class ExploreViewModel(
    private val exploreRepository: ExploreRepository,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private var listJob: Job? = null

    init {
        loadSections()
    }

    // ---------- 3A: beranda ----------

    fun loadSections() {
        viewModelScope.launch {
            _uiState.update { it.copy(sectionsLoading = true, sectionsError = null) }
            when (val result = exploreRepository.getSections()) {
                is ApiResult.Success -> _uiState.update { it.copy(sections = result.data, sectionsLoading = false) }
                is ApiResult.Failure -> _uiState.update { it.copy(sectionsLoading = false, sectionsError = result.toListError()) }
            }
        }
    }

    fun openSection(section: ExploreSection) {
        _uiState.update {
            it.copy(mode = ExploreMode.Section(section.id, section.title), results = emptyList(), resultsError = null)
        }
        runListRequest { exploreRepository.getSectionBooks(section.id) }
    }

    // ---------- 3B: pencarian ----------

    fun openSearch() = _uiState.update { it.copy(mode = ExploreMode.Search) }

    /** Tombol kembali di kotak cari / tombol Back Android: kembali ke beranda Jelajah. */
    fun backToHome() {
        listJob?.cancel()
        _uiState.update {
            it.copy(
                mode = ExploreMode.Home, query = "", searchedQuery = "",
                results = emptyList(), resultsLoading = false, resultsError = null,
            )
        }
    }

    fun onQueryChange(query: String) {
        _uiState.update { it.copy(query = query) }
        if (query.trim().length < MIN_QUERY_LENGTH) {
            listJob?.cancel()
            _uiState.update { it.copy(searchedQuery = "", results = emptyList(), resultsLoading = false, resultsError = null) }
        } else {
            search(debounceMs = SEARCH_DEBOUNCE_MS)
        }
    }

    /** Tombol cari di keyboard: langsung cari tanpa menunggu. */
    fun submitSearch() {
        if (_uiState.value.query.isNotBlank()) search(debounceMs = 0)
    }

    fun clearQuery() = onQueryChange("")

    /** Tombol "Coba lagi" (3G / error lain). */
    fun retry() {
        when (val mode = _uiState.value.mode) {
            ExploreMode.Home -> loadSections()
            ExploreMode.Search -> search(debounceMs = 0)
            is ExploreMode.Section -> runListRequest { exploreRepository.getSectionBooks(mode.id) }
        }
    }

    private fun search(debounceMs: Long) {
        val query = _uiState.value.query.trim()
        if (query.isEmpty()) return
        runListRequest(debounceMs, searchedQuery = query) { exploreRepository.search(query) }
    }

    private fun runListRequest(
        debounceMs: Long = 0,
        searchedQuery: String = "",
        request: suspend () -> ApiResult<List<ExternalBook>>,
    ) {
        listJob?.cancel()
        listJob = viewModelScope.launch {
            if (debounceMs > 0) delay(debounceMs)
            _uiState.update { it.copy(resultsLoading = true, resultsError = null) }
            when (val result = request()) {
                is ApiResult.Success -> _uiState.update {
                    it.copy(results = result.data, searchedQuery = searchedQuery, resultsLoading = false)
                }
                is ApiResult.Failure -> _uiState.update {
                    it.copy(results = emptyList(), searchedQuery = searchedQuery, resultsLoading = false, resultsError = result.toListError())
                }
            }
        }
    }

    // ---------- 3C: tambahkan ke kategori ----------

    fun openAddToCategory(book: ExternalBook) {
        _uiState.update { it.copy(sheet = AddToCategoryState(book)) }
        viewModelScope.launch {
            val result = libraryRepository.getCategories()
            updateSheet {
                when (result) {
                    is ApiResult.Success -> it.copy(categories = result.data, categoriesLoading = false)
                    is ApiResult.Failure -> it.copy(categoriesLoading = false, saveError = result.message)
                }
            }
        }
    }

    fun dismissSheet() {
        if (_uiState.value.sheet?.isSaving == true) return
        _uiState.update { it.copy(sheet = null) }
    }

    fun toggleCategory(id: Long) = updateSheet {
        it.copy(selectedIds = if (id in it.selectedIds) it.selectedIds - id else it.selectedIds + id, saveError = null)
    }

    fun save() {
        val sheet = _uiState.value.sheet ?: return
        if (sheet.isSaving) return
        updateSheet { it.copy(isSaving = true, saveError = null) }
        viewModelScope.launch {
            when (val result = exploreRepository.addToLibrary(sheet.book.id, sheet.selectedIds.toList())) {
                is ApiResult.Success -> onSaved(sheet, result.data)
                is ApiResult.Failure -> updateSheet { it.copy(isSaving = false, saveError = result.message) }
            }
        }
    }

    private fun onSaved(sheet: AddToCategoryState, book: Book) {
        val wasInLibrary = sheet.book.isInLibrary
        val names = sheet.categories.filter { it.id in book.categoryIds }.map { it.name }
        val text = when {
            wasInLibrary -> "Kategori “${book.title}” diperbarui"
            names.isEmpty() -> "Ditambahkan ke Pustaka"
            else -> "Ditambahkan ke ${names.joinToString(", ")}"
        }
        // Perbarui status "sudah di Pustaka" di semua daftar yang sedang tampil.
        val updated: (ExternalBook) -> ExternalBook = {
            if (it.id == sheet.book.id) it.copy(libraryBookId = book.id, categoryIds = book.categoryIds) else it
        }
        _uiState.update { s ->
            s.copy(
                sheet = null,
                results = s.results.map(updated),
                sections = s.sections.map { sec -> sec.copy(books = sec.books.map(updated)) },
                message = ExploreMessage(text, book, isNewInLibrary = !wasInLibrary),
            )
        }
    }

    fun consumeMessage() = _uiState.update { it.copy(message = null) }

    // ---------- 3D: kategori baru ----------

    fun showNewCategory() = updateSheet { it.copy(showNewCategory = true, newCategoryName = "", newCategoryError = null) }

    fun backToCategoryList() = updateSheet { it.copy(showNewCategory = false, newCategoryError = null) }

    fun onNewCategoryNameChange(value: String) =
        updateSheet { it.copy(newCategoryName = value.take(CATEGORY_NAME_MAX), newCategoryError = null) }

    /** "Buat & tambahkan": buat kategori, centang, lalu langsung simpan buku ke dalamnya. */
    fun createCategoryAndAdd() {
        val sheet = _uiState.value.sheet ?: return
        if (sheet.isSaving) return
        val name = sheet.newCategoryName.trim()
        if (name.isEmpty()) {
            updateSheet { it.copy(newCategoryError = "Nama kategori wajib diisi") }
            return
        }
        updateSheet { it.copy(isSaving = true, newCategoryError = null) }
        viewModelScope.launch {
            when (val result = libraryRepository.createCategory(name)) {
                is ApiResult.Success -> {
                    updateSheet {
                        it.copy(
                            categories = it.categories + result.data,
                            selectedIds = it.selectedIds + result.data.id,
                            isSaving = false,
                            showNewCategory = false,
                        )
                    }
                    save()
                }
                is ApiResult.HttpError -> updateSheet {
                    it.copy(isSaving = false, newCategoryError = result.fieldErrors["name"] ?: result.message)
                }
                is ApiResult.NetworkError -> updateSheet { it.copy(isSaving = false, newCategoryError = result.message) }
            }
        }
    }

    private fun updateSheet(transform: (AddToCategoryState) -> AddToCategoryState) =
        _uiState.update { s -> s.sheet?.let { s.copy(sheet = transform(it)) } ?: s }

    private fun ApiResult.Failure.toListError(): ListError = when (this) {
        is ApiResult.NetworkError -> ListError.Offline
        is ApiResult.HttpError -> ListError.Other(message)
    }

    companion object {
        const val MIN_QUERY_LENGTH = 2
        const val SEARCH_DEBOUNCE_MS = 400L
        const val CATEGORY_NAME_MAX = 40

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as SabuApplication).container
                ExploreViewModel(container.exploreRepository, container.libraryRepository)
            }
        }
    }
}
