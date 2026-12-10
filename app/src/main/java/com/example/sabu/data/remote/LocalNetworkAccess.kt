package com.example.sabu.data.remote

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.sabu.BuildConfig
import java.net.URI

/**
 * Android 17 (API 37) "Local Network Protection": app dengan targetSdk 37 tidak boleh membuka koneksi
 * ke alamat jaringan lokal (mis. 10.0.2.2, 192.168.x.x) tanpa izin runtime `ACCESS_LOCAL_NETWORK`.
 * Tanpa izin, paket dibuang diam-diam sehingga terlihat seperti timeout.
 *
 * Loopback (127.0.0.1 / localhost, mis. lewat `adb reverse`) tidak terkena aturan ini.
 */
object LocalNetworkAccess {

    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"
    private const val API_LOCAL_NETWORK_PROTECTION = 37

    private var appContext: Context? = null

    /** Dipanggil sekali dari `SabuApplication`. */
    fun init(context: Context) {
        appContext = context.applicationContext
    }

    /** True bila perangkat ini perlu izin jaringan lokal untuk menjangkau [baseUrl]. */
    fun isRequired(baseUrl: String = BuildConfig.API_BASE_URL): Boolean =
        Build.VERSION.SDK_INT >= API_LOCAL_NETWORK_PROTECTION &&
            isLocalNetworkHost(runCatching { URI(baseUrl).host }.getOrNull())

    fun isGranted(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, PERMISSION) == PackageManager.PERMISSION_GRANTED

    /** True bila izin dibutuhkan tapi belum diberikan. False di luar app (mis. unit test). */
    fun isMissing(): Boolean {
        val context = appContext ?: return false
        return isRequired() && !isGranted(context)
    }

    /** IP privat / link-local / mDNS = jaringan lokal. Loopback bukan. */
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
