package com.example.sabu

import com.example.sabu.data.model.Book
import com.example.sabu.data.model.PickedFile
import com.example.sabu.data.repository.FakeImportRepository
import com.example.sabu.data.repository.FakeLibraryRepository
import com.example.sabu.ui.importbook.ImportNotificationText
import com.example.sabu.ui.importbook.ImportNotifier
import com.example.sabu.ui.importbook.ImportSummary
import com.example.sabu.ui.importbook.ImportViewModel
import com.example.sabu.ui.importbook.SampleFiles
import com.example.sabu.ui.importbook.importNotificationText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** Notifikasi "impor selesai": isi teks + kapan ViewModel memanggil notifier. */
@OptIn(ExperimentalCoroutinesApi::class)
class ImportNotificationTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val pdf = PickedFile(null, "modul.pdf", 1_000, "application/pdf")
    private fun book(title: String) = Book(id = title.hashCode().toLong(), title = title)
    private fun summary(
        added: List<Book> = emptyList(),
        skipped: List<PickedFile> = emptyList(),
        failed: List<Pair<PickedFile, String>> = emptyList(),
        cancelled: List<PickedFile> = emptyList(),
    ) = ImportSummary(added, skipped, failed, cancelled)

    @Test
    fun text_singleBook() {
        assertEquals(
            ImportNotificationText("Buku masuk ke Pustaka", "“Siti Nurbaya” siap dibaca."),
            importNotificationText(summary(added = listOf(book("Siti Nurbaya")))),
        )
    }

    @Test
    fun text_manyBooks_withSkipped() {
        val text = importNotificationText(summary(added = List(4) { book("B$it") }, skipped = listOf(pdf)))
        assertEquals("Impor selesai", text?.title)
        assertEquals("4 buku ditambahkan, 1 dilewati.", text?.body)
    }

    @Test
    fun text_singleFailure_showsServerMessage() {
        val text = importNotificationText(summary(failed = listOf(pdf to "File terlalu besar untuk diterima server.")))
        assertEquals("Impor gagal", text?.title)
        assertEquals("“modul.pdf”: File terlalu besar untuk diterima server.", text?.body)
    }

    @Test
    fun text_nothingWhenUserCancelledEverything() {
        assertNull(importNotificationText(summary(cancelled = listOf(pdf), skipped = listOf(pdf))))
    }

    @Test
    fun viewModel_notifiesOnceWhenImportFinishes() = runTest(dispatcher) {
        val library = FakeLibraryRepository(networkDelayMs = 0)
        val importer = FakeImportRepository(library, minDurationMs = 0, msPerMb = 0)
        val received = mutableListOf<ImportSummary>()
        val vm = ImportViewModel(importer, library, ImportNotifier { received += it })

        vm.onFilesPicked(SampleFiles.multiple.filter { it.isSupported })
        advanceUntilIdle()

        assertEquals(1, received.size)
        assertEquals(4, received.single().added.size)
    }
}
