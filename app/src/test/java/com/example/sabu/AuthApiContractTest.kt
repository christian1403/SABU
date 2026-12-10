package com.example.sabu

import com.example.sabu.data.ApiResult
import com.example.sabu.data.SessionManager
import com.example.sabu.data.model.ApiEnvelope
import com.example.sabu.data.model.ApiErrorBody
import com.example.sabu.data.model.AuthData
import com.example.sabu.data.model.LoginRequest
import com.example.sabu.data.model.MeData
import com.example.sabu.data.model.RegisterRequest
import com.example.sabu.data.remote.ApiClient
import com.example.sabu.data.remote.LocalNetworkAccess
import com.example.sabu.data.repository.RemoteAuthRepository
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Memastikan model JSON cocok dengan API SABU v1. Contoh respons di sini disalin dari
 * server lokal (`php artisan serve`, 6 Desember 2026).
 */
class AuthApiContractTest {

    private val json = ApiClient.json

    @Test
    fun loginResponse_parses() {
        val body = """
            {"success":true,"message":"Login berhasil.","data":{"user":{"id":1,"name":"Kelompok CPZ",
            "username":"cpz","email":"cpz@sabu.app","role":"user","created_at":"2026-12-05T17:57:39+00:00"},
            "token":"1|abc","token_type":"Bearer"}}
        """.trimIndent()
        val envelope = json.decodeFromString<ApiEnvelope<AuthData>>(body)
        assertTrue(envelope.success)
        assertEquals("1|abc", envelope.data!!.token)
        assertEquals("cpz", envelope.data.user.username)
        assertEquals("cpz@sabu.app", envelope.data.user.email)
    }

    @Test
    fun meResponse_parses() {
        val body = """
            {"success":true,"message":"Profil pengguna berhasil diambil.","data":{"user":{"id":1,
            "name":"Kelompok CPZ","username":"cpz","email":"cpz@sabu.app","role":"user"},"devices_count":0}}
        """.trimIndent()
        assertEquals("Kelompok CPZ", json.decodeFromString<ApiEnvelope<MeData>>(body).data!!.user.name)
    }

    @Test
    fun validationError_parses() {
        val body = """
            {"success":false,"message":"Validasi gagal.","errors":{"username":["Username sudah dipakai."],
            "password":["Konfirmasi kata sandi tidak cocok.","Kata sandi minimal 8 karakter."]}}
        """.trimIndent()
        val error = json.decodeFromString<ApiErrorBody>(body)
        assertEquals("Validasi gagal.", error.message)
        assertEquals("Username sudah dipakai.", error.errors["username"]!!.first())
    }

    @Test
    fun loginRequest_sendsPlatformAndDevice_butNotNullFcmToken() {
        val obj = json.parseToJsonElement(
            json.encodeToString(LoginRequest.serializer(), LoginRequest("cpz", "password", "Pixel 8"))
        ).jsonObject
        assertEquals(setOf("username", "password", "device_name", "platform"), obj.keys)
    }

    @Test
    fun registerRequest_omitsEmptyUsername() {
        val request = RegisterRequest("Christian", "c@sabu.app", "bacabuku1", "bacabuku1", "Pixel 8")
        val obj = json.parseToJsonElement(json.encodeToString(RegisterRequest.serializer(), request)).jsonObject
        assertFalse("username" in obj)
        assertTrue("password_confirmation" in obj)
    }

    @Test
    fun localNetworkHost_detection() {
        assertTrue(LocalNetworkAccess.isLocalNetworkHost("10.0.2.2"))
        assertTrue(LocalNetworkAccess.isLocalNetworkHost("192.168.1.10"))
        assertTrue(LocalNetworkAccess.isLocalNetworkHost("172.20.0.1"))
        assertFalse(LocalNetworkAccess.isLocalNetworkHost("127.0.0.1"))
        assertFalse(LocalNetworkAccess.isLocalNetworkHost("localhost"))
        assertFalse(LocalNetworkAccess.isLocalNetworkHost("api.sabu.app"))
        assertFalse(LocalNetworkAccess.isLocalNetworkHost("8.8.8.8"))
    }

    /**
     * Uji langsung ke server lokal. Hanya jalan bila env `SABU_LIVE_API=1`
     * (mis. `$env:SABU_LIVE_API=1; .\gradlew.bat testDebugUnitTest`). Login akun dummy server lalu logout.
     */
    @Test
    fun live_loginAndLogout_withServerDummyUser() = runBlocking {
        assumeTrue(System.getenv("SABU_LIVE_API") == "1")
        val session = SessionManager()
        val baseUrl = System.getenv("SABU_API_URL") ?: "http://127.0.0.1:8000/api/v1/"
        val repo = RemoteAuthRepository(ApiClient.create(session, baseUrl), session, deviceName = "Unit test")

        val wrong = repo.login("cpz", "salah")
        assertEquals(401, (wrong as ApiResult.HttpError).code)

        val ok = repo.login("cpz", "password")
        assertTrue(ok.toString(), ok is ApiResult.Success)
        assertEquals("cpz", session.user?.username)

        repo.logout()
        assertEquals(null, session.token)
    }
}
