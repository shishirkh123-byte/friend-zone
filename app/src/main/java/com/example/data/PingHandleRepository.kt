package com.example.data

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.model.AppLanguage
import com.example.model.AudioSyncState
import com.example.model.AuthUser
import com.example.model.ChatMessage
import com.example.model.DirectoryUser
import com.example.model.NicknameAvailability
import com.example.model.PingTheme
import com.example.model.ReplyDraft
import com.example.model.StoryRoom
import com.example.model.UserAccount
import com.example.model.VideoSyncState
import com.example.notifications.PingNotificationCoordinator
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class PingHandleRepository(
    context: Context,
    private val prefs: UserPreferencesDataStore,
    private val avatarStorage: AvatarStorage
) {
    companion object {
        const val PRESENCE_FRESHNESS_WINDOW_MS = 75_000L
        private const val ROOM_CODE_CHARS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

        fun computeIsOnline(
            showOnline: Boolean,
            presenceActive: Boolean?,
            lastActiveAtMs: Long?,
            calibratedNowMs: Long,
            freshnessWindowMs: Long = PRESENCE_FRESHNESS_WINDOW_MS
        ): Boolean {
            if (!showOnline) return false
            if (presenceActive != true) return false
            val lastMs = lastActiveAtMs ?: return false
            return (calibratedNowMs - lastMs) <= freshnessWindowMs
        }
    }

    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.getString(R.string.firestore_database_id)
    )

    // In-memory sets eliminate redundant network get() round-trips on every send/openChat
    private val knownExistingChatIds = ConcurrentHashMap.newKeySet<String>()
    private val knownContactKeys = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var serverClockOffsetMs: Long = 0L

    @Volatile
    private var bestCalibratedRttMs: Long = Long.MAX_VALUE

    val prefsFlow: Flow<UserPrefsSnapshot> = prefs.prefsFlow

    fun sortedChatId(uid1: String, uid2: String): String =
        listOf(uid1, uid2).sorted().joinToString("_")

    fun getCalibratedNowMs(): Long = System.currentTimeMillis() + serverClockOffsetMs

    fun clearSessionCaches() {
        knownExistingChatIds.clear()
        knownContactKeys.clear()
    }

    suspend fun calibrateServerClock(uid: String) {
        if (uid.isBlank()) return
        runCatching {
            val userRef = db.collection("users").document(uid)
            val snapBefore = userRef.get().await()
            if (!snapBefore.exists()) return@runCatching
            // Take 2 quick samples and pick the lowest RTT sample for Cristian's midpoint precision
            repeat(2) {
                val tStart = System.currentTimeMillis()
                userRef.update("updatedAt", FieldValue.serverTimestamp()).await()
                val snap = userRef.get(Source.SERVER).await()
                val tEnd = System.currentTimeMillis()
                val rtt = (tEnd - tStart).coerceAtLeast(1L)
                val serverMs = snap.getTimestamp("updatedAt")?.toDate()?.time ?: return@repeat
                val midpoint = tStart + (rtt / 2L)
                val offset = serverMs - midpoint
                if (rtt <= bestCalibratedRttMs || bestCalibratedRttMs == Long.MAX_VALUE) {
                    bestCalibratedRttMs = rtt
                    serverClockOffsetMs = offset
                }
            }
        }
    }

    suspend fun ensureUserDocument(authUser: AuthUser): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "users/${authUser.uid}"
    ) {
        val docRef = db.collection("users").document(authUser.uid)
        val snap = docRef.get().await()
        if (!snap.exists()) {
            val payload = hashMapOf<String, Any?>(
                "uid" to authUser.uid,
                "handle" to null,
                "handleLower" to null,
                "displayName" to authUser.displayName.trim().take(60).ifEmpty { "PingUser" },
                "statusVibe" to "Available to ping",
                "discoverable" to true,
                "showOnline" to true,
                "presenceActive" to true,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "photoUrl" to authUser.photoUrl.orEmpty().take(500),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
        } else {
            val updates = mutableMapOf<String, Any>(
                "presenceActive" to true,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val existingPhoto = snap.getString("photoUrl").orEmpty()
            val googlePhoto = authUser.photoUrl.orEmpty().take(500)
            if (existingPhoto.isBlank() && googlePhoto.isNotBlank()) {
                updates["photoUrl"] = googlePhoto
            }
            docRef.update(updates).await()
        }
    }

    suspend fun setPresenceActive(uid: String, active: Boolean) {
        if (uid.isBlank()) return
        runCatching {
            val docRef = db.collection("users").document(uid)
            docRef.update(
                mapOf(
                    "presenceActive" to active,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    fun observeOwnUserDoc(uid: String): Flow<FirestoreUserDoc?> = callbackFlow {
        val reg = db.collection("users").document(uid)
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
                if (error != null) {
                    FirestoreErrorHandler.handleFirestoreError(
                        error = error,
                        operationType = FirestoreOperationType.GET,
                        path = "users/$uid"
                    )
                    close(error)
                    return@addSnapshotListener
                }
                val doc = snapshot?.takeIf { it.exists() }?.toObject(FirestoreUserDoc::class.java)
                trySend(doc)
            }
        awaitClose { reg.remove() }
    }

    fun observeUsersByUids(uids: Set<String>): Flow<Map<String, FirestoreUserDoc>> = callbackFlow {
        val cleanUids = uids.filter { it.isNotBlank() }.distinct().take(40)
        if (cleanUids.isEmpty()) {
            trySend(emptyMap())
            awaitClose { }
            return@callbackFlow
        }
        val stateMap = ConcurrentHashMap<String, FirestoreUserDoc>()
        val registrations = cleanUids.map { targetUid ->
            db.collection("users").document(targetUid)
                .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshot, error ->
                    if (error != null) {
                        if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            stateMap.remove(targetUid)
                            trySend(stateMap.toMap())
                        }
                        return@addSnapshotListener
                    }
                    val doc = snapshot?.takeIf { it.exists() }?.toObject(FirestoreUserDoc::class.java)
                    if (doc != null) {
                        stateMap[targetUid] = doc
                    } else {
                        stateMap.remove(targetUid)
                    }
                    trySend(stateMap.toMap())
                }
        }
        awaitClose {
            registrations.forEach { it.remove() }
        }
    }

    fun observeContacts(uid: String): Flow<List<FirestoreContactDoc>> = callbackFlow {
        val reg = db.collection("users").document(uid).collection("contacts")
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshots, error ->
                if (error != null) {
                    FirestoreErrorHandler.handleFirestoreError(
                        error = error,
                        operationType = FirestoreOperationType.LIST,
                        path = "users/$uid/contacts"
                    )
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshots?.documents
                    ?.mapNotNull { it.toObject(FirestoreContactDoc::class.java) }
                    ?: emptyList()
                list.forEach { contact ->
                    if (contact.peerUid.isNotBlank()) {
                        knownContactKeys.add("$uid:${contact.peerUid}")
                    }
                }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeUserChats(uid: String): Flow<List<FirestoreChatDoc>> = callbackFlow {
        val reg = db.collection("chats")
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshots, error ->
                if (error != null) {
                    FirestoreErrorHandler.handleFirestoreError(
                        error = error,
                        operationType = FirestoreOperationType.LIST,
                        path = "chats"
                    )
                    close(error)
                    return@addSnapshotListener
                }
                val list = PingNotificationCoordinator.extractChatsFromDocs(snapshots?.documents ?: emptyList())
                list.forEach { knownExistingChatIds.add(it.id) }
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeChatMessages(chatId: String, currentUid: String): Flow<List<ChatMessage>> = callbackFlow {
        val reg = db.collection("chats").document(chatId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshots, error ->
                if (error != null) {
                    FirestoreErrorHandler.handleFirestoreError(
                        error = error,
                        operationType = FirestoreOperationType.LIST,
                        path = "chats/$chatId/messages"
                    )
                    close(error)
                    return@addSnapshotListener
                }
                val messages = snapshots?.documents?.map { doc ->
                    val ts = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    val millis = ts?.toDate()?.time ?: System.currentTimeMillis()
                    val senderUid = doc.getString("senderUid").orEmpty()
                    val rawReactions = doc.get("reactions") as? Map<*, *>
                    val reactionsMap = rawReactions?.entries
                        ?.mapNotNull { (k, v) ->
                            val ks = k as? String
                            val vs = v as? String
                            if (!ks.isNullOrBlank() && !vs.isNullOrBlank()) ks to vs else null
                        }
                        ?.toMap()
                        ?: emptyMap()
                    ChatMessage(
                        id = doc.id,
                        senderUid = senderUid,
                        senderHandle = doc.getString("senderHandle").orEmpty(),
                        isMine = senderUid == currentUid,
                        type = doc.getString("type").orEmpty().ifBlank { "text" },
                        text = doc.getString("text").orEmpty(),
                        timeLabel = formatTime(millis),
                        timestamp = millis,
                        mediaId = doc.getString("mediaId"),
                        mediaFileName = doc.getString("mediaFileName"),
                        mediaByteSize = doc.getLong("mediaByteSize") ?: 0L,
                        mediaMimeType = doc.getString("mediaMimeType"),
                        mediaWidth = (doc.getLong("mediaWidth") ?: 0L).toInt(),
                        mediaHeight = (mapWidthOrHeight(doc.getLong("mediaHeight"))),
                        replyToId = doc.getString("replyToId"),
                        replyToHandle = doc.getString("replyToHandle"),
                        replyToText = doc.getString("replyToText"),
                        reactions = reactionsMap,
                        edited = doc.getBoolean("edited") == true
                    )
                } ?: emptyList()
                trySend(messages)
            }
        awaitClose { reg.remove() }
    }

    private fun mapWidthOrHeight(value: Long?): Int = (value ?: 0L).toInt().coerceAtLeast(0)

    suspend fun checkNicknameAvailabilityOnline(
        rawInput: String,
        ownUid: String?
    ): NicknameAvailability {
        val cleaned = sanitizeNickname(rawInput)
        if (cleaned.isEmpty()) return NicknameAvailability.Empty
        if (cleaned.length < 3) return NicknameAvailability.TooShort

        return try {
            val lower = cleaned.lowercase()
            val handleSnap = db.collection("handles").document(lower).get().await()
            if (!handleSnap.exists() || handleSnap.getString("ownerUid") == ownUid) {
                NicknameAvailability.Available(cleaned)
            } else {
                val base = cleaned.take(13)
                var suggestion = "${base}_01"
                for (i in 1..20) {
                    val candidate = "${base}_${i.toString().padStart(2, '0')}"
                    val candSnap = db.collection("handles").document(candidate.lowercase()).get().await()
                    if (!candSnap.exists()) {
                        suggestion = candidate
                        break
                    }
                }
                NicknameAvailability.Taken(cleaned, suggestion)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val fs = FirestoreErrorHandler.handleFirestoreError(
                error = e,
                operationType = FirestoreOperationType.GET,
                path = "handles/${cleaned.lowercase()}"
            )
            NicknameAvailability.Error(
                FirestoreErrorHandler.userFacingMessage(fs ?: e, "Could not verify nickname.")
            )
        }
    }

    suspend fun claimNickname(
        authUser: AuthUser,
        rawNickname: String,
        pendingAvatarPath: String?
    ): Result<String> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "handles/${rawNickname.lowercase()}"
    ) {
        val cleaned = sanitizeNickname(rawNickname)
        require(cleaned.length >= 3) { "Nickname must be at least 3 characters." }
        val handleLower = cleaned.lowercase()

        ensureUserDocument(authUser).getOrThrow()

        val handleRef = db.collection("handles").document(handleLower)
        val existingHandle = handleRef.get().await()
        if (existingHandle.exists() && existingHandle.getString("ownerUid") != authUser.uid) {
            throw IllegalStateException("@$cleaned is already claimed by another account.")
        }

        val userRef = db.collection("users").document(authUser.uid)
        val batch = db.batch()
        if (!existingHandle.exists()) {
            batch.set(
                handleRef,
                mapOf(
                    "ownerUid" to authUser.uid,
                    "handle" to cleaned,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }
        batch.update(
            userRef,
            mapOf(
                "handle" to cleaned,
                "handleLower" to handleLower,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()

        if (!pendingAvatarPath.isNullOrBlank()) {
            prefs.setLocalAvatarPath(authUser.uid, pendingAvatarPath)
        }
        cleaned
    }

    suspend fun searchExactHandle(
        rawQuery: String,
        excludeUid: String
    ): DirectoryUser? {
        val cleanLower = sanitizeNickname(rawQuery).lowercase()
        if (cleanLower.length < 3) return null
        return try {
            val handleSnap = db.collection("handles").document(cleanLower).get().await()
            if (!handleSnap.exists()) return null
            val ownerUid = handleSnap.getString("ownerUid") ?: return null
            if (ownerUid == excludeUid) return null

            val userSnap = db.collection("users").document(ownerUid).get().await()
            if (!userSnap.exists()) return null
            val userDoc = userSnap.toObject(FirestoreUserDoc::class.java) ?: return null
            if (!userDoc.discoverable || userDoc.handle.isNullOrBlank()) return null
            userDoc.toDirectoryUser()
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            if (e.code != FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                FirestoreErrorHandler.handleFirestoreError(e, FirestoreOperationType.GET, "handles/$cleanLower")
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun fetchUserByUid(uid: String): DirectoryUser? {
        return try {
            val snap = db.collection("users").document(uid).get().await()
            if (!snap.exists()) return null
            snap.toObject(FirestoreUserDoc::class.java)?.toDirectoryUser()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun connectPeerAndEnsureChat(
        authUser: AuthUser,
        ownHandle: String,
        peer: DirectoryUser
    ): Result<String> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "users/${authUser.uid}/contacts/${peer.uid}"
    ) {
        val contactKey = "${authUser.uid}:${peer.uid}"
        if (contactKey !in knownContactKeys) {
            val contactRef = db.collection("users")
                .document(authUser.uid)
                .collection("contacts")
                .document(peer.uid)
            val contactSnap = contactRef.get().await()
            if (!contactSnap.exists()) {
                contactRef.set(
                    mapOf(
                        "peerUid" to peer.uid,
                        "peerHandle" to peer.handle.take(32),
                        "peerDisplayName" to peer.displayName.take(60).ifEmpty { peer.handle },
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            knownContactKeys.add(contactKey)
        }

        val chatId = sortedChatId(authUser.uid, peer.uid)
        ensureChatExists(chatId, authUser.uid, ownHandle, peer.uid, peer.handle)
        chatId
    }

    private suspend fun ensureChatExists(
        chatId: String,
        ownUid: String,
        ownHandle: String,
        peerUid: String,
        peerHandle: String
    ) {
        if (chatId in knownExistingChatIds) return

        val chatRef = db.collection("chats").document(chatId)
        val cachedSnap = runCatching { chatRef.get(Source.CACHE).await() }.getOrNull()
        if (cachedSnap != null && cachedSnap.exists()) {
            knownExistingChatIds.add(chatId)
            return
        }

        val serverSnap = chatRef.get(Source.DEFAULT).await()
        if (!serverSnap.exists()) {
            val sortedUids = listOf(ownUid, peerUid).sorted()
            chatRef.set(
                mapOf(
                    "memberUids" to sortedUids,
                    "memberHandles" to mapOf(
                        ownUid to ownHandle,
                        peerUid to peerHandle
                    ),
                    "lastMessage" to "",
                    "lastMessageType" to "none",
                    "lastSenderUid" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        knownExistingChatIds.add(chatId)
    }

    suspend fun sendMessage(
        authUser: AuthUser,
        ownHandle: String,
        peer: DirectoryUser,
        type: String,
        text: String,
        replyTo: ReplyDraft? = null
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "chats/${sortedChatId(authUser.uid, peer.uid)}/messages"
    ) {
        val chatId = sortedChatId(authUser.uid, peer.uid)
        ensureChatExists(chatId, authUser.uid, ownHandle, peer.uid, peer.handle)

        val sortedUids = listOf(authUser.uid, peer.uid).sorted()
        val cleanText = text.trim().take(1000)
        require(cleanText.isNotEmpty()) { "Message cannot be empty." }
        val normalizedType = when (type) {
            "ping" -> "ping"
            "magic" -> "magic"
            else -> "text"
        }

        val chatRef = db.collection("chats").document(chatId)
        val msgRef = chatRef.collection("messages").document()

        val msgData = hashMapOf<String, Any>(
            "senderUid" to authUser.uid,
            "senderHandle" to ownHandle.take(32),
            "memberUids" to sortedUids,
            "type" to normalizedType,
            "text" to cleanText,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (replyTo != null && replyTo.messageId.isNotBlank()) {
            msgData["replyToId"] = replyTo.messageId.take(128)
            msgData["replyToHandle"] = replyTo.senderHandle.take(32)
            msgData["replyToText"] = replyTo.previewText.take(240)
        }

        val batch = db.batch()
        batch.set(msgRef, msgData)
        batch.update(
            chatRef,
            mapOf(
                "memberHandles" to mapOf(
                    authUser.uid to ownHandle,
                    peer.uid to peer.handle
                ),
                "lastMessage" to cleanText,
                "lastMessageType" to normalizedType,
                "lastSenderUid" to authUser.uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun editChatMessage(
        chatId: String,
        messageId: String,
        newText: String
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "chats/$chatId/messages/$messageId"
    ) {
        val cleanText = newText.trim().take(1000)
        require(cleanText.isNotEmpty()) { "Message cannot be empty." }
        val chatRef = db.collection("chats").document(chatId)
        val msgRef = chatRef.collection("messages").document(messageId)
        msgRef.update(
            mapOf(
                "text" to cleanText,
                "edited" to true,
                "editedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        val latest = chatRef.collection("messages")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
            .documents
            .firstOrNull()
        if (latest?.id == messageId) {
            chatRef.update("lastMessage", cleanText).await()
        }
    }

    suspend fun deleteChatMessage(
        chatId: String,
        messageId: String
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.DELETE,
        path = "chats/$chatId/messages/$messageId"
    ) {
        val chatRef = db.collection("chats").document(chatId)
        chatRef.collection("messages").document(messageId).delete().await()

        val latest = chatRef.collection("messages")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(1)
            .get()
            .await()
            .documents
            .firstOrNull()
        if (latest == null) {
            chatRef.update(
                mapOf(
                    "lastMessage" to "",
                    "lastMessageType" to "none",
                    "lastSenderUid" to ""
                )
            ).await()
        } else {
            val lType = latest.getString("type").orEmpty().ifBlank { "text" }
            val lSender = latest.getString("senderUid").orEmpty()
            val lText = if (lType == "photo") {
                "Original Photo: ${latest.getString("mediaFileName").orEmpty()}".take(900)
            } else {
                latest.getString("text").orEmpty().take(1000)
            }
            chatRef.update(
                mapOf(
                    "lastMessage" to lText,
                    "lastMessageType" to lType,
                    "lastSenderUid" to lSender
                )
            ).await()
        }
    }

    suspend fun toggleMessageReaction(
        authUser: AuthUser,
        peerUid: String,
        messageId: String,
        emoji: String?
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "chats/${sortedChatId(authUser.uid, peerUid)}/messages/$messageId"
    ) {
        val chatId = sortedChatId(authUser.uid, peerUid)
        val msgRef = db.collection("chats").document(chatId)
            .collection("messages").document(messageId)
        val value: Any = if (emoji.isNullOrBlank()) {
            FieldValue.delete()
        } else {
            emoji.take(16)
        }
        msgRef.update("reactions.${authUser.uid}", value).await()
    }

    suspend fun sendPhotoMessage(
        authUser: AuthUser,
        ownHandle: String,
        peer: DirectoryUser,
        staged: StagedLocalMedia,
        mediaTransferStore: MediaTransferStore,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "chats/${sortedChatId(authUser.uid, peer.uid)}/messages"
    ) {
        val chatId = sortedChatId(authUser.uid, peer.uid)
        ensureChatExists(chatId, authUser.uid, ownHandle, peer.uid, peer.handle)

        mediaTransferStore.uploadStagedMedia(
            chatId = chatId,
            uploaderUid = authUser.uid,
            staged = staged,
            onProgress = onProgress
        )

        val sortedUids = listOf(authUser.uid, peer.uid).sorted()
        val chatRef = db.collection("chats").document(chatId)
        val msgRef = chatRef.collection("messages").document()
        val previewLabel = "Original Photo: ${staged.fileName}".take(900)

        val batch = db.batch()
        batch.set(
            msgRef,
            mapOf(
                "senderUid" to authUser.uid,
                "senderHandle" to ownHandle.take(32),
                "memberUids" to sortedUids,
                "type" to "photo",
                "text" to staged.fileName.take(200),
                "mediaId" to staged.mediaId,
                "mediaFileName" to staged.fileName.take(200),
                "mediaByteSize" to staged.byteSize,
                "mediaMimeType" to staged.mimeType.take(100),
                "mediaWidth" to staged.width,
                "mediaHeight" to staged.height,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.update(
            chatRef,
            mapOf(
                "memberHandles" to mapOf(
                    authUser.uid to ownHandle,
                    peer.uid to peer.handle
                ),
                "lastMessage" to previewLabel,
                "lastMessageType" to "photo",
                "lastSenderUid" to authUser.uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()
    }

    suspend fun uploadSharedAudioAndPublish(
        authUser: AuthUser,
        ownHandle: String,
        peer: DirectoryUser,
        staged: StagedLocalMedia,
        mediaTransferStore: MediaTransferStore,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<AudioSyncState> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "chats/${sortedChatId(authUser.uid, peer.uid)}"
    ) {
        val chatId = sortedChatId(authUser.uid, peer.uid)
        ensureChatExists(chatId, authUser.uid, ownHandle, peer.uid, peer.handle)

        mediaTransferStore.uploadStagedMedia(
            chatId = chatId,
            uploaderUid = authUser.uid,
            staged = staged,
            onProgress = onProgress
        )

        val syncState = AudioSyncState(
            trackId = staged.mediaId,
            trackTitle = staged.trackTitle.ifBlank { staged.fileName }.take(200),
            audioUrl = "",
            mediaId = staged.mediaId,
            fileName = staged.fileName.take(200),
            byteSize = staged.byteSize,
            durationSec = staged.durationSec,
            isPlaying = false,
            currentTimeSec = 0.0,
            updatedAtMs = getCalibratedNowMs(),
            controlledBy = ownHandle.take(32),
            sharedBy = ownHandle.take(32)
        )
        publishAudioSync(chatId, syncState)
        syncState
    }

    suspend fun updateChatAudioSync(
        authUser: AuthUser,
        ownHandle: String,
        peer: DirectoryUser,
        syncState: AudioSyncState?
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "chats/${sortedChatId(authUser.uid, peer.uid)}"
    ) {
        val chatId = sortedChatId(authUser.uid, peer.uid)
        ensureChatExists(chatId, authUser.uid, ownHandle, peer.uid, peer.handle)
        publishAudioSync(chatId, syncState)
    }

    private suspend fun publishAudioSync(chatId: String, syncState: AudioSyncState?) {
        val payload = syncState?.let {
            mapOf(
                "trackId" to it.trackId.take(128),
                "trackTitle" to it.trackTitle.take(200),
                "audioUrl" to it.audioUrl.take(2000),
                "mediaId" to it.mediaId.take(128),
                "fileName" to it.fileName.take(200),
                "byteSize" to it.byteSize.coerceAtLeast(0L),
                "durationSec" to (it.durationSec.takeIf { d -> d.isFinite() } ?: 0.0).coerceAtLeast(0.0),
                "isPlaying" to it.isPlaying,
                "currentTime" to (it.currentTimeSec.takeIf { d -> d.isFinite() } ?: 0.0).coerceAtLeast(0.0),
                "updatedAt" to it.updatedAtMs.coerceAtLeast(0L),
                "serverUpdatedAt" to FieldValue.serverTimestamp(),
                "controlledBy" to it.controlledBy.take(32),
                "sharedBy" to it.sharedBy.take(32)
            )
        }
        // Only updates audioSync without modifying outer updatedAt so notification signatures stay intact
        db.collection("chats").document(chatId)
            .update("audioSync", payload)
            .await()
    }

    suspend fun updateChatVideoSync(
        authUser: AuthUser,
        ownHandle: String,
        peer: DirectoryUser,
        videoSync: VideoSyncState?
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "chats/${sortedChatId(authUser.uid, peer.uid)}"
    ) {
        val chatId = sortedChatId(authUser.uid, peer.uid)
        ensureChatExists(chatId, authUser.uid, ownHandle, peer.uid, peer.handle)
        val payload = videoSync?.let {
            mapOf(
                "videoId" to it.videoId.take(16),
                "videoUrl" to it.videoUrl.take(2000),
                "videoTitle" to it.videoTitle.take(200),
                "durationSec" to (it.durationSec.takeIf { d -> d.isFinite() } ?: 0.0).coerceAtLeast(0.0),
                "isPlaying" to it.isPlaying,
                "currentTime" to (it.currentTimeSec.takeIf { d -> d.isFinite() } ?: 0.0).coerceAtLeast(0.0),
                "updatedAt" to it.updatedAtMs.coerceAtLeast(0L),
                "serverUpdatedAt" to FieldValue.serverTimestamp(),
                "controlledBy" to it.controlledBy.take(32),
                "sharedBy" to it.sharedBy.take(32)
            )
        }
        // Independent from audioSync and notification updatedAt
        db.collection("chats").document(chatId)
            .update("videoSync", payload)
            .await()
    }

    suspend fun clearChatHistory(chatId: String): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.DELETE,
        path = "chats/$chatId/messages"
    ) {
        val chatRef = db.collection("chats").document(chatId)
        val msgs = chatRef.collection("messages").get().await()
        msgs.documents.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        val chatSnap = chatRef.get().await()
        if (chatSnap.exists()) {
            chatRef.update(
                mapOf(
                    "lastMessage" to "",
                    "lastMessageType" to "none",
                    "lastSenderUid" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun removeContact(ownUid: String, peerUid: String): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.DELETE,
        path = "users/$ownUid/contacts/$peerUid"
    ) {
        knownContactKeys.remove("$ownUid:$peerUid")
        db.collection("users")
            .document(ownUid)
            .collection("contacts")
            .document(peerUid)
            .delete()
            .await()
    }

    suspend fun updateStatusVibe(uid: String, vibe: String): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "users/$uid"
    ) {
        val cleaned = vibe.trim().take(48).ifEmpty { "Available to ping" }
        db.collection("users").document(uid)
            .update(
                mapOf(
                    "statusVibe" to cleaned,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    suspend fun togglePrivacy(
        uid: String,
        discoverable: Boolean? = null,
        showOnline: Boolean? = null
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "users/$uid"
    ) {
        val updates = mutableMapOf<String, Any>(
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (discoverable != null) updates["discoverable"] = discoverable
        if (showOnline != null) updates["showOnline"] = showOnline
        db.collection("users").document(uid).update(updates).await()
    }

    suspend fun savePickedAvatar(uri: Uri, keyPrefix: String): String? =
        avatarStorage.saveFromUri(uri, keyPrefix)

    suspend fun deleteTempAvatar(path: String?) =
        avatarStorage.deleteAvatarFile(path)

    suspend fun setLocalAvatarForUser(uid: String, newAvatarPath: String?, previousPath: String?) {
        prefs.setLocalAvatarPath(uid, newAvatarPath)
        if (previousPath != null && previousPath != newAvatarPath && !previousPath.startsWith("http")) {
            avatarStorage.deleteAvatarFile(previousPath)
        }
    }

    suspend fun setLanguage(language: AppLanguage) = prefs.setLanguage(language)
    suspend fun setTheme(theme: PingTheme) = prefs.setTheme(theme)
    suspend fun setSoundEnabled(enabled: Boolean) = prefs.setSoundEnabled(enabled)

    fun sanitizeNickname(raw: String): String =
        raw.trim().removePrefix("@").replace(Regex("[^a-zA-Z0-9_]"), "").take(16)

    fun mapToUserAccount(
        authUser: AuthUser,
        userDoc: FirestoreUserDoc?,
        localAvatarPath: String?
    ): UserAccount {
        val resolvedAvatar = localAvatarPath?.takeIf { it.isNotBlank() }
            ?: userDoc?.photoUrl?.takeIf { it.isNotBlank() }
            ?: authUser.photoUrl?.takeIf { it.isNotBlank() }

        return UserAccount(
            uid = authUser.uid,
            email = authUser.email,
            displayName = userDoc?.displayName?.takeIf { it.isNotBlank() } ?: authUser.displayName,
            handle = userDoc?.handle?.takeIf { it.isNotBlank() },
            avatarPath = resolvedAvatar,
            discoverable = userDoc?.discoverable ?: true,
            showOnline = userDoc?.showOnline ?: true,
            statusVibe = userDoc?.statusVibe?.takeIf { it.isNotBlank() } ?: "Available to ping"
        )
    }

    // ==================== Group Story Rooms (4-8 Listeners) ====================

    fun observeUserStoryRooms(uid: String): Flow<List<FirestoreStoryRoomDoc>> = callbackFlow {
        val reg = db.collection("storyRooms")
            .whereArrayContains("memberUids", uid)
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshots, error ->
                if (error != null) {
                    FirestoreErrorHandler.handleFirestoreError(
                        error = error,
                        operationType = FirestoreOperationType.LIST,
                        path = "storyRooms"
                    )
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshots?.documents?.map { extractStoryRoomFromDoc(it) } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    fun observeStoryRoomMessages(roomId: String, currentUid: String): Flow<List<ChatMessage>> = callbackFlow {
        val reg = db.collection("storyRooms").document(roomId).collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener(MetadataChanges.EXCLUDE) { snapshots, error ->
                if (error != null) {
                    FirestoreErrorHandler.handleFirestoreError(
                        error = error,
                        operationType = FirestoreOperationType.LIST,
                        path = "storyRooms/$roomId/messages"
                    )
                    close(error)
                    return@addSnapshotListener
                }
                val messages = snapshots?.documents?.map { doc ->
                    val ts = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    val millis = ts?.toDate()?.time ?: System.currentTimeMillis()
                    val senderUid = doc.getString("senderUid").orEmpty()
                    val rawReactions = doc.get("reactions") as? Map<*, *>
                    val reactionsMap = rawReactions?.entries
                        ?.mapNotNull { (k, v) ->
                            val ks = k as? String
                            val vs = v as? String
                            if (!ks.isNullOrBlank() && !vs.isNullOrBlank()) ks to vs else null
                        }
                        ?.toMap()
                        ?: emptyMap()
                    ChatMessage(
                        id = doc.id,
                        senderUid = senderUid,
                        senderHandle = doc.getString("senderHandle").orEmpty(),
                        isMine = senderUid == currentUid,
                        type = doc.getString("type").orEmpty().ifBlank { "text" },
                        text = doc.getString("text").orEmpty(),
                        timeLabel = formatTime(millis),
                        timestamp = millis,
                        replyToId = doc.getString("replyToId"),
                        replyToHandle = doc.getString("replyToHandle"),
                        replyToText = doc.getString("replyToText"),
                        reactions = reactionsMap,
                        edited = doc.getBoolean("edited") == true
                    )
                } ?: emptyList()
                trySend(messages)
            }
        awaitClose { reg.remove() }
    }

    suspend fun createStoryRoom(
        authUser: AuthUser,
        ownHandle: String,
        rawTitle: String,
        initialPeers: List<DirectoryUser>
    ): Result<FirestoreStoryRoomDoc> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "storyRooms"
    ) {
        val cleanTitle = rawTitle.trim().ifBlank { "$ownHandle's Story Room" }.take(80)
        val roomId = "room_${System.currentTimeMillis()}_${authUser.uid.take(6)}"

        var allocatedCode = generateRoomCode()
        for (attempt in 0 until 8) {
            val candidate = generateRoomCode()
            val codeSnap = db.collection("storyRoomCodes").document(candidate).get().await()
            if (!codeSnap.exists()) {
                allocatedCode = candidate
                break
            }
        }

        val memberHandles = linkedMapOf(authUser.uid to ownHandle.take(32))
        val memberUids = mutableListOf(authUser.uid)
        initialPeers.forEach { peer ->
            if (memberUids.size < StoryRoom.MAX_LISTENERS && peer.uid.isNotBlank() && peer.uid !in memberHandles) {
                memberUids.add(peer.uid)
                memberHandles[peer.uid] = peer.handle.take(32)
            }
        }

        val batch = db.batch()
        val roomRef = db.collection("storyRooms").document(roomId)
        val codeRef = db.collection("storyRoomCodes").document(allocatedCode)
        batch.set(
            roomRef,
            mapOf(
                "roomCode" to allocatedCode,
                "title" to cleanTitle,
                "hostUid" to authUser.uid,
                "hostHandle" to ownHandle.take(32),
                "memberUids" to memberUids,
                "memberHandles" to memberHandles,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        batch.set(
            codeRef,
            mapOf(
                "roomId" to roomId,
                "hostUid" to authUser.uid,
                "title" to cleanTitle,
                "createdAt" to FieldValue.serverTimestamp()
            )
        )
        batch.commit().await()

        FirestoreStoryRoomDoc(
            id = roomId,
            roomCode = allocatedCode,
            title = cleanTitle,
            hostUid = authUser.uid,
            hostHandle = ownHandle.take(32),
            memberUids = memberUids,
            memberHandles = memberHandles
        )
    }

    suspend fun joinStoryRoomByCode(
        authUser: AuthUser,
        ownHandle: String,
        rawCode: String
    ): Result<FirestoreStoryRoomDoc> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "storyRoomCodes/${StoryRoom.normalizeRoomCode(rawCode)}"
    ) {
        val code = StoryRoom.normalizeRoomCode(rawCode)
        require(code.length == 6) { "Enter a valid 6-letter room code." }
        val codeSnap = db.collection("storyRoomCodes").document(code).get().await()
        if (!codeSnap.exists()) {
            throw IllegalStateException("ROOM_NOT_FOUND")
        }
        val roomId = codeSnap.getString("roomId") ?: throw IllegalStateException("ROOM_NOT_FOUND")
        val roomRef = db.collection("storyRooms").document(roomId)
        val roomSnap = roomRef.get().await()
        if (!roomSnap.exists()) {
            throw IllegalStateException("ROOM_NOT_FOUND")
        }
        val roomDoc = extractStoryRoomFromDoc(roomSnap)
        if (authUser.uid !in roomDoc.memberUids) {
            if (roomDoc.memberUids.size >= StoryRoom.MAX_LISTENERS) {
                throw IllegalStateException("ROOM_FULL")
            }
            val nextMembers = roomDoc.memberUids + authUser.uid
            roomRef.update(
                mapOf(
                    "memberUids" to nextMembers,
                    "memberHandles.${authUser.uid}" to ownHandle.take(32),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            roomDoc.copy(
                memberUids = nextMembers,
                memberHandles = roomDoc.memberHandles + (authUser.uid to ownHandle.take(32))
            )
        } else {
            roomDoc
        }
    }

    suspend fun invitePeerToStoryRoom(
        roomId: String,
        peer: DirectoryUser
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "storyRooms/$roomId"
    ) {
        val roomRef = db.collection("storyRooms").document(roomId)
        val roomSnap = roomRef.get().await()
        if (!roomSnap.exists()) throw IllegalStateException("ROOM_NOT_FOUND")
        val roomDoc = extractStoryRoomFromDoc(roomSnap)
        if (peer.uid in roomDoc.memberUids) return@runCatchingFirestore
        if (roomDoc.memberUids.size >= StoryRoom.MAX_LISTENERS) {
            throw IllegalStateException("ROOM_FULL")
        }
        roomRef.update(
            mapOf(
                "memberUids" to (roomDoc.memberUids + peer.uid),
                "memberHandles.${peer.uid}" to peer.handle.take(32),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun leaveStoryRoom(roomId: String, uid: String): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "storyRooms/$roomId"
    ) {
        val roomRef = db.collection("storyRooms").document(roomId)
        val snap = roomRef.get().await()
        if (!snap.exists()) return@runCatchingFirestore
        val roomDoc = extractStoryRoomFromDoc(snap)
        val nextUids = roomDoc.memberUids.filter { it != uid }
        if (nextUids.isNotEmpty()) {
            roomRef.update(
                mapOf(
                    "memberUids" to nextUids,
                    "memberHandles.$uid" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
    }

    suspend fun deleteStoryRoom(roomId: String, roomCode: String): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.DELETE,
        path = "storyRooms/$roomId"
    ) {
        val roomRef = db.collection("storyRooms").document(roomId)
        val msgs = roomRef.collection("messages").get().await()
        msgs.documents.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
        if (roomCode.isNotBlank()) {
            runCatching { db.collection("storyRoomCodes").document(roomCode).delete().await() }
        }
        roomRef.delete().await()
    }

    suspend fun sendStoryRoomMessage(
        roomId: String,
        authUser: AuthUser,
        ownHandle: String,
        type: String,
        text: String,
        replyTo: ReplyDraft? = null
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "storyRooms/$roomId/messages"
    ) {
        val cleanText = text.trim().take(1000)
        require(cleanText.isNotEmpty()) { "Message cannot be empty." }
        val normalizedType = when (type) {
            "ping" -> "ping"
            "magic" -> "magic"
            else -> "text"
        }
        val data = hashMapOf<String, Any>(
            "senderUid" to authUser.uid,
            "senderHandle" to ownHandle.take(32),
            "type" to normalizedType,
            "text" to cleanText,
            "createdAt" to FieldValue.serverTimestamp()
        )
        if (replyTo != null && replyTo.messageId.isNotBlank()) {
            data["replyToId"] = replyTo.messageId.take(128)
            data["replyToHandle"] = replyTo.senderHandle.take(32)
            data["replyToText"] = replyTo.previewText.take(240)
        }
        db.collection("storyRooms").document(roomId)
            .collection("messages")
            .document()
            .set(data)
            .await()
    }

    suspend fun editStoryRoomMessage(
        roomId: String,
        messageId: String,
        newText: String
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "storyRooms/$roomId/messages/$messageId"
    ) {
        val cleanText = newText.trim().take(1000)
        require(cleanText.isNotEmpty()) { "Message cannot be empty." }
        db.collection("storyRooms").document(roomId)
            .collection("messages").document(messageId)
            .update(
                mapOf(
                    "text" to cleanText,
                    "edited" to true,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    suspend fun deleteStoryRoomMessage(
        roomId: String,
        messageId: String
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.DELETE,
        path = "storyRooms/$roomId/messages/$messageId"
    ) {
        db.collection("storyRooms").document(roomId)
            .collection("messages").document(messageId)
            .delete()
            .await()
    }

    suspend fun toggleStoryRoomReaction(
        roomId: String,
        authUser: AuthUser,
        messageId: String,
        emoji: String?
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "storyRooms/$roomId/messages/$messageId"
    ) {
        val value: Any = if (emoji.isNullOrBlank()) FieldValue.delete() else emoji.take(16)
        db.collection("storyRooms").document(roomId)
            .collection("messages").document(messageId)
            .update("reactions.${authUser.uid}", value)
            .await()
    }

    suspend fun uploadStoryRoomAudioAndPublish(
        roomId: String,
        authUser: AuthUser,
        ownHandle: String,
        staged: StagedLocalMedia,
        mediaTransferStore: MediaTransferStore,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<AudioSyncState> = runCatchingFirestore(
        operation = FirestoreOperationType.WRITE,
        path = "storyRooms/$roomId"
    ) {
        mediaTransferStore.uploadStagedMedia(
            chatId = roomId,
            uploaderUid = authUser.uid,
            staged = staged,
            parentCollection = "storyRooms",
            onProgress = onProgress
        )
        val syncState = AudioSyncState(
            trackId = staged.mediaId,
            trackTitle = staged.trackTitle.ifBlank { staged.fileName }.take(200),
            audioUrl = "",
            mediaId = staged.mediaId,
            fileName = staged.fileName.take(200),
            byteSize = staged.byteSize,
            durationSec = staged.durationSec,
            isPlaying = false,
            currentTimeSec = 0.0,
            updatedAtMs = getCalibratedNowMs(),
            controlledBy = ownHandle.take(32),
            sharedBy = ownHandle.take(32)
        )
        publishStoryRoomAudioSync(roomId, syncState)
        syncState
    }

    suspend fun updateStoryRoomAudioSync(
        roomId: String,
        syncState: AudioSyncState?
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "storyRooms/$roomId"
    ) {
        publishStoryRoomAudioSync(roomId, syncState)
    }

    private suspend fun publishStoryRoomAudioSync(roomId: String, syncState: AudioSyncState?) {
        val payload = syncState?.let {
            mapOf(
                "trackId" to it.trackId.take(128),
                "trackTitle" to it.trackTitle.take(200),
                "audioUrl" to it.audioUrl.take(2000),
                "mediaId" to it.mediaId.take(128),
                "fileName" to it.fileName.take(200),
                "byteSize" to it.byteSize.coerceAtLeast(0L),
                "durationSec" to (it.durationSec.takeIf { d -> d.isFinite() } ?: 0.0).coerceAtLeast(0.0),
                "isPlaying" to it.isPlaying,
                "currentTime" to (it.currentTimeSec.takeIf { d -> d.isFinite() } ?: 0.0).coerceAtLeast(0.0),
                "updatedAt" to it.updatedAtMs.coerceAtLeast(0L),
                "serverUpdatedAt" to FieldValue.serverTimestamp(),
                "controlledBy" to it.controlledBy.take(32),
                "sharedBy" to it.sharedBy.take(32)
            )
        }
        db.collection("storyRooms").document(roomId)
            .update(
                mapOf(
                    "audioSync" to payload,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    suspend fun updateStoryRoomVideoSync(
        roomId: String,
        videoSync: VideoSyncState?
    ): Result<Unit> = runCatchingFirestore(
        operation = FirestoreOperationType.UPDATE,
        path = "storyRooms/$roomId"
    ) {
        val payload = videoSync?.let {
            mapOf(
                "videoId" to it.videoId.take(16),
                "videoUrl" to it.videoUrl.take(2000),
                "videoTitle" to it.videoTitle.take(200),
                "durationSec" to (it.durationSec.takeIf { d -> d.isFinite() } ?: 0.0).coerceAtLeast(0.0),
                "isPlaying" to it.isPlaying,
                "currentTime" to (it.currentTimeSec.takeIf { d -> d.isFinite() } ?: 0.0).coerceAtLeast(0.0),
                "updatedAt" to it.updatedAtMs.coerceAtLeast(0L),
                "serverUpdatedAt" to FieldValue.serverTimestamp(),
                "controlledBy" to it.controlledBy.take(32),
                "sharedBy" to it.sharedBy.take(32)
            )
        }
        db.collection("storyRooms").document(roomId)
            .update(
                mapOf(
                    "videoSync" to payload,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            .await()
    }

    private fun extractStoryRoomFromDoc(doc: DocumentSnapshot): FirestoreStoryRoomDoc {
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
            val mapServerTs = (map["serverUpdatedAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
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
            val mapServerTs = (map["serverUpdatedAt"] as? com.google.firebase.Timestamp)?.toDate()?.time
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

        return FirestoreStoryRoomDoc(
            id = doc.id,
            roomCode = doc.getString("roomCode").orEmpty(),
            title = doc.getString("title").orEmpty(),
            hostUid = doc.getString("hostUid").orEmpty(),
            hostHandle = doc.getString("hostHandle").orEmpty(),
            memberUids = memberUids,
            memberHandles = memberHandles,
            audioSync = audioSync,
            videoSync = videoSync,
            createdAt = doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = doc.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun generateRoomCode(): String =
        buildString(6) {
            repeat(6) {
                append(ROOM_CODE_CHARS.random())
            }
        }

    fun FirestoreUserDoc.toDirectoryUser(
        lastPreview: String? = null,
        calibratedNowMs: Long = getCalibratedNowMs()
    ): DirectoryUser {
        val online = computeIsOnline(
            showOnline = showOnline,
            presenceActive = presenceActive,
            lastActiveAtMs = lastActiveAt?.toDate()?.time,
            calibratedNowMs = calibratedNowMs
        )
        return DirectoryUser(
            uid = uid,
            handle = handle ?: displayName.ifBlank { "user" },
            displayName = displayName.ifBlank { handle ?: "PingUser" },
            online = online,
            discoverable = discoverable,
            vibe = if (online) statusVibe else "Offline • $statusVibe",
            avatarPath = photoUrl.takeIf { it.isNotBlank() },
            lastMessagePreview = lastPreview
        )
    }

    private inline fun <T> runCatchingFirestore(
        operation: FirestoreOperationType,
        path: String,
        block: () -> T
    ): Result<T> {
        return try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            val fs = FirestoreErrorHandler.handleFirestoreError(e, operation, path)
            Result.failure(fs ?: e)
        }
    }

    private fun formatTime(millis: Long): String =
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(millis))
}
