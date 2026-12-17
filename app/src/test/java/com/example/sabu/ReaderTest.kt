package com.example.sabu

import android.graphics.Bitmap
import com.example.sabu.data.ApiResult
import com.example.sabu.data.local.InMemoryKeyValueStore
import com.example.sabu.data.local.ReaderPrefs
import com.example.sabu.data.local.ReadingMode
import com.example.sabu.data.model.Book
import com.example.sabu.data.repository.BookFileRepository
import com.example.sabu.data.repository.startsWithPdfMagic
import com.example.sabu.ui.reader.BookDocument
import com.example.sabu.ui.reader.ReaderContent
import com.example.sabu.ui.reader.ReaderController
import com.example.sabu.ui.reader.parsePageInput
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ReaderTest {

    private val pdfBook = Book(7, "Modul Mobile", "Kelompok CPZ", format = "pdf")
    private val prefs = ReaderPrefs(InMemoryKeyValueStore(), userId = { 1L })

    private class FakeDocument(override val pageCount: Int) : BookDocument {
        var closed = false
        override fun pageAspect(index: Int) = 0.7f
        override suspend fun render(index: Int, widthPx: Int): Bitmap? = null
        override fun close() {
            closed = true
        }
    }

    private class FakeFiles(private val result: ApiResult<File>) : BookFileRepository {
        var calls = 0
        override suspend fun pdfFile(book: Book, onProgress: (Float?) -> Unit): ApiResult<File> {
            calls++
            onProgress(0.5f)
            return result
        }
    }

    private fun TestScope.controller(
        files: BookFileRepository,
        document: BookDocument = FakeDocument(10),
        book: Book = pdfBook,
    ) = ReaderController(book, this, files, prefs, openDocument = { document }, ioDispatcher = StandardTestDispatcher(testScheduler))

    @Test
    fun opensPdf_andRestoresLastPage() = runTest {
        prefs.saveLastPage(pdfBook.id, 4)
        val reader = controller(FakeFiles(ApiResult.Success(File("buku.pdf"))))
        advanceUntilIdle()

        val state = reader.state.value
        assertTrue(state.content is ReaderContent.Ready)
        assertEquals(10, state.pageCount)
        assertEquals(4, state.currentPage)
        reader.close()
    }

    @Test
    fun pageChanges_areClampedAndRemembered() = runTest {
        val reader = controller(FakeFiles(ApiResult.Success(File("buku.pdf"))))
        advanceUntilIdle()

        reader.onPageChanged(3)
        assertEquals(3, prefs.lastPage(pdfBook.id))
        reader.onPageChanged(99)
        assertEquals(9, reader.state.value.currentPage)
        assertEquals(9, prefs.lastPage(pdfBook.id))
        reader.close()
    }

    @Test
    fun downloadFailure_canBeRetried() = runTest {
        val files = FakeFiles(ApiResult.NetworkError("Buku gagal diunduh."))
        val reader = controller(files)
        advanceUntilIdle()

        val failed = reader.state.value.content as ReaderContent.Failed
        assertEquals("Buku gagal diunduh.", failed.message)
        assertTrue(failed.canRetry)

        reader.retry()
        advanceUntilIdle()
        assertEquals(2, files.calls)
    }

    @Test
    fun epub_isNotDownloaded() = runTest {
        val files = FakeFiles(ApiResult.Success(File("x")))
        val reader = controller(files, book = pdfBook.copy(format = "epub"))
        advanceUntilIdle()

        val failed = reader.state.value.content as ReaderContent.Failed
        assertFalse(failed.canRetry)
        assertEquals(0, files.calls)
    }

    @Test
    fun emptyDocument_isReportedAsBroken() = runTest {
        val empty = FakeDocument(0)
        val reader = controller(FakeFiles(ApiResult.Success(File("kosong.pdf"))), document = empty)
        advanceUntilIdle()

        assertTrue(reader.state.value.content is ReaderContent.Failed)
        assertTrue(empty.closed)
    }

    @Test
    fun close_releasesDocument() = runTest {
        val document = FakeDocument(3)
        val reader = controller(FakeFiles(ApiResult.Success(File("buku.pdf"))), document = document)
        advanceUntilIdle()

        reader.close()
        assertTrue(document.closed)
    }

    @Test
    fun readingMode_isPersisted() = runTest {
        val reader = controller(FakeFiles(ApiResult.Success(File("buku.pdf"))))
        assertEquals(ReadingMode.Horizontal, reader.state.value.mode)

        reader.setMode(ReadingMode.Vertical)
        assertEquals(ReadingMode.Vertical, prefs.mode)
        reader.close()
    }

    @Test
    fun pdfMagic_detectsPdfHeader() {
        val pdf = "%PDF-1.7\n".toByteArray()
        assertTrue(pdf.startsWithPdfMagic(pdf.size))
        val bom = byteArrayOf(0x0A, 0x0D) + pdf
        assertTrue(bom.startsWithPdfMagic(bom.size))
        val json = "{\"message\":\"Unauthenticated.\"}".toByteArray()
        assertFalse(json.startsWithPdfMagic(json.size))
    }

    @Test
    fun pageInput_acceptsOnlyPagesInRange() {
        assertEquals(0, parsePageInput("1", 6))
        assertEquals(5, parsePageInput(" 6 ", 6))
        assertEquals(null, parsePageInput("0", 6))
        assertEquals(null, parsePageInput("7", 6))
        assertEquals(null, parsePageInput("", 6))
        assertEquals(null, parsePageInput("abc", 6))
    }
}
