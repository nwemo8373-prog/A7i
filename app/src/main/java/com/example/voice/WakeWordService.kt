package com.example.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.AssistantOverlayActivity
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Foreground Service keeping local WakeWordEngine active under Android's microphone FGS rules.
 * Displays an unambiguous ongoing notification with a one-tap Stop button.
 */
class WakeWordService : Service() {

    private var wakeWordEngine: WakeWordEngine? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
        wakeWordEngine = WakeWordEngine(this) { trailingCommand ->
            _wakeEvents.tryEmit(trailingCommand)
            val overlayIntent = Intent(this, AssistantOverlayActivity::class.java).apply {
                action = ACTION_WAKE_TRIGGERED
                putExtra(EXTRA_TRAILING_COMMAND, trailingCommand)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            runCatching { startActivity(overlayIntent) }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForegroundService()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                wakeWordEngine?.pauseForActiveCommand()
                return START_STICKY
            }
            ACTION_RESUME -> {
                wakeWordEngine?.resumeAfterCommand()
                return START_STICKY
            }
            else -> {
                val locale = intent?.getStringExtra(EXTRA_LOCALE) ?: "ar-EG"
                val notification = buildNotification()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    startForeground(
                        NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
                    )
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
                _isServiceRunning.value = true
                _serviceStatus.value = "نشط في الخلفية (ميكروفون مرئي)"
                wakeWordEngine?.start(locale)
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        wakeWordEngine?.stop()
        _isServiceRunning.value = false
        _serviceStatus.value = "متوقف"
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopForegroundService() {
        wakeWordEngine?.stop()
        _isServiceRunning.value = false
        _serviceStatus.value = "متوقف"
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.wake_service_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.wake_service_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, WakeWordService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(getString(R.string.wake_service_notif_title))
            .setContentText(getString(R.string.wake_service_notif_text))
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openPending)
            .addAction(
                android.R.drawable.ic_media_pause,
                getString(R.string.wake_service_action_stop),
                stopPending,
            )
            .build()
    }

    companion object {
        const val CHANNEL_ID = "negm_wake_word_channel"
        const val NOTIFICATION_ID = 7007
        const val ACTION_START = "com.example.wake.START"
        const val ACTION_STOP = "com.example.wake.STOP"
        const val ACTION_PAUSE = "com.example.wake.PAUSE"
        const val ACTION_RESUME = "com.example.wake.RESUME"
        const val ACTION_WAKE_TRIGGERED = "com.example.wake.TRIGGERED"
        const val EXTRA_LOCALE = "extra_locale"
        const val EXTRA_TRAILING_COMMAND = "extra_trailing_command"

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        private val _serviceStatus = MutableStateFlow("متوقف")
        val serviceStatus: StateFlow<String> = _serviceStatus.asStateFlow()

        private val _wakeEvents = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)
        val wakeEvents: kotlinx.coroutines.flow.SharedFlow<String> = _wakeEvents

        fun start(context: Context, localeTag: String = "ar-EG") {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_LOCALE, localeTag)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching { context.startService(intent) }
        }

        fun pause(context: Context) {
            if (!_isServiceRunning.value) return
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_PAUSE
            }
            runCatching { context.startService(intent) }
        }

        fun resume(context: Context) {
            if (!_isServiceRunning.value) return
            val intent = Intent(context, WakeWordService::class.java).apply {
                action = ACTION_RESUME
            }
            runCatching { context.startService(intent) }
        }
    }
}
