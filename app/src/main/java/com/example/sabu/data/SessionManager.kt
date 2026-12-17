package com.example.sabu.data

import com.example.sabu.data.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable

@Serializable
data class StoredSession(val token: String, val user: User)

interface SessionStore {
    fun load(): StoredSession?
    fun save(session: StoredSession)
    fun clear()
}

object InMemorySessionStore : SessionStore {
    override fun load(): StoredSession? = null
    override fun save(session: StoredSession) = Unit
    override fun clear() = Unit
}

class SessionManager(private val store: SessionStore = InMemorySessionStore) {
    private val restored = store.load()

    @Volatile var token: String? = restored?.token
        private set

    private val _user = MutableStateFlow(restored?.user)
    val userFlow: StateFlow<User?> = _user.asStateFlow()
    val user: User? get() = _user.value

    @Synchronized
    fun save(token: String, user: User) {
        this.token = token
        _user.value = user
        store.save(StoredSession(token, user))
    }

    @Synchronized
    fun clear() {
        token = null
        _user.value = null
        store.clear()
    }

    @Synchronized
    fun expire(rejectedToken: String) {
        if (token == rejectedToken) clear()
    }
}
