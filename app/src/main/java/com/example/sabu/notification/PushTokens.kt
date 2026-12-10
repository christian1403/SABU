package com.example.sabu.notification

import android.content.Context
import android.util.Log
import com.example.sabu.BuildConfig
import com.example.sabu.data.SessionManager
import com.example.sabu.data.model.FcmTokenRequest
import com.example.sabu.data.remote.SabuApiService
import com.example.sabu.data.remote.safeApiCall
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Token FCM perangkat ini. */
object PushTokens {
    private const val TAG = "SabuPush"

    /**
     * Token FCM, atau null bila Firebase belum dipasang (`app/google-services.json` belum ada),
     * gagal, atau lebih dari [timeoutMs]. Null = field `fcm_token` tidak dikirim ke server.
     */
    suspend fun current(context: Context, timeoutMs: Long = 3_000): String? {
        if (!BuildConfig.FCM_ENABLED || FirebaseApp.getApps(context).isEmpty()) return null
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    if (!task.isSuccessful) Log.w(TAG, "Gagal mengambil token FCM", task.exception)
                    // Build debug: token tampil di Logcat (tag SabuPush) untuk "Send test message" di Firebase Console.
                    else if (BuildConfig.DEBUG) Log.d(TAG, "Token FCM: ${task.result}")
                    if (cont.isActive) cont.resume(if (task.isSuccessful) task.result else null)
                }
            }
        }
    }
}

/**
 * Mengirim token FCM yang baru ke server (`POST /fcm/token`) bila user sedang masuk.
 * Saat Masuk/Daftar/Keluar token sudah ikut di body request, jadi ini hanya untuk token yang berganti.
 */
class PushTokenSync(
    private val api: SabuApiService,
    private val session: SessionManager,
    private val deviceName: String,
    private val scope: CoroutineScope,
) {
    fun onNewToken(token: String) {
        if (session.token == null) return
        scope.launch { safeApiCall { api.saveFcmToken(FcmTokenRequest(token, deviceName)) } }
    }
}
