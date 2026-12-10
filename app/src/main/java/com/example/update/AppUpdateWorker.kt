package com.example.update

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.UserPreferencesDataStore
import com.example.model.AppLanguage
import com.example.model.Localization
import com.example.notifications.PingNotificationHelper
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class AppUpdateWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val repo = AppUpdateRepository(applicationContext)
        repo.cleanupObsoleteDownloads()

        val result = repo.checkForUpdate()
        val remoteInfo = result.getOrElse {
            return if (runAttemptCount < 2) Result.retry() else Result.success()
        } ?: return Result.success()

        // Notify once per new release version on every device (even if user is not signed in yet)
        if (!repo.hasAlreadyNotifiedVersion(remoteInfo.uniqueVersionKey)) {
            val helper = PingNotificationHelper(applicationContext)
            if (helper.hasNotificationPermission()) {
                val lang = runCatching {
                    UserPreferencesDataStore(applicationContext).prefsFlow.first().language
                }.getOrDefault(AppLanguage.EN)
                val strings = Localization.get(lang)
                val body = remoteInfo.releaseNotes.takeIf { it.isNotBlank() }
                    ?: strings.updateNotificationFallbackBody
                helper.showAppUpdateNotification(
                    versionName = remoteInfo.versionName,
                    releaseNotes = body,
                    title = "${strings.updateNotificationTitlePrefix}${remoteInfo.versionName}"
                )
                repo.markVersionNotified(remoteInfo.uniqueVersionKey)
            }
        }
        return Result.success()
    }
}

object AppUpdateScheduler {
    private const val PERIODIC_UPDATE_WORK = "pinghandle_github_update_periodic"
    private const val IMMEDIATE_UPDATE_WORK = "pinghandle_github_update_immediate"

    fun ensurePeriodicUpdateCheck(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(6, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_UPDATE_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }

    fun enqueueImmediateUpdateCheck(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<AppUpdateWorker>()
            .setConstraints(constraints)
            .build()

        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                IMMEDIATE_UPDATE_WORK,
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
