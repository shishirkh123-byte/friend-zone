package com.example.notifications

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class PingNotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_MESSAGES = "pinghandle_messages"
        const val CHANNEL_SONAR_PINGS = "pinghandle_sonar_pings"
        const val CHANNEL_LIVE_SERVICE = "pinghandle_live_service"
        const val CHANNEL_APP_UPDATES = "pinghandle_app_updates"
        const val SERVICE_NOTIFICATION_ID = 41001
        const val UPDATE_NOTIFICATION_ID = 42001
        const val EXTRA_PEER_UID = "extra_peer_uid"
        const val EXTRA_PEER_HANDLE = "extra_peer_handle"
        const val EXTRA_OPEN_APP_UPDATE = "extra_open_app_update"
    }

    init {
        ensureChannels()
    }

    fun hasNotificationPermission(): Boolean {
        val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            systemEnabled && ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            systemEnabled
        }
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val msgChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Direct Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Incoming messages from connected @handles"
            enableVibration(true)
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            vibrationPattern = longArrayOf(0, 180, 90, 180)
            setSound(soundUri, audioAttrs)
        }

        val pingChannel = NotificationChannel(
            CHANNEL_SONAR_PINGS,
            "Sonar Pings",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Urgent Sonar Pings from connected @handles"
            enableVibration(true)
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            vibrationPattern = longArrayOf(0, 220, 100, 220, 100, 320)
            setSound(soundUri, audioAttrs)
        }

        val serviceChannel = NotificationChannel(
            CHANNEL_LIVE_SERVICE,
            "Live Connection Status",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Keeps PingHandle ready for instant notifications when screen is off"
            setShowBadge(false)
            enableVibration(false)
            enableLights(false)
            setSound(null, null)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }

        val updateChannel = NotificationChannel(
            CHANNEL_APP_UPDATES,
            "App Updates",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when a new PingHandle release is ready to download in-app"
            enableVibration(true)
            enableLights(true)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            vibrationPattern = longArrayOf(0, 160, 80, 160)
            setSound(soundUri, audioAttrs)
        }

        manager.createNotificationChannel(msgChannel)
        manager.createNotificationChannel(pingChannel)
        manager.createNotificationChannel(serviceChannel)
        manager.createNotificationChannel(updateChannel)
    }

    fun buildLiveServiceNotification(): Notification {
        ensureChannels()
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            SERVICE_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_LIVE_SERVICE)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle("PingHandle Live")
            .setContentText("Ready for instant messages & Pings")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setOngoing(true)
            .setSilent(true)
            .setLocalOnly(true)
            .setShowWhen(false)
            .setContentIntent(pendingIntent)
            .build()
    }

    fun showIncomingNotification(
        peerUid: String,
        peerHandle: String,
        messageText: String,
        isPing: Boolean
    ) {
        if (!hasNotificationPermission()) return
        ensureChannels()

        val channelId = if (isPing) CHANNEL_SONAR_PINGS else CHANNEL_MESSAGES
        val cleanHandle = peerHandle.trim().removePrefix("@").ifBlank { "Friend" }
        val title = if (isPing) "Sonar Ping from @$cleanHandle" else "@$cleanHandle"

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_PEER_UID, peerUid)
            putExtra(EXTRA_PEER_HANDLE, cleanHandle)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            peerUid.hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(messageText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(messageText))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setDefaults(NotificationCompat.DEFAULT_LIGHTS or NotificationCompat.DEFAULT_SOUND)

        if (isPing) {
            builder.setVibrate(longArrayOf(0, 220, 100, 220, 100, 320))
        } else {
            builder.setVibrate(longArrayOf(0, 180, 90, 180))
        }

        runCatching {
            NotificationManagerCompat.from(context).notify(peerUid.hashCode(), builder.build())
        }
    }

    fun showAppUpdateNotification(
        versionName: String,
        releaseNotes: String,
        title: String = "PingHandle v$versionName Update Available"
    ) {
        if (!hasNotificationPermission()) return
        ensureChannels()

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_APP_UPDATE, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            UPDATE_NOTIFICATION_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_APP_UPDATES)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(releaseNotes)
            .setStyle(NotificationCompat.BigTextStyle().bigText(releaseNotes))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setDefaults(NotificationCompat.DEFAULT_LIGHTS or NotificationCompat.DEFAULT_SOUND)
            .setVibrate(longArrayOf(0, 160, 80, 160))

        runCatching {
            NotificationManagerCompat.from(context).notify(UPDATE_NOTIFICATION_ID, builder.build())
        }
    }

    fun cancelAppUpdateNotification() {
        runCatching {
            NotificationManagerCompat.from(context).cancel(UPDATE_NOTIFICATION_ID)
        }
    }

    fun cancelNotificationForPeer(peerUid: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(peerUid.hashCode())
        }
    }
}
