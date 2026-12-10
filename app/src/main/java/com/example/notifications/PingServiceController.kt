package com.example.notifications

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.content.ContextCompat

object PingServiceController {

    fun startLiveService(context: Context) {
        val appCtx = context.applicationContext
        val helper = PingNotificationHelper(appCtx)
        if (!helper.hasNotificationPermission()) {
            // Even without notification permission, still register periodic WorkManager sync
            PingSyncScheduler.ensurePeriodicSync(appCtx)
            return
        }
        val intent = Intent(appCtx, PingMessageService::class.java)
        runCatching {
            ContextCompat.startForegroundService(appCtx, intent)
        }
        PingSyncScheduler.ensurePeriodicSync(appCtx)
    }

    fun stopLiveService(context: Context) {
        val appCtx = context.applicationContext
        runCatching {
            appCtx.stopService(Intent(appCtx, PingMessageService::class.java))
        }
        PingSyncScheduler.cancelAll(appCtx)
    }

    fun isBatteryUnrestricted(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun openBatteryOptimizationSettings(context: Context) {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        } else {
            Intent(Settings.ACTION_SETTINGS)
        }.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
