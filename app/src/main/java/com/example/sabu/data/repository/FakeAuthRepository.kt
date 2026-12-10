package com.example.sabu.data.repository

import com.example.sabu.data.ApiResult
import com.example.sabu.data.SessionManager
import com.example.sabu.data.model.User
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Implementasi dummy (tanpa server). Meniru perilaku API SABU v1, termasuk jeda jaringan
 * dan pesan error-nya, supaya UI bisa dites tanpa backend. Aktif bila `USE_DUMMY_AUTH = true`.
 *
 * Akun dummy (masuk dengan email **atau** username):
 * - demo@sabu.id / demo   · sabu1234  → berhasil masuk
 * - admin@sabu.id / admin · admin1234 → berhasil masuk
 * - cpz@sabu.app / cpz    · password  → sama dengan user dummy di server
 * - offline@sabu.id                   → simulasi gagal koneksi (login & daftar)
 * - selain itu                        → 401 "Email/username atau kata sandi salah."
 *
 * Akun yang dibuat lewat layar Daftar ikut tersimpan di sini (hanya di memori).
 */
class FakeAuthRepository(
    private val session: SessionManager,
    private val networkDelayMs: Long = 1_200,
) : AuthRepository {

    private data class DummyAccount(val password: String, val user: User)

    private val mutex = Mutex()
    private val accounts = mutableListOf(
        DummyAccount("sabu1234", User(1, "Pembaca Demo", "demo@sabu.id", username = "demo")),
        DummyAccount("admin1234", User(2, "Admin SABU", "admin@sabu.id", username = "admin", role = "admin")),
        DummyAccount("password", User(3, "Kelompok CPZ", "cpz@sabu.app", username = "cpz")),
    )
    private var nextId = 4L

    override suspend fun login(identifier: String, password: String): ApiResult<User> {
        delay(networkDelayMs)
        val key = identifier.trim().lowercase()
        if (key == OFFLINE_EMAIL) return offline()

        val account = mutex.withLock { accounts.firstOrNull { it.matches(key) } }
        if (account == null || account.password != password) {
            return ApiResult.HttpError(code = 401, message = "Email/username atau kata sandi salah.")
        }

        session.save(token = "dummy-token-${account.user.id}", user = account.user)
        return ApiResult.Success(account.user)
    }

    override suspend fun register(
        name: String,
        username: String?,
        email: String,
        password: String,
        passwordConfirmation: String,
    ): ApiResult<User> {
        delay(networkDelayMs)
        val emailKey = email.trim().lowercase()
        val usernameKey = username?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        if (emailKey == OFFLINE_EMAIL) return offline()

        // Meniru aturan validasi server: nama min 2, username unik & [A-Za-z0-9_-], email unik,
        // kata sandi min 8 + angka + confirmed.
        val errors = mutableMapOf<String, String>()
        if (name.trim().length < 2) errors["name"] = "Nama minimal 2 karakter."
        if (usernameKey != null && !USERNAME_REGEX.matches(usernameKey)) {
            errors["username"] = "Username hanya boleh berisi huruf, angka, strip, dan underscore."
        }
        when {
            password != passwordConfirmation -> errors["password"] = "Konfirmasi kata sandi tidak cocok."
            password.length < 8 -> errors["password"] = "Kata sandi minimal 8 karakter."
            password.none { it.isDigit() } -> errors["password"] = "Kata sandi harus mengandung angka."
        }

        val user = mutex.withLock {
            if (usernameKey != null && accounts.any { it.user.username == usernameKey }) {
                errors.putIfAbsent("username", "Username sudah dipakai.")
            }
            if (accounts.any { it.user.email == emailKey }) errors["email"] = "Email sudah terdaftar."
            if (errors.isNotEmpty()) return validationError(errors)

            User(nextId++, name.trim(), emailKey, username = usernameKey, role = "user")
                .also { accounts += DummyAccount(password, it) }
        }

        session.save(token = "dummy-token-${user.id}", user = user)
        return ApiResult.Success(user)
    }

    override suspend fun logout() {
        delay(300)
        session.clear()
    }

    private fun DummyAccount.matches(key: String) = user.email == key || user.username == key

    private fun offline() =
        ApiResult.NetworkError("Tidak bisa terhubung ke server. Periksa koneksi internetmu.")

    private fun validationError(errors: Map<String, String>) =
        ApiResult.HttpError(code = 422, message = "Validasi gagal.", fieldErrors = errors)

    private companion object {
        const val OFFLINE_EMAIL = "offline@sabu.id"
        val USERNAME_REGEX = Regex("^[a-z0-9_-]+$")
    }
}
