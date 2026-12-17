package com.example.sabu.data.local

import android.content.Context
import com.example.sabu.data.model.Category
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

interface KeyValueStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

class SharedPrefsKeyValueStore(context: Context, name: String = "sabu_categories") : KeyValueStore {
    private val prefs = context.applicationContext.getSharedPreferences(name, Context.MODE_PRIVATE)
    override fun get(key: String): String? = prefs.getString(key, null)
    override fun put(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}

class InMemoryKeyValueStore : KeyValueStore {
    private val map = mutableMapOf<String, String>()
    override fun get(key: String): String? = map[key]
    override fun put(key: String, value: String) {
        map[key] = value
    }
}

class LocalCategoryStore(
    private val storage: KeyValueStore,
    private val userId: () -> Long?,
) {
    @Serializable
    private data class StoredCategory(val id: Long, val name: String)

    @Serializable
    private data class Snapshot(
        val nextId: Long = 1,
        val categories: List<StoredCategory> = emptyList(),
        val assignments: Map<String, List<Long>> = emptyMap(),
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()

    private fun key(): String? = userId()?.let { "categories_user_$it" }

    private fun load(key: String): Snapshot =
        storage.get(key)?.let { runCatching { json.decodeFromString(Snapshot.serializer(), it) }.getOrNull() } ?: Snapshot()

    private fun save(key: String, snapshot: Snapshot) =
        storage.put(key, json.encodeToString(Snapshot.serializer(), snapshot))

    suspend fun categories(): List<Category> = mutex.withLock {
        val key = key() ?: return emptyList()
        val s = load(key)
        s.categories.map { c -> Category(c.id, c.name, booksCount = s.assignments.values.count { c.id in it }) }
    }

    suspend fun create(name: String): Category? = mutex.withLock {
        val key = key() ?: return null
        val s = load(key)
        val trimmed = name.trim()
        if (s.categories.any { it.name.equals(trimmed, ignoreCase = true) }) return null
        val created = StoredCategory(s.nextId, trimmed)
        save(key, s.copy(nextId = s.nextId + 1, categories = s.categories + created))
        Category(created.id, created.name, 0)
    }

    suspend fun assignments(): Map<Long, List<Long>> = mutex.withLock {
        val key = key() ?: return emptyMap()
        load(key).assignments.mapKeys { it.key.toLong() }
    }

    suspend fun setCategories(bookId: Long, categoryIds: List<Long>): List<Long> = mutex.withLock {
        val key = key() ?: return emptyList()
        val s = load(key)
        val valid = categoryIds.distinct().filter { id -> s.categories.any { it.id == id } }
        val assignments = s.assignments.toMutableMap()
        if (valid.isEmpty()) assignments.remove(bookId.toString()) else assignments[bookId.toString()] = valid
        save(key, s.copy(assignments = assignments))
        valid
    }

    suspend fun retainBooks(existingBookIds: Set<Long>) = mutex.withLock {
        val key = key() ?: return
        val s = load(key)
        val kept = s.assignments.filterKeys { it.toLong() in existingBookIds }
        if (kept.size != s.assignments.size) save(key, s.copy(assignments = kept))
    }
}
