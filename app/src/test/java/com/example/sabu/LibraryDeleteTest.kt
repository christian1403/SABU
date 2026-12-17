package com.example.sabu

import com.example.sabu.data.ApiResult
import com.example.sabu.data.repository.FakeLibraryRepository
import com.example.sabu.data.repository.LibraryRepository
import com.example.sabu.ui.library.LibraryViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LibraryDeleteTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun confirmDelete_removesBookAndShowsMessage() = runTest(dispatcher) {
        val repo = FakeLibraryRepository(networkDelayMs = 0)
        val vm = LibraryViewModel(repo)
        advanceUntilIdle()
        val book = vm.uiState.value.books.first { it.title == "Siti Nurbaya" }

        vm.requestDelete(book)
        assertEquals(book, vm.uiState.value.pendingDelete)

        vm.confirmDelete()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.pendingDelete)
        assertFalse(state.isDeleting)
        assertTrue(state.books.none { it.id == book.id })
        assertEquals("“Siti Nurbaya” dihapus dari Pustaka.", state.message)
        assertTrue((repo.getBooks() as ApiResult.Success).data.none { it.id == book.id })

        vm.consumeMessage()
        assertNull(vm.uiState.value.message)
    }

    @Test
    fun cancelDelete_keepsBook() = runTest(dispatcher) {
        val vm = LibraryViewModel(FakeLibraryRepository(networkDelayMs = 0))
        advanceUntilIdle()
        val book = vm.uiState.value.books.first()

        vm.requestDelete(book)
        vm.cancelDelete()

        assertNull(vm.uiState.value.pendingDelete)
        assertTrue(vm.uiState.value.books.any { it.id == book.id })
    }

    @Test
    fun failedDelete_keepsDialogOpenWithError() = runTest(dispatcher) {
        val fake = FakeLibraryRepository(networkDelayMs = 0)
        val failing = object : LibraryRepository by fake {
            override suspend fun deleteBook(id: Long): ApiResult<Unit> =
                ApiResult.NetworkError("Tidak bisa terhubung ke server.")
        }
        val vm = LibraryViewModel(failing)
        advanceUntilIdle()
        val book = vm.uiState.value.books.first()

        vm.requestDelete(book)
        vm.confirmDelete()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertEquals(book, state.pendingDelete)
        assertFalse(state.isDeleting)
        assertEquals("Tidak bisa terhubung ke server.", state.deleteError)
        assertTrue(state.books.any { it.id == book.id })
        assertNull(state.message)
    }
}
