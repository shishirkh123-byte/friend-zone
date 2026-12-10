package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.MediaTransferStore
import com.example.data.PingHandleRepository
import com.example.model.AppLanguage
import com.example.model.AudioSyncState
import com.example.model.ChatMessage
import com.example.model.Localization
import com.example.model.PingPalettes
import com.example.model.PingTheme
import com.example.model.ReplyDraft
import com.example.model.SmartReplySuggestions
import com.example.model.SmartReplyUiState
import com.example.model.StoryRoom
import com.example.model.VideoSyncState
import com.example.model.YouTubeUrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun `media transfer formatting covers bytes KB MB GB and multi-hour durations`() {
        assertEquals("0 B", MediaTransferStore.formatByteSize(0L))
        assertEquals("512.0 KB", MediaTransferStore.formatByteSize(512L * 1024L))
        assertEquals("12.50 MB", MediaTransferStore.formatByteSize((12.5 * 1024 * 1024).toLong()))
        assertEquals("1.50 GB", MediaTransferStore.formatByteSize((1.5 * 1024 * 1024 * 1024).toLong()))

        assertEquals("00:00", MediaTransferStore.formatDuration(-5.0))
        assertEquals("04:09", MediaTransferStore.formatDuration(249.0))
        assertEquals("01:05:30", MediaTransferStore.formatDuration(3930.0))
        assertEquals("03:12:45", MediaTransferStore.formatDuration(11565.0))
    }

    @Test
    fun `audio sync active state and media localizations are complete`() {
        assertFalse(AudioSyncState().hasActiveTrack)
        assertFalse(AudioSyncState(trackId = "t1").hasActiveTrack)
        assertTrue(AudioSyncState(trackId = "t1", audioUrl = "https://example.com/song.mp3").hasActiveTrack)
        assertTrue(AudioSyncState(trackId = "t2", mediaId = "aud_123").hasActiveTrack)

        val en = Localization.get(AppLanguage.EN)
        val bn = Localization.get(AppLanguage.BN)
        assertEquals("Original Quality", en.originalQualityBadge)
        assertTrue(en.downloadOriginalBtn.isNotBlank())
        assertTrue(bn.originalQualityBadge.isNotBlank())
        assertTrue(bn.downloadOriginalBtn.isNotBlank())
        assertTrue(en.listenTogetherTitle.isNotBlank())
        assertTrue(bn.listenTogetherTitle.isNotBlank())
    }

    @Test
    fun `magic sky blue palette and interactive chat strings are populated`() {
        val defaultPalette = PingPalettes.forTheme(PingTheme.CYAN)
        assertEquals(Color(0xFF38BDF8), defaultPalette.accent)

        val en = Localization.get(AppLanguage.EN)
        val bn = Localization.get(AppLanguage.BN)
        assertEquals("Magic Sky Blue", en.themeDisplayName(PingTheme.CYAN))
        assertTrue(bn.themeDisplayName(PingTheme.CYAN).isNotBlank())
        assertTrue(en.magicSparks.size >= 4)
        assertTrue(bn.magicSparks.size >= 4)
        assertTrue(en.replyAction.isNotBlank())
        assertTrue(bn.replyAction.isNotBlank())

        val reply = ReplyDraft(messageId = "m1", senderHandle = "Shishir", previewText = "Hello!")
        assertEquals("m1", reply.messageId)
        assertEquals("Shishir", reply.senderHandle)
    }

    @Test
    fun `youtube url parser and video sync state validate links accurately`() {
        assertEquals("dQw4w9WgXcQ", YouTubeUrlParser.extractVideoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeUrlParser.extractVideoId("https://youtu.be/dQw4w9WgXcQ?t=42"))
        assertEquals("dQw4w9WgXcQ", YouTubeUrlParser.extractVideoId("https://youtube.com/shorts/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeUrlParser.extractVideoId("https://www.youtube.com/live/dQw4w9WgXcQ?feature=share"))
        assertEquals("dQw4w9WgXcQ", YouTubeUrlParser.extractVideoId("https://www.youtube.com/embed/dQw4w9WgXcQ"))
        assertEquals("dQw4w9WgXcQ", YouTubeUrlParser.extractVideoId("dQw4w9WgXcQ"))
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", YouTubeUrlParser.canonicalWatchUrl("dQw4w9WgXcQ"))

        assertNull(YouTubeUrlParser.extractVideoId(""))
        assertNull(YouTubeUrlParser.extractVideoId("https://example.com/song.mp3"))
        assertNull(YouTubeUrlParser.extractVideoId("not-a-valid-id"))

        assertFalse(VideoSyncState().hasActiveVideo)
        assertFalse(VideoSyncState(videoId = "bad_id").hasActiveVideo)
        assertTrue(VideoSyncState(videoId = "dQw4w9WgXcQ").hasActiveVideo)

        val en = Localization.get(AppLanguage.EN)
        val bn = Localization.get(AppLanguage.BN)
        assertTrue(en.watchTogetherTitle.isNotBlank())
        assertTrue(bn.watchTogetherTitle.isNotBlank())
        assertTrue(en.youtubeEmbedErrorMsg.isNotBlank())
        assertTrue(bn.youtubeEmbedErrorMsg.isNotBlank())
        assertTrue(en.openInYoutubeBtn.isNotBlank())
        assertTrue(bn.openInYoutubeBtn.isNotBlank())
    }

    @Test
    fun `realtime presence freshness checks foreground flag, privacy toggle, and expiry`() {
        val now = 1_000_000L
        assertTrue(
            PingHandleRepository.computeIsOnline(
                showOnline = true,
                presenceActive = true,
                lastActiveAtMs = now - 30_000L,
                calibratedNowMs = now
            )
        )
        assertFalse(
            PingHandleRepository.computeIsOnline(
                showOnline = false,
                presenceActive = true,
                lastActiveAtMs = now - 5_000L,
                calibratedNowMs = now
            )
        )
        assertFalse(
            PingHandleRepository.computeIsOnline(
                showOnline = true,
                presenceActive = false,
                lastActiveAtMs = now - 5_000L,
                calibratedNowMs = now
            )
        )
        assertFalse(
            PingHandleRepository.computeIsOnline(
                showOnline = true,
                presenceActive = true,
                lastActiveAtMs = now - 90_000L,
                calibratedNowMs = now
            )
        )
        assertFalse(
            PingHandleRepository.computeIsOnline(
                showOnline = true,
                presenceActive = true,
                lastActiveAtMs = null,
                calibratedNowMs = now
            )
        )
    }

    @Test
    fun `story room code normalization, edited chat message, gemini state, and strings are valid`() {
        assertEquals("SKY742", StoryRoom.normalizeRoomCode("  sky-742!! "))
        assertEquals("AB12CD", StoryRoom.normalizeRoomCode("ab12cd99"))
        assertEquals(8, StoryRoom.MAX_LISTENERS)

        val editedMsg = ChatMessage(
            id = "msg1",
            senderUid = "u1",
            senderHandle = "Shishir",
            isMine = true,
            type = "text",
            text = "Updated message",
            timeLabel = "11:20 PM",
            timestamp = 1234L,
            edited = true
        )
        assertTrue(editedMsg.edited)

        val smartSuccess = SmartReplyUiState.Success(
            SmartReplySuggestions(
                topicHint = "Night story",
                words = listOf("Nice!", "Shunchi", "Cholo"),
                replies = listOf("Golpo ta darun!", "Wait korchi ami.")
            )
        )
        assertEquals(3, smartSuccess.suggestions.words.size)

        val en = Localization.get(AppLanguage.EN)
        val bn = Localization.get(AppLanguage.BN)
        assertTrue(en.editAction.isNotBlank() && bn.editAction.isNotBlank())
        assertTrue(en.deleteAction.isNotBlank() && bn.deleteAction.isNotBlank())
        assertTrue(en.storyRoomCardTitle.isNotBlank() && bn.storyRoomCardTitle.isNotBlank())
        assertTrue(en.storySceneTitle.isNotBlank() && bn.storySceneTitle.isNotBlank())
        assertTrue(en.aiSuggestionsTitle.isNotBlank() && bn.aiSuggestionsTitle.isNotBlank())
    }

    @Test
    fun `github update config, semantic version comparison, and update strings work accurately`() {
        assertEquals(
            "https://github.com/shishirkh123-byte/friend-zone",
            com.example.update.GitHubUpdateConfig.REPO_URL
        )

        val remote = com.example.update.RemoteUpdateInfo(
            versionCode = 2,
            versionName = "1.1.0",
            apkUrl = "https://github.com/shishirkh123-byte/friend-zone/releases/download/v1.1.0/app-release.apk",
            releaseNotes = "Added auto update and bug fixes",
            forceUpdate = false
        )
        assertTrue(com.example.update.UpdateJsonParser.isDirectApkDownloadUrl(remote.apkUrl))
        assertFalse(
            com.example.update.UpdateJsonParser.isDirectApkDownloadUrl(
                "https://github.com/shishirkh123-byte/friend-zone/releases/tag/v1.1.0"
            )
        )
        assertTrue(com.example.update.UpdateJsonParser.isNewerThanInstalled(remote, 1, "1.0"))
        assertFalse(com.example.update.UpdateJsonParser.isNewerThanInstalled(remote, 2, "1.1.0"))
        assertFalse(com.example.update.UpdateJsonParser.isNewerThanInstalled(remote, 3, "2.0"))

        val semverOnly = com.example.update.RemoteUpdateInfo(
            versionCode = 0,
            versionName = "1.0.2",
            apkUrl = "",
            releaseNotes = "Hotfix"
        )
        assertTrue(com.example.update.UpdateJsonParser.isNewerThanInstalled(semverOnly, 1, "1.0"))
        assertFalse(com.example.update.UpdateJsonParser.isNewerThanInstalled(semverOnly, 1, "1.0.2"))

        val en = Localization.get(AppLanguage.EN)
        val bn = Localization.get(AppLanguage.BN)
        assertTrue(en.updateSectionTitle.isNotBlank() && bn.updateSectionTitle.isNotBlank())
        assertTrue(en.updateNowBtn.isNotBlank() && bn.updateNowBtn.isNotBlank())
        assertTrue(en.updateInstallNowBtn.isNotBlank() && bn.updateInstallNowBtn.isNotBlank())
    }
}
