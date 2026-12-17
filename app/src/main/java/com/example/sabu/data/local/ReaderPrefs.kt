package com.example.sabu.data.local

enum class ReadingMode { Horizontal, Vertical }

class ReaderPrefs(private val storage: KeyValueStore, private val userId: () -> Long?) {

    var mode: ReadingMode
        get() = storage.get(KEY_MODE)?.let { v -> ReadingMode.entries.firstOrNull { it.name == v } } ?: ReadingMode.Horizontal
        set(value) = storage.put(KEY_MODE, value.name)

    fun lastPage(bookId: Long): Int = pageKey(bookId)?.let { storage.get(it)?.toIntOrNull() } ?: 0

    fun saveLastPage(bookId: Long, page: Int) {
        pageKey(bookId)?.let { storage.put(it, page.coerceAtLeast(0).toString()) }
    }

    private fun pageKey(bookId: Long): String? = userId()?.let { "reader_page_${it}_$bookId" }

    private companion object {
        const val KEY_MODE = "reader_mode"
    }
}
