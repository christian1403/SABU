package com.example.sabu

import com.example.sabu.data.ApiResult
import com.example.sabu.data.SessionManager
import com.example.sabu.data.repository.FakeAuthRepository
import com.example.sabu.ui.auth.AuthValidator
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthTest {

    // ---------- Validasi ----------

    @Test
    fun validateEmail_rejectsBlankAndMalformed() {
        assertEquals("Email wajib diisi", AuthValidator.email(""))
        assertTrue(AuthValidator.email("christian@sabu")!!.startsWith("Format email"))
        assertNull(AuthValidator.email("demo@sabu.id"))
    }

    @Test
    fun validateNewPassword_requiresLengthLettersAndDigits() {
        assertNotNull(AuthValidator.newPassword(""))
        assertNotNull(AuthValidator.newPassword("ab12"))        // terlalu pendek
        assertNotNull(AuthValidator.newPassword("abcdefgh"))    // tanpa angka
        assertNotNull(AuthValidator.newPassword("12345678"))    // tanpa huruf
        assertNull(AuthValidator.newPassword("bacabuku1"))
    }

    @Test
    fun validateConfirmation_mustMatch() {
        assertNotNull(AuthValidator.passwordConfirmation("bacabuku1", ""))
        assertNotNull(AuthValidator.passwordConfirmation("bacabuku1", "bacabuku2"))
        assertNull(AuthValidator.passwordConfirmation("bacabuku1", "bacabuku1"))
    }

    @Test
    fun validateUsername_optionalButRestrictedCharacters() {
        assertNull(AuthValidator.username(""))
        assertNull(AuthValidator.username("christian_1-a"))
        assertNotNull(AuthValidator.username("a b!"))
        assertNotNull(AuthValidator.loginIdentifier("  "))
        assertNull(AuthValidator.loginIdentifier("cpz"))
    }

    // ---------- Login dummy ----------

    @Test
    fun fakeLogin_successSavesSession() = runBlocking {
        val session = SessionManager()
        val repo = FakeAuthRepository(session, networkDelayMs = 0)

        val result = repo.login("demo@sabu.id", "sabu1234")

        assertTrue(result is ApiResult.Success)
        assertEquals("demo@sabu.id", session.user?.email)
        assertNotNull(session.token)
    }

    @Test
    fun fakeLogin_withUsername() = runBlocking {
        val session = SessionManager()
        val repo = FakeAuthRepository(session, networkDelayMs = 0)
        assertTrue(repo.login("CPZ", "password") is ApiResult.Success)
        assertEquals("cpz", session.user?.username)
    }

    @Test
    fun fakeLogin_wrongPasswordReturns401() = runBlocking {
        val repo = FakeAuthRepository(SessionManager(), networkDelayMs = 0)
        val result = repo.login("demo@sabu.id", "salah")
        assertEquals(401, (result as ApiResult.HttpError).code)
    }

    @Test
    fun fakeLogin_offlineAccountReturnsNetworkError() = runBlocking {
        val repo = FakeAuthRepository(SessionManager(), networkDelayMs = 0)
        assertTrue(repo.login("offline@sabu.id", "x") is ApiResult.NetworkError)
    }

    // ---------- Daftar dummy ----------

    @Test
    fun fakeRegister_successLogsInAndAccountCanLoginAgain() = runBlocking {
        val session = SessionManager()
        val repo = FakeAuthRepository(session, networkDelayMs = 0)

        val result = repo.register("Christian Chandra", "Christian_1", "Baru@Sabu.id", "bacabuku1", "bacabuku1")

        assertTrue(result is ApiResult.Success)
        assertEquals("baru@sabu.id", session.user?.email)

        repo.logout()
        assertNull(session.user)
        assertTrue(repo.login("baru@sabu.id", "bacabuku1") is ApiResult.Success)
        // Bisa juga masuk dengan username.
        assertTrue(repo.login("christian_1", "bacabuku1") is ApiResult.Success)
    }

    @Test
    fun fakeRegister_duplicateEmailReturns422OnEmailField() = runBlocking {
        val repo = FakeAuthRepository(SessionManager(), networkDelayMs = 0)
        val result = repo.register("Siapa", null, "demo@sabu.id", "bacabuku1", "bacabuku1") as ApiResult.HttpError
        assertEquals(422, result.code)
        assertNotNull(result.fieldErrors["email"])
    }

    @Test
    fun fakeRegister_duplicateUsernameReturns422OnUsernameField() = runBlocking {
        val repo = FakeAuthRepository(SessionManager(), networkDelayMs = 0)
        val result = repo.register("Siapa", "demo", "unik@sabu.id", "bacabuku1", "bacabuku1") as ApiResult.HttpError
        assertNotNull(result.fieldErrors["username"])
    }

    @Test
    fun fakeRegister_mismatchedConfirmationReturns422OnPasswordField() = runBlocking {
        val repo = FakeAuthRepository(SessionManager(), networkDelayMs = 0)
        val result = repo.register("Siapa", null, "lain@sabu.id", "bacabuku1", "beda") as ApiResult.HttpError
        assertNotNull(result.fieldErrors["password"])
    }
}
