package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.update.AppUpdateScheduler
import com.google.firebase.auth.FirebaseAuth

class PingBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        // Always keep background app update checks active on every device, even before sign-in
        AppUpdateScheduler.ensurePeriodicUpdateCheck(context)
        AppUpdateScheduler.enqueueImmediateUpdateCheck(context)

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        if (uid.isBlank()) return

        PingSyncScheduler.ensurePeriodicSync(context)
        PingSyncScheduler.enqueueImmediateCheck(context)

        // Start foreground service on boot only when explicitly exempted from battery optimizations
        if (PingServiceController.isBatteryUnrestricted(context)) {
            PingServiceController.startLiveService(context)
        }
    }
}
