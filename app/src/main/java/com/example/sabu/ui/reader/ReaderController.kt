package com.example.sabu.ui.reader

import com.example.sabu.data.ApiResult
import com.example.sabu.data.local.ReaderPrefs
import com.example.sabu.data.local.ReadingMode
import com.example.sabu.data.model.Book
import com.example.sabu.data.repository.BookFileRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface ReaderContent {
    data class Loading(val progress: Float?) : ReaderContent
    data class Ready(val document: BookDocument) : ReaderContent
    data class Failed(val message: String, val canRetry: Boolean = true) : ReaderContent
}

data class ReaderUiState(
    val book: Book,
    val mode: ReadingMode,
    val content: ReaderContent = ReaderContent.Loading(null),
    val currentPage: Int = 0,
    val chromeVisible: Boolean = true,
    val settingsOpen: Boolean = false,
) {
    val pageCount: Int get() = (content as? ReaderContent.Ready)?.document?.pageCount ?: 0
}

class ReaderController(
    book: Book,
    private val scope: CoroutineScope,
    private val files: BookFileRepository,
    private val prefs: ReaderPrefs,
    private val openDocument: (File) -> BookDocument = PdfBookDocument::open,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    private val _state = MutableStateFlow(ReaderUiState(book = book, mode = prefs.mode))
    val state: StateFlow<ReaderUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var document: BookDocument? = null

    init {
        load()
    }

    fun retry() {
        if (_state.value.content is ReaderContent.Failed) load()
    }

    private fun load() {
        val book = _state.value.book
        if (book.format.equals("epub", ignoreCase = true)) {
            _state.update {
                it.copy(content = ReaderContent.Failed(
                    "Buku EPUB belum bisa dibaca. Saat ini SABU baru bisa membuka PDF.",
                    canRetry = false,
                ))
            }
            return
        }
        loadJob?.cancel()
        _state.update { it.copy(content = ReaderContent.Loading(null)) }
        loadJob = scope.launch {
            val file = when (val result = files.pdfFile(book) { p -> _state.update { it.copy(content = ReaderContent.Loading(p)) } }) {
                is ApiResult.Success -> result.data
                is ApiResult.Failure -> {
                    _state.update { it.copy(content = ReaderContent.Failed(result.message)) }
                    return@launch
                }
            }
            val opened = withContext(ioDispatcher) { runCatching { openDocument(file) } }.getOrNull()
            if (opened == null || opened.pageCount == 0) {
                opened?.close()
                withContext(ioDispatcher) { file.delete() }
                _state.update {
                    it.copy(content = ReaderContent.Failed("File PDF ini rusak atau dikunci kata sandi, jadi tidak bisa dibuka."))
                }
                return@launch
            }
            document = opened
            val lastPage = prefs.lastPage(book.id).coerceIn(0, opened.pageCount - 1)
            _state.update { it.copy(content = ReaderContent.Ready(opened), currentPage = lastPage) }
        }
    }

    fun onPageChanged(page: Int) {
        val s = _state.value
        if (s.pageCount == 0) return
        val clamped = page.coerceIn(0, s.pageCount - 1)
        if (clamped == s.currentPage) return
        _state.update { it.copy(currentPage = clamped) }
        prefs.saveLastPage(s.book.id, clamped)
    }

    fun setMode(mode: ReadingMode) {
        prefs.mode = mode
        _state.update { it.copy(mode = mode) }
    }

    fun toggleChrome() = _state.update { it.copy(chromeVisible = !it.chromeVisible) }

    fun openSettings() = _state.update { it.copy(settingsOpen = true, chromeVisible = true) }

    fun closeSettings() = _state.update { it.copy(settingsOpen = false) }

    fun close() {
        loadJob?.cancel()
        document?.close()
        document = null
    }
}
