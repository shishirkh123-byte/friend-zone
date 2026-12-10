package com.example.notifications

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import com.example.R
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges

class PingMessageService : Service() {

    private var chatListener: ListenerRegistration? = null
    private var activeListeningUid: String? = null
    private var authStateListener: FirebaseAuth.AuthStateListener? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundCompat()
        attachAuthListener()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForegroundCompat()
        ensureChatListener(FirebaseAuth.getInstance().currentUser?.uid)
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Ensure background periodic + immediate sync keeps running if OEM kills service on swipe-away
        PingSyncScheduler.ensurePeriodicSync(applicationContext)
        PingSyncScheduler.enqueueImmediateCheck(applicationContext)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        chatListener?.remove()
        chatListener = null
        activeListeningUid = null
        authStateListener?.let { FirebaseAuth.getInstance().removeAuthStateListener(it) }
        authStateListener = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundCompat() {
        val helper = PingNotificationHelper(applicationContext)
        val notification = helper.buildLiveServiceNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(
                this,
                PingNotificationHelper.SERVICE_NOTIFICATION_ID,
                notification,
                fgsType
            )
        }
    }

    private fun attachAuthListener() {
        val auth = FirebaseAuth.getInstance()
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val uid = firebaseAuth.currentUser?.uid
            if (uid == null) {
                chatListener?.remove()
                chatListener = null
                activeListeningUid = null
                stopSelf()
            } else {
                ensureChatListener(uid)
            }
        }
        authStateListener = listener
        auth.addAuthStateListener(listener)
        ensureChatListener(auth.currentUser?.uid)
    }

    private fun ensureChatListener(uid: String?) {
        if (uid.isNullOrBlank()) {
            chatListener?.remove()
            chatListener = null
            activeListeningUid = null
            return
        }
        if (activeListeningUid == uid && chatListener != null) return

        chatListener?.remove()
        activeListeningUid = uid

        val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
        chatListener = db.collection("chats")
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshots, error ->
                if (error != null || snapshots == null) return@addSnapshotListener
                val chats = PingNotificationCoordinator.extractChatsFromDocs(snapshots.documents)
                PingNotificationCoordinator.processChats(
                    context = applicationContext,
                    myUid = uid,
                    chats = chats
                )
            }
    }
}
