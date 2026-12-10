package com.example.sabu.ui.auth

/** Validasi form Masuk & Daftar di sisi aplikasi (sebelum dikirim ke server). Null = valid. */
object AuthValidator {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val USERNAME_REGEX = Regex("^[A-Za-z0-9_-]+$")
    const val PASSWORD_MIN_LENGTH = 8

    fun email(email: String): String? = when {
        email.isBlank() -> "Email wajib diisi"
        !EMAIL_REGEX.matches(email.trim()) -> "Format email belum benar. Contoh: nama@email.com"
        else -> null
    }

    /** Untuk Masuk: email atau username, cukup tidak kosong (server yang mencocokkan). */
    fun loginIdentifier(value: String): String? =
        if (value.isBlank()) "Email atau username wajib diisi" else null

    /** Username opsional; bila diisi hanya huruf, angka, strip, dan underscore (aturan server). */
    fun username(value: String): String? {
        val v = value.trim()
        return when {
            v.isEmpty() -> null
            !USERNAME_REGEX.matches(v) -> "Hanya huruf, angka, strip (-), dan underscore (_)"
            else -> null
        }
    }

    fun name(name: String): String? = when {
        name.isBlank() -> "Nama wajib diisi"
        name.trim().length < 2 -> "Nama terlalu pendek"
        else -> null
    }

    /** Untuk Masuk: cukup tidak kosong. */
    fun loginPassword(password: String): String? =
        if (password.isEmpty()) "Kata sandi wajib diisi" else null

    /** Untuk Daftar: sesuai petunjuk di mockup, minimal 8 karakter, gabungan huruf dan angka. */
    fun newPassword(password: String): String? = when {
        password.isEmpty() -> "Kata sandi wajib diisi"
        password.length < PASSWORD_MIN_LENGTH -> "Kata sandi minimal $PASSWORD_MIN_LENGTH karakter"
        !password.any { it.isLetter() } || !password.any { it.isDigit() } ->
            "Kata sandi harus gabungan huruf dan angka"
        else -> null
    }

    fun passwordConfirmation(password: String, confirmation: String): String? = when {
        confirmation.isEmpty() -> "Ulangi kata sandi"
        confirmation != password -> "Kata sandi tidak sama"
        else -> null
    }
}
