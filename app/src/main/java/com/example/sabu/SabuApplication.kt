package com.example.sabu

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.crossfade
import com.example.sabu.data.remote.LocalNetworkAccess
import com.example.sabu.di.AppContainer
import com.example.sabu.notification.SabuNotifications

class SabuApplication : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        LocalNetworkAccess.init(this)
        SabuNotifications.createChannels(this)
        container = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { container.mediaHttpClient })) }
            .crossfade(true)
            .build()
}
