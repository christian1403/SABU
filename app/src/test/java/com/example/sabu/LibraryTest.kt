package com.example.sabu

import com.example.sabu.data.ApiResult
import com.example.sabu.data.repository.FakeLibraryRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryTest {

    private val repo = FakeLibraryRepository(networkDelayMs = 0)

    private fun <T> ApiResult<T>.data(): T = (this as ApiResult.Success).data

    @Test
    fun allBooks_sortedByLastRead() = runBlocking {
        val books = repo.getBooks().data()
        assertEquals(9, books.size)
        assertEquals("Max Havelaar", books.first().title)
        assertEquals(books.sortedByDescending { it.lastReadAt }, books)
    }

    @Test
    fun categories_haveCountsMatchingMockup() = runBlocking {
        val categories = repo.getCategories().data().associateBy { it.name }
        assertEquals(2, categories.getValue("Hikayat").booksCount)
        assertEquals(0, categories.getValue("Puisi").booksCount)
    }

    @Test
    fun filterByCategory_hikayatHasTwoBooks() = runBlocking {
        val hikayatId = repo.getCategories().data().first { it.name == "Hikayat" }.id
        val titles = repo.getBooks(categoryId = hikayatId).data().map { it.title }
        assertEquals(listOf("Hikayat Abdullah", "Hikayat Hang Tuah"), titles)
    }

    @Test
    fun filterByCategory_puisiIsEmpty() = runBlocking {
        val puisiId = repo.getCategories().data().first { it.name == "Puisi" }.id
        assertTrue(repo.getBooks(categoryId = puisiId).data().isEmpty())
    }

    @Test
    fun search_matchesTitleAndAuthorCaseInsensitive() = runBlocking {
        assertEquals(listOf("Siti Nurbaya"), repo.getBooks(query = "nurbaya").data().map { it.title })
        assertEquals(listOf("Max Havelaar"), repo.getBooks(query = "MULTATULI").data().map { it.title })
    }

    @Test
    fun search_combinedWithCategory() = runBlocking {
        val hikayatId = repo.getCategories().data().first { it.name == "Hikayat" }.id
        assertEquals(listOf("Hikayat Hang Tuah"), repo.getBooks(hikayatId, "tuah").data().map { it.title })
        assertTrue(repo.getBooks(hikayatId, "siti").data().isEmpty())
    }
}
