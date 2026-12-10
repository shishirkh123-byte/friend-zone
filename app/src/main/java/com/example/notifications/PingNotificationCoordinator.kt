package com.example.notifications

import android.content.Context
import com.example.data.FirestoreChatDoc
import com.example.model.AudioSyncState
import com.example.model.VideoSyncState
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot

object PingNotificationCoordinator {

    private const val PREFS_NAME = "pinghandle_notif_state"
    private const val KEY_UID = "uid"
    private const val KEY_HAS_BASELINE = "has_baseline"
    private const val KEY_LAST_SYNC_MS = "last_sync_ms"
    private const val KEY_SIG_PREFIX = "sig_"

    @Volatile
    var isAppInForeground: Boolean = false
        private set

    @Volatile
    var activeChatPeerUid: String? = null
        private set

    fun setForegroundState(inForeground: Boolean, activePeerUid: String?) {
        isAppInForeground = inForeground
        activeChatPeerUid = activePeerUid
    }

    fun updateActiveChatPeer(activePeerUid: String?) {
        activeChatPeerUid = activePeerUid
    }

    fun clearForSignOut(context: Context) {
        synchronized(this) {
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
    }

    fun extractChatsFromDocs(docs: List<DocumentSnapshot>): List<FirestoreChatDoc> {
        return docs.map { doc ->
            val memberUidsRaw = doc.get("memberUids") as? List<*>
            val memberUids = memberUidsRaw?.mapNotNull { it as? String } ?: emptyList()
            val handlesRaw = doc.get("memberHandles") as? Map<*, *>
            val memberHandles = handlesRaw?.entries
                ?.mapNotNull { (k, v) ->
                    val ks = k as? String
                    val vs = v as? String
                    if (ks != null && vs != null) ks to vs else null
                }
                ?.toMap()
                ?: emptyMap()
            val audioSyncRaw = doc.get("audioSync") as? Map<*, *>
            val audioServerTs = doc.getTimestamp(
                "audioSync.serverUpdatedAt",
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.toDate()?.time
            val audioSync = audioSyncRaw?.let { map ->
                val mapServerTs = (map["serverUpdatedAt"] as? Timestamp)?.toDate()?.time
                AudioSyncState(
                    trackId = (map["trackId"] as? String).orEmpty(),
                    trackTitle = (map["trackTitle"] as? String).orEmpty(),
                    audioUrl = (map["audioUrl"] as? String).orEmpty(),
                    mediaId = (map["mediaId"] as? String).orEmpty(),
                    fileName = (map["fileName"] as? String).orEmpty(),
                    byteSize = (map["byteSize"] as? Number)?.toLong() ?: 0L,
                    durationSec = (map["durationSec"] as? Number)?.toDouble() ?: 0.0,
                    isPlaying = (map["isPlaying"] as? Boolean) ?: false,
                    currentTimeSec = (map["currentTime"] as? Number)?.toDouble() ?: 0.0,
                    updatedAtMs = (map["updatedAt"] as? Number)?.toLong() ?: 0L,
                    serverUpdatedAtMs = audioServerTs ?: mapServerTs ?: 0L,
                    controlledBy = (map["controlledBy"] as? String).orEmpty(),
                    sharedBy = (map["sharedBy"] as? String).orEmpty()
                ).takeIf { it.hasActiveTrack }
            }

            val videoSyncRaw = doc.get("videoSync") as? Map<*, *>
            val videoServerTs = doc.getTimestamp(
                "videoSync.serverUpdatedAt",
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )?.toDate()?.time
            val videoSync = videoSyncRaw?.let { map ->
                val mapServerTs = (map["serverUpdatedAt"] as? Timestamp)?.toDate()?.time
                VideoSyncState(
                    videoId = (map["videoId"] as? String).orEmpty(),
                    videoUrl = (map["videoUrl"] as? String).orEmpty(),
                    videoTitle = (map["videoTitle"] as? String).orEmpty(),
                    durationSec = (map["durationSec"] as? Number)?.toDouble() ?: 0.0,
                    isPlaying = (map["isPlaying"] as? Boolean) ?: false,
                    currentTimeSec = (map["currentTime"] as? Number)?.toDouble() ?: 0.0,
                    updatedAtMs = (map["updatedAt"] as? Number)?.toLong() ?: 0L,
                    serverUpdatedAtMs = videoServerTs ?: mapServerTs ?: 0L,
                    controlledBy = (map["controlledBy"] as? String).orEmpty(),
                    sharedBy = (map["sharedBy"] as? String).orEmpty()
                ).takeIf { it.hasActiveVideo }
            }

            FirestoreChatDoc(
                id = doc.id,
                memberUids = memberUids,
                memberHandles = memberHandles,
                lastMessage = doc.getString("lastMessage").orEmpty(),
                lastMessageType = doc.getString("lastMessageType").orEmpty().ifBlank { "none" },
                lastSenderUid = doc.getString("lastSenderUid").orEmpty(),
                audioSync = audioSync,
                videoSync = videoSync,
                createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
                updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            )
        }
    }

    fun processChats(
        context: Context,
        myUid: String,
        chats: List<FirestoreChatDoc>,
        onForegroundNotificationFired: ((isPing: Boolean) -> Unit)? = null
    ) {
        synchronized(this) {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val storedUid = prefs.getString(KEY_UID, null)
            if (storedUid != myUid) {
                prefs.edit().clear().putString(KEY_UID, myUid).apply()
            }

            val hasBaseline = prefs.getBoolean(KEY_HAS_BASELINE, false)
            val lastSyncMs = prefs.getLong(KEY_LAST_SYNC_MS, 0L)
            val now = System.currentTimeMillis()
            val editor = prefs.edit()
            editor.putString(KEY_UID, myUid)

            if (!hasBaseline) {
                chats.forEach { chat ->
                    editor.putString(KEY_SIG_PREFIX + chat.id, buildChatSignature(chat))
                }
                editor.putBoolean(KEY_HAS_BASELINE, true)
                editor.putLong(KEY_LAST_SYNC_MS, now)
                editor.apply()
                return
            }

            val helper = PingNotificationHelper(appCtx)
            val currentlyViewedPeerUid = if (isAppInForeground) activeChatPeerUid else null
            var maxObservedTs = lastSyncMs

            chats.forEach { chat ->
                val signature = buildChatSignature(chat)
                val tsSignature = "${chat.updatedAt?.seconds ?: 0}:${chat.updatedAt?.nanoseconds ?: 0}"
                val sigKey = KEY_SIG_PREFIX + chat.id
                val tsKey = "ts_" + chat.id
                val prevSignature = prefs.getString(sigKey, null)
                val prevTsSignature = prefs.getString(tsKey, null)
                editor.putString(sigKey, signature)
                editor.putString(tsKey, tsSignature)

                val msgTimeMs = chat.updatedAt?.toDate()?.time ?: now
                if (msgTimeMs > maxObservedTs) {
                    maxObservedTs = msgTimeMs
                }

                if (prevSignature == signature) return@forEach
                if (prevSignature != null && prevTsSignature == tsSignature) return@forEach
                if (chat.lastMessage.isBlank() || chat.lastSenderUid.isBlank()) return@forEach
                if (chat.lastSenderUid == myUid) return@forEach
                if (prevSignature == null && lastSyncMs > 0L && msgTimeMs < (lastSyncMs - 5_000L)) {
                    return@forEach
                }

                val peerUid = chat.memberUids.firstOrNull { it != myUid } ?: chat.lastSenderUid
                if (currentlyViewedPeerUid == peerUid) return@forEach

                val senderHandle = chat.memberHandles[peerUid]?.takeIf { it.isNotBlank() } ?: "Friend"
                val isPing = chat.lastMessageType == "ping"

                helper.showIncomingNotification(
                    peerUid = peerUid,
                    peerHandle = senderHandle,
                    messageText = chat.lastMessage,
                    isPing = isPing
                )

                if (isAppInForeground) {
                    onForegroundNotificationFired?.invoke(isPing)
                }
            }

            editor.putLong(KEY_LAST_SYNC_MS, maxOf(maxObservedTs, now))
            editor.apply()
        }
    }

    private fun buildChatSignature(chat: FirestoreChatDoc): String =
        "${chat.lastSenderUid}|${chat.lastMessageType}|${chat.lastMessage}|${chat.updatedAt?.seconds ?: 0}|${chat.updatedAt?.nanoseconds ?: 0}"
}
