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

object PushTokens {
    private const val TAG = "SabuPush"

    suspend fun current(context: Context, timeoutMs: Long = 3_000): String? {
        if (!BuildConfig.FCM_ENABLED || FirebaseApp.getApps(context).isEmpty()) return null
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                    if (!task.isSuccessful) Log.w(TAG, "Gagal mengambil token FCM", task.exception)
                    else if (BuildConfig.DEBUG) Log.d(TAG, "Token FCM: ${task.result}")
                    if (cont.isActive) cont.resume(if (task.isSuccessful) task.result else null)
                }
            }
        }
    }
}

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
