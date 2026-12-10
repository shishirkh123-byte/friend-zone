package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.MediaTransferStore
import com.example.data.UserPreferencesDataStore
import com.example.model.AppLanguage
import com.example.model.AudioSyncState
import com.example.model.Localization
import com.example.model.PingTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var prefs: UserPreferencesDataStore

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        prefs = UserPreferencesDataStore(context)
    }

    @Test
    fun `app name and firestore database config are present`() {
        val appName = context.getString(R.string.app_name)
        val dbId = context.getString(R.string.firestore_database_id)
        assertEquals("PingHandle", appName)
        assertTrue(dbId.isNotBlank())
    }

    @Test
    fun `preferences persist language theme sound and local avatar path`() = runTest {
        prefs.setLanguage(AppLanguage.BN)
        prefs.setTheme(PingTheme.EMERALD)
        prefs.setSoundEnabled(false)
        prefs.setLocalAvatarPath("uid_test_1", "/tmp/avatar.jpg")

        val snap = prefs.prefsFlow.first()
        assertEquals(AppLanguage.BN, snap.language)
        assertEquals(PingTheme.EMERALD, snap.theme)
        assertEquals(false, snap.soundEnabled)
        assertEquals("/tmp/avatar.jpg", snap.localAvatarsByUid["uid_test_1"])
    }

    @Test
    fun `localization supports both English and Bengali`() {
        val en = Localization.get(AppLanguage.EN)
        val bn = Localization.get(AppLanguage.BN)
        assertEquals("Continue with Google", en.btnContinueGoogle)
        assertTrue(bn.btnContinueGoogle.contains("Google"))
        assertTrue(en.privNotifTitle.isNotBlank())
        assertTrue(bn.privNotifTitle.isNotBlank())
    }

    @Test
    fun `notification helper creates message, sonar ping, and live service channels`() {
        val helper = com.example.notifications.PingNotificationHelper(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val msgChannel = manager.getNotificationChannel(com.example.notifications.PingNotificationHelper.CHANNEL_MESSAGES)
        val pingChannel = manager.getNotificationChannel(com.example.notifications.PingNotificationHelper.CHANNEL_SONAR_PINGS)
        val liveChannel = manager.getNotificationChannel(com.example.notifications.PingNotificationHelper.CHANNEL_LIVE_SERVICE)
        assertTrue(msgChannel != null)
        assertTrue(pingChannel != null)
        assertTrue(liveChannel != null)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, msgChannel.importance)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, pingChannel.importance)
        assertEquals(android.app.NotificationManager.IMPORTANCE_MIN, liveChannel.importance)
        assertTrue(helper.buildLiveServiceNotification().extras != null)
    }

    @Test
    fun `developer option contains exact WhatsApp contact message and link`() {
        val en = Localization.get(AppLanguage.EN)
        val bn = Localization.get(AppLanguage.BN)
        assertEquals("Developer Option", en.devOptionTitle)
        assertEquals("Developer Option", bn.devOptionTitle)
        assertEquals("Add me as a contact on WhatsApp.", en.devWhatsappText)
        assertEquals("https://wa.me/qr/7I22TMWHWBZAM1", en.devWhatsappUrl)
        assertEquals(en.devWhatsappUrl, bn.devWhatsappUrl)
    }

    @Test
    fun `media transfer formatting covers bytes, KB, MB, GB and multi-hour durations`() {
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
    fun `audio sync active state and photo and co-listening localizations are complete`() {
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
    fun `github update json parser, release apk extraction, and update notification channel work`() {
        com.example.notifications.PingNotificationHelper(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val updateChannel = manager.getNotificationChannel(com.example.notifications.PingNotificationHelper.CHANNEL_APP_UPDATES)
        assertTrue(updateChannel != null)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, updateChannel.importance)

        val json = """
            {
              "versionCode": 2,
              "versionName": "v1.1.0",
              "apkUrl": "https://github.com/shishirkh123-byte/friend-zone/releases/download/v1.1.0/app-release.apk",
              "releaseNotes": "Auto update + background notifications",
              "forceUpdate": false
            }
        """.trimIndent()
        val parsed = com.example.update.UpdateJsonParser.parseUpdateJson(json)
        assertTrue(parsed != null)
        assertEquals(2, parsed!!.versionCode)
        assertEquals("1.1.0", parsed.versionName)
        assertEquals("Auto update + background notifications", parsed.releaseNotes)

        val releaseJson = """
            {
              "tag_name": "v1.1.0",
              "assets": [
                {"name": "source.zip", "browser_download_url": "https://example.com/src.zip"},
                {"name": "PingHandle-v1.1.0-release.apk", "browser_download_url": "https://github.com/shishirkh123-byte/friend-zone/releases/download/v1.1.0/PingHandle-v1.1.0-release.apk"}
              ]
            }
        """.trimIndent()
        assertEquals(
            "https://github.com/shishirkh123-byte/friend-zone/releases/download/v1.1.0/PingHandle-v1.1.0-release.apk",
            com.example.update.UpdateJsonParser.extractApkAssetUrlFromReleaseJson(releaseJson)
        )
    }
}
