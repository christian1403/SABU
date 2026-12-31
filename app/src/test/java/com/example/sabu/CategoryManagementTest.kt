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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryManagementTest {
    private val dispatcher = StandardTestDispatcher()
    private val repo = FakeLibraryRepository(networkDelayMs = 0)

    @Before fun setUp() = Dispatchers.setMain(dispatcher)

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun editBook_canMoveToNewCategory() = runTest(dispatcher) {
        val vm = LibraryViewModel(repo)
        advanceUntilIdle()
        val book = vm.uiState.value.books.first { it.categoryIds == listOf(1L) }

        vm.editBookCategories(book)
        vm.toggleBookCategory(1)
        vm.openNewCategory()
        vm.onCategoryNameChange("Sejarah")
        vm.saveCategoryName()
        advanceUntilIdle()
        vm.saveBookCategories()
        advanceUntilIdle()

        val state = vm.uiState.value
        val created = state.categories.single { it.name == "Sejarah" }
        assertNull(state.bookCategories)
        assertEquals(1, created.booksCount)
        assertEquals(listOf(created.id), state.books.first { it.id == book.id }.categoryIds)
    }

    @Test
    fun failedSave_keepsSheetAndSelection() = runTest(dispatcher) {
        val failing = object : LibraryRepository by repo {
            override suspend fun setBookCategories(bookId: Long, categoryIds: List<Long>) =
                ApiResult.NetworkError("Tidak bisa terhubung ke server.")
        }
        val vm = LibraryViewModel(failing)
        advanceUntilIdle()
        vm.editBookCategories(vm.uiState.value.books.first())
        vm.toggleBookCategory(5)
        vm.saveBookCategories()
        advanceUntilIdle()

        val editing = vm.uiState.value.bookCategories!!
        assertFalse(editing.isSaving)
        assertNotNull(editing.error)
        assertTrue(5L in editing.selectedIds)
    }

    @Test
    fun rename_rejectsDuplicate_thenSaves() = runTest(dispatcher) {
        val vm = LibraryViewModel(repo)
        advanceUntilIdle()
        vm.openRenameCategory(vm.uiState.value.categories.first { it.id == 1L })
        vm.onCategoryNameChange("hikayat")
        vm.saveCategoryName()
        advanceUntilIdle()
        assertTrue(vm.uiState.value.categoryNameDialog!!.error!!.contains("sudah ada"))

        vm.onCategoryNameChange("Roman")
        vm.saveCategoryName()
        advanceUntilIdle()
        assertNull(vm.uiState.value.categoryNameDialog)
        assertEquals("Roman", vm.uiState.value.categories.first { it.id == 1L }.name)
    }

    @Test
    fun deletingSelectedCategory_showsAllBooks() = runTest(dispatcher) {
        val vm = LibraryViewModel(repo)
        advanceUntilIdle()
        val total = vm.uiState.value.books.size
        vm.selectCategory(1)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.books.size < total)

        vm.requestDeleteCategory(vm.uiState.value.selectedCategory!!)
        vm.confirmDeleteCategory()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.selectedCategoryId)
        assertNull(state.deleteCategory)
        assertEquals(total, state.books.size)
        assertTrue(state.categories.none { it.id == 1L })
    }
}
