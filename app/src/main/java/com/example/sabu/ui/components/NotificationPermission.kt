package com.example.sabu.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.sabu.notification.SabuNotifications

/**
 * Meminta izin notifikasi (Android 13+) tepat saat dibutuhkan, yaitu ketika user mulai mengimpor,
 * supaya dialog sistem punya konteks yang jelas. Hasilnya: fungsi `(lanjutkan) -> Unit` yang
 * menampilkan dialog izin bila perlu, lalu menjalankan `lanjutkan` apa pun jawaban user.
 *
 * Bila user sudah menolak dua kali, Android tidak menampilkan dialog lagi dan `lanjutkan` langsung jalan;
 * izin tetap bisa dinyalakan dari Setelan › Aplikasi › SABU › Notifikasi.
 */
@Composable
fun rememberNotificationPermissionRequest(): (onDone: () -> Unit) -> Unit {
    val context = LocalContext.current
    val pending = remember { arrayOfNulls<() -> Unit>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        pending[0]?.invoke()
        pending[0] = null
    }
    return remember(context, launcher) {
        { onDone ->
            if (SabuNotifications.needsPermission(context)) {
                pending[0] = onDone
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onDone()
            }
        }
    }
}
