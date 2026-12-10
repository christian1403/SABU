package com.example.sabu.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.sabu.R

/** Saluran (channel) dan cara menampilkan notifikasi SABU. Dipakai notifikasi lokal maupun push FCM. */
object SabuNotifications {

    /** Hasil impor buku. Prioritas biasa: muncul di status bar tanpa menutupi layar. */
    const val CHANNEL_IMPORT = "import"

    /** Push dari server. ID ini juga dipasang di AndroidManifest (`default_notification_channel_id`). */
    const val CHANNEL_GENERAL = "general"

    /** Satu ID untuk hasil impor: impor berikutnya menggantikan notifikasi sebelumnya. */
    const val ID_IMPORT_RESULT = 1001

    /** Dipanggil sekali saat app dibuka. Android 8+ wajib punya channel sebelum menampilkan notifikasi. */
    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_IMPORT, "Impor buku", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Kabar saat impor buku selesai atau gagal."
                },
                NotificationChannel(CHANNEL_GENERAL, "Info SABU", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Pemberitahuan dari server SABU."
                },
            )
        )
    }

    /** False bila izin notifikasi (Android 13+) belum diberikan atau notifikasi dimatikan di Setelan. */
    fun canPost(context: Context): Boolean {
        val permissionOk = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permissionOk && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** Menampilkan notifikasi; diam saja bila tidak diizinkan. Ketuk notifikasi = buka SABU. */
    @SuppressLint("MissingPermission") // sudah dicek di canPost()
    fun show(context: Context, id: Int, channelId: String, title: String, body: String) {
        if (!canPost(context)) return
        val openApp = context.packageManager.getLaunchIntentForPackage(context.packageName)?.apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        }
        val contentIntent = openApp?.let {
            PendingIntent.getActivity(context, id, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_sabu)
            .setColor(ContextCompat.getColor(context, R.color.sabu_teal))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    /** True bila perlu meminta izin notifikasi (Android 13+ dan belum diizinkan). */
    fun needsPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
}
