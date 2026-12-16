package com.quangln.tv.core.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder

/**
 * Keeps audio-only playback active cleanly in the background on Mobile when the screen is off.
 */
class PlaybackKeepAliveService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        val channelName = intent?.getStringExtra(EXTRA_CHANNEL_NAME).orEmpty().ifBlank { "QUANGLN TV" }
        ensureNotificationChannel()
        val notification = buildNotification(channelName)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(NOTIF_ID, notification)
        }
        return START_STICKY
    }

    private fun ensureNotificationChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val ch = NotificationChannel(
                CHANNEL_ID,
                "Phát âm thanh nền QUANGLN TV",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Giữ kênh radio/thời sự phát liên tục khi tắt màn hình"
                setShowBadge(false)
            }
            nm.createNotificationChannel(ch)
        }
    }

    private fun buildNotification(channelName: String): Notification {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(this, 0, it, pendingFlags)
        }
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, PlaybackKeepAliveService::class.java).apply { action = ACTION_STOP },
            pendingFlags
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Đang nghe nền: $channelName")
            .setContentText("QUANGLN TV • Chạm để quay lại ứng dụng")
            .setOngoing(true)
            .apply {
                if (contentIntent != null) setContentIntent(contentIntent)
                addAction(
                    Notification.Action.Builder(
                        Icon.createWithResource(this@PlaybackKeepAliveService, android.R.drawable.ic_media_pause),
                        "Tắt nền",
                        stopIntent
                    ).build()
                )
            }
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "quangln_audio_playback"
        private const val NOTIF_ID = 3091
        private const val ACTION_START = "com.quangln.tv.action.START_BG_AUDIO"
        private const val ACTION_STOP = "com.quangln.tv.action.STOP_BG_AUDIO"
        private const val EXTRA_CHANNEL_NAME = "extra_channel_name"

        fun start(context: Context, channelName: String) {
            runCatching {
                val intent = Intent(context, PlaybackKeepAliveService::class.java).apply {
                    action = ACTION_START
                    putExtra(EXTRA_CHANNEL_NAME, channelName)
                }
                context.startForegroundService(intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, PlaybackKeepAliveService::class.java))
            }
        }
    }
}
