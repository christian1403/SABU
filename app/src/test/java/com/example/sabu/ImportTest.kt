package com.example.sabu

import com.example.sabu.data.ApiResult
import com.example.sabu.data.model.BookFormat
import com.example.sabu.data.model.ImportRequest
import com.example.sabu.data.model.PickedFile
import com.example.sabu.data.model.formatFileSize
import com.example.sabu.data.model.titleFromFileName
import com.example.sabu.data.repository.FakeImportRepository
import com.example.sabu.data.repository.FakeLibraryRepository
import com.example.sabu.ui.importbook.ImportStatus
import com.example.sabu.ui.importbook.ImportStep
import com.example.sabu.ui.importbook.ImportViewModel
import com.example.sabu.ui.importbook.SampleFiles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ImportTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var library: FakeLibraryRepository
    private lateinit var importer: FakeImportRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        library = FakeLibraryRepository(networkDelayMs = 0)
        importer = FakeImportRepository(library, minDurationMs = 0, msPerMb = 0)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun newViewModel() = ImportViewModel(importer, library)

    private fun TestScope.idle() = advanceUntilIdle()

    // ---------- Helper ----------

    @Test
    fun titleFromFileName_prettifies() {
        assertEquals("Catatan Kuliah", titleFromFileName("catatan-kuliah.epub"))
        assertEquals("Modul Algoritma 2", titleFromFileName("modul_algoritma__2.pdf"))
        assertEquals("Tanpa judul", titleFromFileName(".pdf"))
    }

    @Test
    fun formatDetection_byExtensionThenMime() {
        assertEquals(BookFormat.EPUB, BookFormat.detect("a.EPUB", null))
        assertEquals(BookFormat.PDF, BookFormat.detect("tanpa-ekstensi", "application/pdf"))
        assertNull(BookFormat.detect("catatan.docx", "application/msword"))
    }

    @Test
    fun formatFileSize_indonesianStyle() {
        assertEquals("820 KB", formatFileSize(820 * 1024L))
        assertEquals("2,4 MB", formatFileSize(2_516_582))
        assertNull(formatFileSize(null))
    }

    // ---------- Repository dummy ----------

    @Test
    fun fakeImport_addsBookToLibraryOnTop() = runBlocking {
        val file = PickedFile(null, "sejarah-nusantara.epub", 1_000, "application/epub+zip")
        val progress = mutableListOf<Float>()

        val result = importer.importBook(ImportRequest(file, "Sejarah Nusantara", null, listOf(4))) { progress += it }

        val book = (result as ApiResult.Success).data
        assertEquals(1f, progress.last())
        assertEquals("epub", book.format)
        val books = (library.getBooks() as ApiResult.Success).data
        assertEquals(book.id, books.first().id) // buku baru di paling atas (mockup 4E)
        assertEquals(1, (library.getBooks(categoryId = 4, query = "nusantara") as ApiResult.Success).data.size)
    }

    @Test
    fun fakeImport_fileNamedRusakFails() = runBlocking {
        val file = PickedFile(null, "file-rusak.pdf", 1_000, "application/pdf")
        val result = importer.importBook(ImportRequest(file, "Rusak", null)) {}
        assertTrue(result is ApiResult.HttpError)
    }

    @Test
    fun createCategory_rejectsDuplicateCaseInsensitive() = runBlocking {
        assertTrue(library.createCategory("Sejarah") is ApiResult.Success)
        val dup = library.createCategory("  sejarah ") as ApiResult.HttpError
        assertEquals(422, dup.code)
        assertTrue(dup.fieldErrors.containsKey("name"))
    }

    // ---------- ViewModel alur impor ----------

    @Test
    fun singleFile_goesToReview_thenImports() = runTest(dispatcher) {
        val vm = newViewModel()
        vm.start()
        vm.onFilesPicked(SampleFiles.single)
        idle()

        val review = vm.uiState.value.step as ImportStep.Review
        assertEquals("Catatan Kuliah", review.title)
        assertTrue(vm.uiState.value.categories.isNotEmpty())

        vm.onAuthorChange("Christian")
        vm.toggleCategory(4)
        vm.confirmReview()
        idle()

        val summary = vm.uiState.value.result!!
        assertEquals(ImportStep.Hidden, vm.uiState.value.step)
        assertEquals(1, summary.added.size)
        assertEquals("Christian", summary.added.single().author)
        assertEquals(listOf(4L), summary.added.single().categoryIds)
    }

    @Test
    fun review_blankTitleShowsError() = runTest(dispatcher) {
        val vm = newViewModel()
        vm.onFilesPicked(SampleFiles.single)
        vm.onTitleChange("   ")
        vm.confirmReview()
        assertEquals("Judul wajib diisi", (vm.uiState.value.step as ImportStep.Review).titleError)
    }

    @Test
    fun multipleFiles_withDocx_showsUnsupported_thenSkipsIt() = runTest(dispatcher) {
        val vm = newViewModel()
        vm.onFilesPicked(SampleFiles.multiple)

        val unsupported = vm.uiState.value.step as ImportStep.Unsupported
        assertEquals(listOf("catatan-bab-3.docx"), unsupported.unsupported.map { it.name })
        assertEquals(4, unsupported.supported.size)

        vm.skipUnsupported()
        assertTrue(vm.uiState.value.step is ImportStep.Progress)
        idle()

        val summary = vm.uiState.value.result!!
        assertEquals(4, summary.added.size)
        assertEquals(1, summary.skipped.size) // "4 buku ditambahkan, 1 dilewati" (mockup 4F)
    }

    @Test
    fun cancelRemaining_marksUnfinishedAsCancelled() = runTest(dispatcher) {
        // Impor lambat supaya bisa dibatalkan di tengah jalan.
        val slow = FakeImportRepository(library, minDurationMs = 1_000, msPerMb = 0)
        val vm = ImportViewModel(slow, library)
        val files = SampleFiles.multiple.filter { it.isSupported }
        vm.onFilesPicked(files)

        dispatcher.scheduler.advanceTimeBy(1_500) // file pertama selesai, file kedua sedang disalin
        val progress = vm.uiState.value.step as ImportStep.Progress
        assertEquals(ImportStatus.Done, progress.items[0].status)
        assertEquals(ImportStatus.Copying, progress.items[1].status)

        vm.cancelRemaining()
        idle()

        val summary = vm.uiState.value.result!!
        assertEquals(1, summary.added.size)
        assertEquals(3, summary.cancelled.size)
    }

    @Test
    fun newCategory_isCreatedAndSelected() = runTest(dispatcher) {
        val vm = newViewModel()
        vm.onFilesPicked(SampleFiles.single)
        idle()

        vm.openNewCategory()
        vm.onNewCategoryNameChange("Sejarah")
        vm.saveNewCategory()
        idle()

        val state = vm.uiState.value
        assertNull(state.newCategoryDialog)
        val created = state.categories.first { it.name == "Sejarah" }
        assertTrue(created.id in (state.step as ImportStep.Review).selectedCategoryIds)
    }

    @Test
    fun newCategory_duplicateShowsError() = runTest(dispatcher) {
        val vm = newViewModel()
        vm.onFilesPicked(SampleFiles.single)
        vm.openNewCategory()
        vm.onNewCategoryNameChange("novel")
        vm.saveNewCategory()
        idle()

        assertTrue(vm.uiState.value.newCategoryDialog!!.error!!.contains("sudah ada"))
    }
}
