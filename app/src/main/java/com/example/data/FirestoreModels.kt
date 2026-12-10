package com.example.data

import androidx.annotation.Keep
import com.example.model.AudioSyncState
import com.example.model.VideoSyncState
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class FirestoreUserDoc(
    val uid: String = "",
    val handle: String? = null,
    val handleLower: String? = null,
    val displayName: String = "",
    val statusVibe: String = "Available to ping",
    val discoverable: Boolean = true,
    val showOnline: Boolean = true,
    val presenceActive: Boolean? = null,
    val lastActiveAt: Timestamp? = null,
    val photoUrl: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreHandleDoc(
    val ownerUid: String = "",
    val handle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreContactDoc(
    val peerUid: String = "",
    val peerHandle: String = "",
    val peerDisplayName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreChatDoc(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val memberHandles: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastMessageType: String = "none",
    val lastSenderUid: String = "",
    val audioSync: AudioSyncState? = null,
    val videoSync: VideoSyncState? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreMessageDoc(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderHandle: String = "",
    val memberUids: List<String> = emptyList(),
    val type: String = "text",
    val text: String = "",
    val edited: Boolean? = null,
    val editedAt: Timestamp? = null,
    val mediaId: String? = null,
    val mediaFileName: String? = null,
    val mediaByteSize: Long = 0L,
    val mediaMimeType: String? = null,
    val mediaWidth: Int = 0,
    val mediaHeight: Int = 0,
    val replyToId: String? = null,
    val replyToHandle: String? = null,
    val replyToText: String? = null,
    val reactions: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FirestoreStoryRoomDoc(
    @DocumentId val id: String = "",
    val roomCode: String = "",
    val title: String = "",
    val hostUid: String = "",
    val hostHandle: String = "",
    val memberUids: List<String> = emptyList(),
    val memberHandles: Map<String, String> = emptyMap(),
    val audioSync: AudioSyncState? = null,
    val videoSync: VideoSyncState? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
