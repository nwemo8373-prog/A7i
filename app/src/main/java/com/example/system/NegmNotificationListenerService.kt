package com.example.system

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.model.NotificationDigest

class NegmNotificationListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        super.onListenerConnected()
        instance = this
    }

    override fun onListenerDisconnected() {
        if (instance === this) instance = null
        super.onListenerDisconnected()
    }

    fun readRecentNotifications(limit: Int = 8): List<NotificationDigest> {
        val active = runCatching { activeNotifications }.getOrNull() ?: return emptyList()
        return active
            .asSequence()
            .filter { !it.isOngoing }
            .filter { sbn ->
                val pkg = sbn.packageName.orEmpty()
                pkg != packageName && !NegmAccessibilityService.isSensitivePackage(pkg)
            }
            .sortedByDescending { it.postTime }
            .mapNotNull { sbn: StatusBarNotification ->
                val extras = sbn.notification?.extras ?: return@mapNotNull null
                val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty().trim()
                val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty().trim()
                if (title.isBlank() && text.isBlank()) return@mapNotNull null
                // Hide OTP / verification code notifications to protect user security.
                val combined = "$title $text".lowercase()
                if (combined.contains("otp") || combined.contains("verification code") || combined.contains("كود التحقق")) {
                    return@mapNotNull null
                }
                NotificationDigest(
                    packageName = sbn.packageName.orEmpty(),
                    title = title,
                    text = text,
                    postTime = sbn.postTime,
                )
            }
            .take(limit)
            .toList()
    }

    companion object {
        @Volatile
        var instance: NegmNotificationListenerService? = null
            private set

        fun isConnected(): Boolean = instance != null
    }
}
