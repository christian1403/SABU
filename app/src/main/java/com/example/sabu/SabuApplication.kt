package com.example.sabu

import android.app.Application
import com.example.sabu.data.remote.LocalNetworkAccess
import com.example.sabu.di.AppContainer
import com.example.sabu.notification.SabuNotifications

class SabuApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        LocalNetworkAccess.init(this)
        SabuNotifications.createChannels(this)
        container = AppContainer(this)
    }
}
