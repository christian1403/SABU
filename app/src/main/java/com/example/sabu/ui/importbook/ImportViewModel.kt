package com.example.sabu.ui.importbook

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.sabu.SabuApplication
import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.Book
import com.example.sabu.data.model.Category
import com.example.sabu.data.model.ImportRequest
import com.example.sabu.data.model.PickedFile
import com.example.sabu.data.model.titleFromFileName
import com.example.sabu.data.repository.ImportRepository
import com.example.sabu.data.repository.LibraryRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Langkah alur impor, sesuai mockup baris 4. */
sealed interface ImportStep {
    data object Hidden : ImportStep

    /** 4A: penjelasan format + tombol "Pilih file". */
    data object Intro : ImportStep

    /** 4F: ada file yang formatnya tidak didukung. */
    data class Unsupported(val unsupported: List<PickedFile>, val supported: List<PickedFile>) : ImportStep

    /** 4C: periksa & edit detail (hanya bila satu file). */
    data class Review(
        val file: PickedFile,
        val title: String,
        val author: String = "",
        val selectedCategoryIds: Set<Long> = emptySet(),
        val titleError: String? = null,
    ) : ImportStep

    /** 4D: progres impor satu/beberapa file. */
    data class Progress(val items: List<ImportItem>) : ImportStep {
        val total: Int get() = items.size
        val finishedCount: Int get() = items.count { it.status.isFinal }
        val overallProgress: Float
            get() = if (items.isEmpty()) 0f else
                items.sumOf { (if (it.status.isFinal) 1f else it.progress).toDouble() }.toFloat() / items.size

        /** Nomor file yang sedang diproses (1-based), untuk judul "Mengimpor 2 dari 5". */
        val currentNumber: Int get() = (items.indexOfFirst { !it.status.isFinal }.takeIf { it >= 0 } ?: (items.size - 1)) + 1
    }
}

enum class ImportStatus(val isFinal: Boolean) {
    Waiting(false), Copying(false), Done(true), Failed(true), Cancelled(true)
}

data class ImportItem(
    val file: PickedFile,
    val status: ImportStatus = ImportStatus.Waiting,
    val progress: Float = 0f,
    val error: String? = null,
)

/** Ringkasan setelah impor selesai (dipakai snackbar 4E/4F dan dialog "Lihat detail"). */
data class ImportSummary(
    val added: List<Book>,
    val skipped: List<PickedFile>,
    val failed: List<Pair<PickedFile, String>>,
    val cancelled: List<PickedFile>,
) {
    val notAddedCount: Int get() = skipped.size + failed.size + cancelled.size
}

data class NewCategoryDialogState(
    val name: String = "",
    val error: String? = null,
    val isSaving: Boolean = false,
)

data class ImportUiState(
    val step: ImportStep = ImportStep.Hidden,
    val categories: List<Category> = emptyList(),
    val newCategoryDialog: NewCategoryDialogState? = null,
    /** Event satu kali: ringkasan baru, ditampilkan sebagai snackbar lalu di-[ImportViewModel.consumeResult]. */
    val result: ImportSummary? = null,
    /** Ringkasan terakhir yang sedang dibuka di dialog "Lihat detail". */
    val detailSummary: ImportSummary? = null,
)

class ImportViewModel(
    private val importRepository: ImportRepository,
    private val libraryRepository: LibraryRepository,
    private val notifier: ImportNotifier = ImportNotifier.None,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportUiState())
    val uiState: StateFlow<ImportUiState> = _uiState.asStateFlow()

    private var importJob: Job? = null
    private var skippedFiles: List<PickedFile> = emptyList()
    private val added = mutableListOf<Book>()
    private val failed = mutableListOf<Pair<PickedFile, String>>()
    private var lastSummary: ImportSummary? = null

    // ---------- 4A ----------

    fun start() {
        if (_uiState.value.step is ImportStep.Progress) return
        skippedFiles = emptyList()
        _uiState.update { it.copy(step = ImportStep.Intro) }
    }

    /** Tutup sheet/dialog. Diabaikan saat impor sedang berjalan (pakai "Batalkan sisanya"). */
    fun dismiss() {
        if (_uiState.value.step is ImportStep.Progress) return
        _uiState.update { it.copy(step = ImportStep.Hidden, newCategoryDialog = null) }
    }

    // ---------- 4B: hasil pemilih file ----------

    fun onFilesPicked(files: List<PickedFile>) {
        if (files.isEmpty()) return // user menutup pemilih file tanpa memilih → tetap di langkah sekarang
        val (supported, unsupported) = files.partition { it.isSupported }
        if (unsupported.isNotEmpty()) {
            _uiState.update { it.copy(step = ImportStep.Unsupported(unsupported, supported)) }
        } else {
            skippedFiles = emptyList()
            continueWith(supported)
        }
    }

    /** 4F: lanjutkan dengan file yang didukung saja, sisanya dilewati. */
    fun skipUnsupported() {
        val step = _uiState.value.step as? ImportStep.Unsupported ?: return
        skippedFiles = step.unsupported
        if (step.supported.isEmpty()) {
            _uiState.update { it.copy(step = ImportStep.Hidden) }
        } else {
            continueWith(step.supported)
        }
    }

    private fun continueWith(files: List<PickedFile>) {
        if (files.size == 1) {
            val file = files.single()
            _uiState.update { it.copy(step = ImportStep.Review(file = file, title = titleFromFileName(file.name))) }
            loadCategories()
        } else {
            // Beberapa file sekaligus: langsung impor, judul diambil dari nama file (mockup 4D).
            startImport(files.map { ImportRequest(it, titleFromFileName(it.name), author = null) })
        }
    }

    // ---------- 4C ----------

    private fun loadCategories() {
        viewModelScope.launch {
            val result = libraryRepository.getCategories()
            if (result is ApiResult.Success) _uiState.update { it.copy(categories = result.data) }
        }
    }

    fun onTitleChange(value: String) = updateReview { it.copy(title = value, titleError = null) }

    fun onAuthorChange(value: String) = updateReview { it.copy(author = value) }

    fun toggleCategory(id: Long) = updateReview {
        it.copy(selectedCategoryIds = if (id in it.selectedCategoryIds) it.selectedCategoryIds - id else it.selectedCategoryIds + id)
    }

    fun confirmReview() {
        val review = _uiState.value.step as? ImportStep.Review ?: return
        if (review.title.isBlank()) {
            updateReview { it.copy(titleError = "Judul wajib diisi") }
            return
        }
        startImport(
            listOf(
                ImportRequest(
                    file = review.file,
                    title = review.title.trim(),
                    author = review.author.trim().ifEmpty { null },
                    categoryIds = review.selectedCategoryIds.toList(),
                )
            )
        )
    }

    private fun updateReview(transform: (ImportStep.Review) -> ImportStep.Review) =
        _uiState.update { s -> (s.step as? ImportStep.Review)?.let { s.copy(step = transform(it)) } ?: s }

    // ---------- Kategori baru (dari 4C) ----------

    fun openNewCategory() = _uiState.update { it.copy(newCategoryDialog = NewCategoryDialogState()) }

    fun closeNewCategory() = _uiState.update { it.copy(newCategoryDialog = null) }

    fun onNewCategoryNameChange(value: String) =
        _uiState.update { s -> s.copy(newCategoryDialog = s.newCategoryDialog?.copy(name = value, error = null)) }

    fun saveNewCategory() {
        val dialog = _uiState.value.newCategoryDialog ?: return
        if (dialog.isSaving) return
        val name = dialog.name.trim()
        if (name.isEmpty()) {
            _uiState.update { it.copy(newCategoryDialog = dialog.copy(error = "Nama kategori wajib diisi")) }
            return
        }
        _uiState.update { it.copy(newCategoryDialog = dialog.copy(isSaving = true, error = null)) }
        viewModelScope.launch {
            when (val result = libraryRepository.createCategory(name)) {
                is ApiResult.Success -> {
                    _uiState.update { it.copy(categories = it.categories + result.data, newCategoryDialog = null) }
                    updateReview { it.copy(selectedCategoryIds = it.selectedCategoryIds + result.data.id) }
                }
                is ApiResult.HttpError -> _uiState.update { s ->
                    s.copy(newCategoryDialog = s.newCategoryDialog?.copy(isSaving = false, error = result.fieldErrors["name"] ?: result.message))
                }
                is ApiResult.NetworkError -> _uiState.update { s ->
                    s.copy(newCategoryDialog = s.newCategoryDialog?.copy(isSaving = false, error = result.message))
                }
            }
        }
    }

    // ---------- 4D ----------

    private fun startImport(requests: List<ImportRequest>) {
        added.clear()
        failed.clear()
        _uiState.update { it.copy(step = ImportStep.Progress(requests.map { r -> ImportItem(r.file) })) }

        importJob = viewModelScope.launch {
            requests.forEachIndexed { index, request ->
                updateItem(index) { it.copy(status = ImportStatus.Copying, progress = 0f) }
                val result = importRepository.importBook(request) { p ->
                    updateItem(index) { it.copy(progress = p) }
                }
                when (result) {
                    is ApiResult.Success -> {
                        added += result.data
                        updateItem(index) { it.copy(status = ImportStatus.Done, progress = 1f) }
                    }
                    is ApiResult.Failure -> {
                        failed += request.file to result.message
                        updateItem(index) { it.copy(status = ImportStatus.Failed, error = result.message) }
                    }
                }
            }
            delay(FINISHED_PAUSE_MS) // biarkan user melihat semua "Selesai" sebentar
            finish()
        }
    }

    /** Tombol "Batalkan sisanya": hentikan file yang sedang diproses dan yang masih menunggu. */
    fun cancelRemaining() {
        if (_uiState.value.step !is ImportStep.Progress) return
        importJob?.cancel()
        _uiState.update { s ->
            val step = s.step as ImportStep.Progress
            s.copy(step = step.copy(items = step.items.map { if (it.status.isFinal) it else it.copy(status = ImportStatus.Cancelled) }))
        }
        finish()
    }

    private fun updateItem(index: Int, transform: (ImportItem) -> ImportItem) = _uiState.update { s ->
        val step = s.step as? ImportStep.Progress ?: return@update s
        s.copy(step = step.copy(items = step.items.mapIndexed { i, item -> if (i == index) transform(item) else item }))
    }

    private fun finish() {
        val step = _uiState.value.step as? ImportStep.Progress
        val summary = ImportSummary(
            added = added.toList(),
            skipped = skippedFiles,
            failed = failed.toList(),
            cancelled = step?.items.orEmpty().filter { it.status == ImportStatus.Cancelled }.map { it.file },
        )
        lastSummary = summary
        skippedFiles = emptyList()
        _uiState.update { it.copy(step = ImportStep.Hidden, result = summary) }
        notifier.onImportFinished(summary)
    }

    // ---------- 4E / 4F: hasil ----------

    fun consumeResult() = _uiState.update { it.copy(result = null) }

    fun showDetails() = _uiState.update { it.copy(detailSummary = lastSummary) }

    fun hideDetails() = _uiState.update { it.copy(detailSummary = null) }

    companion object {
        private const val FINISHED_PAUSE_MS = 500L

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as SabuApplication).container
                ImportViewModel(container.importRepository, container.libraryRepository, container.importNotifier)
            }
        }
    }
}
