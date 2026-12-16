package com.example.sabu.notification

import android.content.Context
import com.example.sabu.ui.importbook.ImportNotifier
import com.example.sabu.ui.importbook.ImportSummary
import com.example.sabu.ui.importbook.importNotificationText

class AndroidImportNotifier(context: Context) : ImportNotifier {
    private val appContext = context.applicationContext

    override fun onImportFinished(summary: ImportSummary) {
        val text = importNotificationText(summary) ?: return
        SabuNotifications.show(
            appContext,
            id = SabuNotifications.ID_IMPORT_RESULT,
            channelId = SabuNotifications.CHANNEL_IMPORT,
            title = text.title,
            body = text.body,
        )
    }
}
