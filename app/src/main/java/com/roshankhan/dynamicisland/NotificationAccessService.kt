package com.roshankhan.dynamicisland

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotificationAccessService : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = extras.getCharSequence("android.text")?.toString().orEmpty()
        val text = listOf(title, body).filter { it.isNotBlank() }.joinToString(" · ")
        if (text.isNotBlank()) { latestText = text; IslandService.updateNotification(text) }
    }
    override fun onNotificationRemoved(sbn: StatusBarNotification) { latestText = ""; IslandService.updateNotification("") }
    companion object {
        @Volatile var latestText: String = ""
            private set
    }
}
