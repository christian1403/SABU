package com.example.sabu

import com.example.sabu.data.ApiResult
import com.example.sabu.data.repository.ImportRepository
import com.example.sabu.data.model.Book
import com.example.sabu.data.local.CoverImageEncoder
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

    @Test
    fun fakeImport_addsBookToLibraryOnTop() = runBlocking {
        val file = PickedFile(null, "sejarah-nusantara.epub", 1_000, "application/epub+zip")
        val progress = mutableListOf<Float>()

        val result = importer.importBook(ImportRequest(file, "Sejarah Nusantara", null, listOf(4))) { progress += it }

        val book = (result as ApiResult.Success).data
        assertEquals(1f, progress.last())
        assertEquals("epub", book.format)
        val books = (library.getBooks() as ApiResult.Success).data
        assertEquals(book.id, books.first().id)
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
    fun review_coverIsSentWithImport() = runTest(dispatcher) {
        val vm = newViewModel()
        vm.onFilesPicked(SampleFiles.single)
        idle()

        vm.onCoverPicked("content://media/picker/0/cover.jpg")
        assertEquals("content://media/picker/0/cover.jpg", (vm.uiState.value.step as ImportStep.Review).coverUri)

        vm.confirmReview()
        idle()

        assertEquals("content://media/picker/0/cover.jpg", vm.uiState.value.result!!.added.single().coverUrl)
    }

    @Test
    fun review_coverCanBeRemovedAndCancelledPickKeepsIt() = runTest(dispatcher) {
        val vm = newViewModel()
        vm.onFilesPicked(SampleFiles.single)

        vm.onCoverPicked("content://a")
        vm.onCoverPicked(null)
        assertEquals("content://a", (vm.uiState.value.step as ImportStep.Review).coverUri)

        vm.onCoverUnavailable("Aplikasi kamera tidak ditemukan.")
        assertEquals("Aplikasi kamera tidak ditemukan.", (vm.uiState.value.step as ImportStep.Review).coverError)

        vm.removeCover()
        val review = vm.uiState.value.step as ImportStep.Review
        assertNull(review.coverUri)
        assertNull(review.coverError)

        vm.confirmReview()
        idle()
        assertNull(vm.uiState.value.result!!.added.single().coverUrl)
    }

    @Test
    fun coverSampleSize_keepsLongestSideAtLeastTarget() {
        assertEquals(1, CoverImageEncoder.sampleSize(1000, 800, 1200))
        assertEquals(2, CoverImageEncoder.sampleSize(3000, 4000, 1200))
        assertEquals(4, CoverImageEncoder.sampleSize(6000, 8000, 1200))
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
        assertEquals(1, summary.skipped.size)
    }

    @Test
    fun cancelRemaining_marksUnfinishedAsCancelled() = runTest(dispatcher) {
        val slow = FakeImportRepository(library, minDurationMs = 1_000, msPerMb = 0)
        val vm = ImportViewModel(slow, library)
        val files = SampleFiles.multiple.filter { it.isSupported }
        vm.onFilesPicked(files)

        dispatcher.scheduler.advanceTimeBy(1_500)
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
    fun categorySaveFailure_keepsBookAddedAndIsReported() = runTest(dispatcher) {
        val withoutCategories = object : ImportRepository {
            override suspend fun importBook(request: ImportRequest, onProgress: (Float) -> Unit): ApiResult<Book> =
                ApiResult.Success(Book(id = 99, title = request.title))
        }
        val vm = ImportViewModel(withoutCategories, library)
        vm.onFilesPicked(SampleFiles.single)
        idle()
        vm.openNewCategory()
        vm.onNewCategoryNameChange("Sejarah")
        vm.saveNewCategory()
        idle()
        vm.confirmReview()
        idle()

        val summary = vm.uiState.value.result!!
        assertEquals(listOf(99L), summary.added.map { it.id })
        assertEquals(listOf(99L), summary.categoryNotSaved.map { it.id })
        assertTrue(summary.failed.isEmpty())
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
