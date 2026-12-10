package com.example.sabu

import com.example.sabu.data.ApiResult
import com.example.sabu.data.repository.FakeExploreRepository
import com.example.sabu.data.repository.FakeLibraryRepository
import com.example.sabu.ui.explore.ExploreMode
import com.example.sabu.ui.explore.ExploreViewModel
import com.example.sabu.ui.explore.ListError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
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
class ExploreTest {

    private val dispatcher = StandardTestDispatcher()
    private lateinit var library: FakeLibraryRepository
    private lateinit var explore: FakeExploreRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        library = FakeLibraryRepository(networkDelayMs = 0)
        explore = FakeExploreRepository(library, networkDelayMs = 0)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun newViewModel() = ExploreViewModel(explore, library)

    // ---------- Repository ----------

    @Test
    fun search_hikayat_returnsFiveBooks_withLibraryStatus() = runBlocking {
        val result = explore.search("hikayat") as ApiResult.Success
        assertEquals(5, result.data.size)
        // Hang Tuah & Hikayat Abdullah sudah ada di dummy Pustaka.
        assertTrue(result.data.first { it.title == "Hikayat Hang Tuah" }.isInLibrary)
        assertFalse(result.data.first { it.title == "Hikayat Raja-Raja Pasai" }.isInLibrary)
    }

    @Test
    fun search_allWordsMustMatch() = runBlocking {
        assertEquals(0, (explore.search("hikayat kancil 3") as ApiResult.Success).data.size)
        assertEquals(1, (explore.search("marah rusli") as ApiResult.Success).data.size)
    }

    @Test
    fun search_offlineKeyword_returnsNetworkError() = runBlocking {
        assertTrue(explore.search("hikayat offline") is ApiResult.NetworkError)
    }

    @Test
    fun addToLibrary_newBook_appearsInLibraryWithCategory() = runBlocking {
        val book = (explore.addToLibrary("gutenberg-raja-pasai", listOf(2L)) as ApiResult.Success).data
        assertEquals(listOf(2L), book.categoryIds)
        val inHikayat = (library.getBooks(categoryId = 2L) as ApiResult.Success).data
        assertTrue(inHikayat.any { it.id == book.id })
        // Menambahkan lagi tidak membuat duplikat, hanya mengganti kategori.
        val again = (explore.addToLibrary("gutenberg-raja-pasai", listOf(1L)) as ApiResult.Success).data
        assertEquals(book.id, again.id)
        assertEquals(listOf(1L), again.categoryIds)
    }

    // ---------- ViewModel ----------

    @Test
    fun init_loadsSections() = runTest(dispatcher) {
        val vm = newViewModel()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertFalse(state.sectionsLoading)
        assertEquals(listOf("Populer minggu ini", "Hikayat & sastra lama", "Syair & gurindam"), state.sections.map { it.title })
    }

    @Test
    fun query_isDebounced_thenShowsResults() = runTest(dispatcher) {
        val vm = newViewModel()
        advanceUntilIdle()
        vm.openSearch()
        vm.onQueryChange("hik")
        vm.onQueryChange("hikayat")
        advanceUntilIdle()
        val state = vm.uiState.value
        assertEquals(ExploreMode.Search, state.mode)
        assertEquals("hikayat", state.searchedQuery)
        assertEquals(5, state.results.size)
    }

    @Test
    fun query_noResults_and_offline() = runTest(dispatcher) {
        val vm = newViewModel()
        advanceUntilIdle()
        vm.openSearch()
        vm.onQueryChange("hikayat kancil 3")
        advanceUntilIdle()
        assertTrue(vm.uiState.value.results.isEmpty())
        assertNull(vm.uiState.value.resultsError)

        vm.onQueryChange("offline")
        advanceUntilIdle()
        assertEquals(ListError.Offline, vm.uiState.value.resultsError)
    }

    @Test
    fun saveToCategory_marksBookInLibrary_andEmitsMessage() = runTest(dispatcher) {
        val vm = newViewModel()
        advanceUntilIdle()
        vm.openSearch()
        vm.onQueryChange("raja-raja pasai")
        advanceUntilIdle()
        val book = vm.uiState.value.results.single()
        assertFalse(book.isInLibrary)

        vm.openAddToCategory(book)
        advanceUntilIdle()
        vm.toggleCategory(2L)
        vm.save()
        advanceUntilIdle()

        val state = vm.uiState.value
        assertNull(state.sheet)
        assertTrue(state.results.single().isInLibrary)
        assertEquals("Ditambahkan ke Hikayat", state.message?.text)
        assertTrue(state.message!!.isNewInLibrary)
    }

    @Test
    fun newCategory_duplicateName_showsError_thenCreateAndAdd() = runTest(dispatcher) {
        val vm = newViewModel()
        advanceUntilIdle()
        val book = vm.uiState.value.sections.first().books.first { !it.isInLibrary }
        vm.openAddToCategory(book)
        advanceUntilIdle()

        vm.showNewCategory()
        vm.onNewCategoryNameChange("novel")
        vm.createCategoryAndAdd()
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.sheet?.newCategoryError)

        vm.onNewCategoryNameChange("Sastra Melayu")
        vm.createCategoryAndAdd()
        advanceUntilIdle()
        val state = vm.uiState.value
        assertNull(state.sheet)
        assertEquals("Ditambahkan ke Sastra Melayu", state.message?.text)
        val categories = (library.getCategories() as ApiResult.Success).data
        assertTrue(categories.any { it.name == "Sastra Melayu" })
    }

    @Test
    fun backToHome_resetsSearch() = runTest(dispatcher) {
        val vm = newViewModel()
        advanceUntilIdle()
        vm.openSearch()
        vm.onQueryChange("hikayat")
        advanceUntilIdle()
        vm.backToHome()
        val state = vm.uiState.value
        assertEquals(ExploreMode.Home, state.mode)
        assertEquals("", state.query)
        assertTrue(state.results.isEmpty())
    }
}
