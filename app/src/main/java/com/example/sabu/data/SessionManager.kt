package com.example.sabu.data

import com.example.sabu.data.model.User

/**
 * Menyimpan token & user yang sedang login.
 * Saat ini hanya di memori (hilang saat app ditutup).
 * TODO: simpan token di DataStore agar user tetap login setelah app dibuka ulang.
 */
class SessionManager {
    @Volatile var token: String? = null
        private set
    @Volatile var user: User? = null
        private set

    fun save(token: String, user: User) {
        this.token = token
        this.user = user
    }

    fun clear() {
        token = null
        user = null
    }
}
