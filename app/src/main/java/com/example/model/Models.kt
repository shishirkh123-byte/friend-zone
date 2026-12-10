package com.example.model

data class AuthUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val photoUrl: String?
)

data class UserAccount(
    val uid: String,
    val email: String,
    val displayName: String,
    val handle: String?,
    val avatarPath: String?,
    val discoverable: Boolean,
    val showOnline: Boolean,
    val statusVibe: String = "Available to ping"
)

data class DirectoryUser(
    val uid: String,
    val handle: String,
    val displayName: String,
    val online: Boolean,
    val discoverable: Boolean,
    val vibe: String,
    val avatarPath: String?,
    val lastMessagePreview: String? = null
)

data class ChatMessage(
    val id: String,
    val senderUid: String,
    val senderHandle: String,
    val isMine: Boolean,
    val type: String, // "text", "ping", "photo", or "magic"
    val text: String,
    val timeLabel: String,
    val timestamp: Long,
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
    val edited: Boolean = false
)

data class ReplyDraft(
    val messageId: String,
    val senderHandle: String,
    val previewText: String
)

data class AudioSyncState(
    val trackId: String = "",
    val trackTitle: String = "",
    val audioUrl: String = "",
    val mediaId: String = "",
    val fileName: String = "",
    val byteSize: Long = 0L,
    val durationSec: Double = 0.0,
    val isPlaying: Boolean = false,
    val currentTimeSec: Double = 0.0,
    val updatedAtMs: Long = 0L,
    val serverUpdatedAtMs: Long = 0L,
    val controlledBy: String = "",
    val sharedBy: String = ""
) {
    val hasActiveTrack: Boolean
        get() = trackId.isNotBlank() && (audioUrl.isNotBlank() || mediaId.isNotBlank())
}

private val YOUTUBE_ID_REGEX = Regex("^[a-zA-Z0-9_-]{11}$")

data class VideoSyncState(
    val videoId: String = "",
    val videoUrl: String = "",
    val videoTitle: String = "",
    val durationSec: Double = 0.0,
    val isPlaying: Boolean = false,
    val currentTimeSec: Double = 0.0,
    val updatedAtMs: Long = 0L,
    val serverUpdatedAtMs: Long = 0L,
    val controlledBy: String = "",
    val sharedBy: String = ""
) {
    val hasActiveVideo: Boolean
        get() = videoId.matches(YOUTUBE_ID_REGEX)
}

object YouTubeUrlParser {
    private val URL_PATTERNS = listOf(
        Regex("(?:https?://)?(?:www\\.|m\\.|music\\.)?youtube\\.com/watch\\?(?:[^#]*&)?v=([a-zA-Z0-9_-]{11})"),
        Regex("(?:https?://)?youtu\\.be/([a-zA-Z0-9_-]{11})"),
        Regex("(?:https?://)?(?:www\\.|m\\.|music\\.)?youtube\\.com/(?:shorts|live|embed|v)/([a-zA-Z0-9_-]{11})"),
        Regex("(?:https?://)?(?:www\\.)?youtube-nocookie\\.com/embed/([a-zA-Z0-9_-]{11})")
    )

    fun extractVideoId(rawInput: String): String? {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return null
        if (trimmed.matches(YOUTUBE_ID_REGEX)) return trimmed
        for (pattern in URL_PATTERNS) {
            val match = pattern.find(trimmed)
            val id = match?.groupValues?.getOrNull(1)
            if (id != null && id.matches(YOUTUBE_ID_REGEX)) {
                return id
            }
        }
        return null
    }

    fun canonicalWatchUrl(videoId: String): String =
        "https://www.youtube.com/watch?v=$videoId"
}

data class MediaUploadProgress(
    val kind: String, // "photo" or "audio"
    val fileName: String,
    val totalBytes: Long,
    val uploadedBytes: Long,
    val progress: Float
)

data class CoListeningPlayerUiState(
    val syncState: AudioSyncState? = null,
    val localPositionSec: Double = 0.0,
    val resolvedDurationSec: Double = 0.0,
    val isBuffering: Boolean = false,
    val isLocalPrepared: Boolean = false,
    val downloadProgress: Float? = null,
    val errorMessage: String? = null
)

sealed interface NicknameAvailability {
    data object Empty : NicknameAvailability
    data object TooShort : NicknameAvailability
    data class Checking(val handle: String) : NicknameAvailability
    data class Taken(val handle: String, val suggestion: String) : NicknameAvailability
    data class Available(val handle: String) : NicknameAvailability
    data class Error(val message: String) : NicknameAvailability
}

data class StoryRoom(
    val id: String,
    val roomCode: String,
    val title: String,
    val hostUid: String,
    val hostHandle: String,
    val memberUids: List<String>,
    val memberHandles: Map<String, String>,
    val members: List<DirectoryUser> = emptyList(),
    val audioSync: AudioSyncState? = null,
    val videoSync: VideoSyncState? = null,
    val updatedAtMs: Long = 0L
) {
    companion object {
        const val MAX_LISTENERS = 8

        fun normalizeRoomCode(raw: String): String =
            raw.trim().uppercase().replace(Regex("[^A-Z0-9]"), "").take(6)
    }
}

data class SmartReplySuggestions(
    val topicHint: String,
    val words: List<String>,
    val replies: List<String>
)

sealed interface SmartReplyUiState {
    data object Idle : SmartReplyUiState
    data object Loading : SmartReplyUiState
    data class Success(val suggestions: SmartReplySuggestions) : SmartReplyUiState
    data class Error(val message: String) : SmartReplyUiState
}

enum class AppLayer {
    GATEWAY,
    CLAIM,
    HUB,
    CHAT,
    STORY_ROOM
}
