package com.example.sabu

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.sabu.data.StoredSession
import com.example.sabu.data.local.EncryptedSessionStore
import com.example.sabu.data.model.User
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EncryptedSessionStoreTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun sessionRoundTripsAndIsNotStoredInPlainText() {
        val session = StoredSession("secret-token-123", User(id = 1, name = "Uji", email = "uji@example.com"))
        val store = EncryptedSessionStore(context)
        store.save(session)

        assertEquals(session, EncryptedSessionStore(context).load())
        val raw = context.getSharedPreferences("sabu_session", Context.MODE_PRIVATE).all.values.joinToString()
        assertFalse(raw.contains("secret-token-123"))

        store.clear()
        assertNull(EncryptedSessionStore(context).load())
    }
}
