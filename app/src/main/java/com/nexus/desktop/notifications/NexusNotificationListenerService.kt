package com.nexus.desktop.notifications

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.nexus.desktop.common.DesktopNotification
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

object SystemNotificationBridge {
    private val _mirroredNotifications = MutableStateFlow<List<DesktopNotification>>(emptyList())
    val mirroredNotifications: StateFlow<List<DesktopNotification>> = _mirroredNotifications.asStateFlow()

    fun updateMirrored(list: List<DesktopNotification>) {
        _mirroredNotifications.value = list
    }

    fun isListenerEnabled(context: Context): Boolean {
        val flat = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners") ?: return false
        val cn = ComponentName(context, NexusNotificationListenerService::class.java).flattenToString()
        return flat.split(":").any { it == cn }
    }

    fun openListenerPermissionSettings(context: Context) {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}

class NexusNotificationListenerService : NotificationListenerService() {
    override fun onListenerConnected() {
        refreshActive()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshActive()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshActive()
    }

    private fun refreshActive() {
        val list = runCatching {
            activeNotifications.orEmpty().take(15).map { sbn ->
                val extras = sbn.notification.extras
                val title = extras.getCharSequence("android.title")?.toString().orEmpty()
                val text = extras.getCharSequence("android.text")?.toString().orEmpty()
                DesktopNotification(
                    id = sbn.key ?: UUID.randomUUID().toString(),
                    title = title.ifBlank { sbn.packageName },
                    message = text.ifBlank { "Notification from ${sbn.packageName}" },
                    source = sbn.packageName,
                    timestampMillis = sbn.postTime,
                    isSystemMirrored = true
                )
            }
        }.getOrDefault(emptyList())
        SystemNotificationBridge.updateMirrored(list)
    }
}
