package com.example.sabu

import com.example.sabu.data.SessionManager
import com.example.sabu.data.SessionStore
import com.example.sabu.data.StoredSession
import com.example.sabu.data.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionTest {
    private class MemoryStore(var saved: StoredSession? = null) : SessionStore {
        override fun load() = saved
        override fun save(session: StoredSession) { saved = session }
        override fun clear() { saved = null }
    }

    private val user = User(id = 7, name = "Rina", email = "rina@example.com")

    @Test
    fun savedSessionIsRestoredAfterRestart() {
        val store = MemoryStore()
        SessionManager(store).save("token-1", user)

        val restarted = SessionManager(store)
        assertEquals("token-1", restarted.token)
        assertEquals(user, restarted.user)
        assertEquals(user, restarted.userFlow.value)
    }

    @Test
    fun clearRemovesStoredSession() {
        val store = MemoryStore()
        val session = SessionManager(store)
        session.save("token-1", user)
        session.clear()

        assertNull(store.saved)
        assertNull(SessionManager(store).user)
    }

    @Test
    fun expireOnlyClearsWhenRejectedTokenIsCurrent() {
        val store = MemoryStore()
        val session = SessionManager(store)
        session.save("token-2", user)

        session.expire("token-1")
        assertEquals("token-2", session.token)

        session.expire("token-2")
        assertNull(session.token)
        assertNull(session.userFlow.value)
        assertNull(store.saved)
    }
}
