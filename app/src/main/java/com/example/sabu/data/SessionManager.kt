package com.example.sabu.data

import com.example.sabu.data.model.User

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
