package com.example.sabu

import com.example.sabu.data.remote.ServerUrls
import org.junit.Assert.assertEquals
import org.junit.Test

class ServerUrlsTest {

    private val emulatorBase = "http://10.0.2.2:8000/api/v1/"

    @Test
    fun loopbackHost_isRewrittenToApiHost() {
        assertEquals(
            "http://10.0.2.2:8000/storage/sampul/abc.jpg",
            ServerUrls.reachable("http://127.0.0.1:8000/storage/sampul/abc.jpg", emulatorBase),
        )
        assertEquals(
            "http://192.168.1.20:8000/storage/sampul/abc.jpg?v=2",
            ServerUrls.reachable("http://localhost/storage/sampul/abc.jpg?v=2", "http://192.168.1.20:8000/api/v1/"),
        )
    }

    @Test
    fun relativePath_isResolvedAgainstApiHost() {
        assertEquals(
            "http://10.0.2.2:8000/storage/sampul/abc.jpg",
            ServerUrls.reachable("/storage/sampul/abc.jpg", emulatorBase),
        )
    }

    @Test
    fun otherUrls_areKeptAsIs() {
        val cdn = "https://covers.openlibrary.org/b/id/123-M.jpg"
        assertEquals(cdn, ServerUrls.reachable(cdn, emulatorBase))
        assertEquals("content://media/picker/0/1", ServerUrls.reachable("content://media/picker/0/1", emulatorBase))
        val local = "http://127.0.0.1:8000/storage/a.jpg"
        assertEquals(local, ServerUrls.reachable(local, "http://127.0.0.1:8000/api/v1/"))
    }
}
