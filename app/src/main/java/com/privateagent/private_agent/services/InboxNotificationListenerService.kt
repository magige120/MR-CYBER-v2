package com.privateagent.private_agent.services

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.privateagent.private_agent.data.model.InboxNotificationItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class InboxNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
    }

    override fun onListenerDisconnected() {
        _isConnected.value = false
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val pkg = sbn.packageName.orEmpty()
        val tracked = pkg in TRACKED_PACKAGES || pkg.contains("mail", true) || pkg.contains("sms", true)
        if (!tracked) return

        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val appName = when {
            pkg.contains("gm") -> "Gmail"
            pkg.contains("outlook") -> "Outlook"
            pkg.contains("yahoo") -> "Yahoo Mail"
            pkg.contains("whatsapp") -> "WhatsApp"
            pkg.contains("telegram") -> "Telegram"
            pkg.contains("messaging") || pkg.contains("mms") -> "Messages"
            else -> pkg.substringAfterLast('.')
        }

        val item = InboxNotificationItem(
            id = UUID.randomUUID().toString(),
            appName = appName,
            packageName = pkg,
            sender = title.ifBlank { "Unknown" },
            content = text,
            timestampMs = sbn.postTime
        )
        _items.value = (listOf(item) + _items.value).take(40)
    }

    companion object {
        private val TRACKED_PACKAGES = setOf(
            "com.google.android.gm",
            "com.microsoft.office.outlook",
            "com.yahoo.mobile.client.android.mail",
            "com.google.android.apps.messaging",
            "com.samsung.android.messaging",
            "com.whatsapp",
            "org.telegram.messenger"
        )

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _items = MutableStateFlow<List<InboxNotificationItem>>(emptyList())
        val items: StateFlow<List<InboxNotificationItem>> = _items.asStateFlow()

        fun clearItems() {
            _items.value = emptyList()
        }
    }
}
