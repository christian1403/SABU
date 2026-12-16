package com.example.sabu.data.remote

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.sabu.BuildConfig
import java.net.URI

object LocalNetworkAccess {

    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    private const val API_LOCAL_NETWORK_PROTECTION = 37

    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    fun isRequired(baseUrl: String = BuildConfig.API_BASE_URL): Boolean =
        Build.VERSION.SDK_INT >= API_LOCAL_NETWORK_PROTECTION &&
            isLocalNetworkHost(runCatching { URI(baseUrl).host }.getOrNull())

    fun isGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    fun isMissing(): Boolean {
        val context = appContext ?: return false
        return isRequired() && !isGranted(context)
    }

    fun isLocalNetworkHost(host: String?): Boolean {
        val h = host?.lowercase()?.trim('[', ']') ?: return false
        if (h == "localhost" || h.startsWith("127.") || h == "::1") return false
        if (h.endsWith(".local")) return true
        val parts = h.split('.').mapNotNull { it.toIntOrNull() }
        if (parts.size != 4) return h.startsWith("fc") || h.startsWith("fd") || h.startsWith("fe80")
        val (a, b) = parts
        return a == 10 ||
            (a == 172 && b in 16..31) ||
            (a == 192 && b == 168) ||
            (a == 169 && b == 254)
    }
}
