package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class AppUpdateRepository(private val context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    companion object {
        private const val PREFS_NAME = "pinghandle_update_state"
        private const val KEY_LAST_CHECK_MS = "last_check_ms"
        private const val KEY_LAST_NOTIFIED_VERSION_KEY = "last_notified_version_key"
        private const val CONNECT_TIMEOUT_MS = 12_000
        private const val READ_TIMEOUT_MS = 20_000
        private const val MAX_REDIRECTS = 6
        private const val UPDATES_SUBDIR = "updates"
    }

    fun getLastCheckTimeMs(): Long = prefs.getLong(KEY_LAST_CHECK_MS, 0L)

    fun hasAlreadyNotifiedVersion(versionKey: String): Boolean {
        if (versionKey.isBlank()) return false
        return prefs.getString(KEY_LAST_NOTIFIED_VERSION_KEY, null) == versionKey
    }

    fun markVersionNotified(versionKey: String) {
        prefs.edit().putString(KEY_LAST_NOTIFIED_VERSION_KEY, versionKey).apply()
    }

    fun cleanupObsoleteDownloads() {
        runCatching {
            val dir = File(appContext.cacheDir, UPDATES_SUBDIR)
            if (dir.exists()) {
                dir.listFiles()?.forEach { file ->
                    if (file.name.endsWith(".tmp")) {
                        file.delete()
                    }
                }
            }
        }
    }

    fun getExistingDownloadedApk(info: RemoteUpdateInfo): File? {
        val target = targetApkFile(info)
        return if (target.exists() && isValidApkFile(target)) target else null
    }

    suspend fun checkForUpdate(): Result<RemoteUpdateInfo?> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        var lastError: Throwable? = null
        var sawHttp404Only = false
        var parsedRemote: RemoteUpdateInfo? = null

        val cacheBuster = now / 1000L
        for (baseUrl in GitHubUpdateConfig.UPDATE_JSON_CANDIDATES) {
            val urlWithBust = if (baseUrl.contains('?')) {
                "$baseUrl&t=$cacheBuster"
            } else {
                "$baseUrl?t=$cacheBuster"
            }
            val fetchResult = fetchTextUrl(urlWithBust)
            if (fetchResult.isSuccess) {
                val raw = fetchResult.getOrNull().orEmpty()
                val parsed = UpdateJsonParser.parseUpdateJson(raw)
                if (parsed != null) {
                    parsedRemote = parsed
                    break
                } else {
                    lastError = IllegalStateException("Invalid update.json format")
                }
            } else {
                val err = fetchResult.exceptionOrNull()
                if (err is HttpStatusException && err.code == 404) {
                    sawHttp404Only = true
                } else {
                    sawHttp404Only = false
                    lastError = err
                }
            }
        }

        prefs.edit().putLong(KEY_LAST_CHECK_MS, now).apply()

        if (parsedRemote == null) {
            val fallbackRelease = fetchLatestReleaseFallback()
            if (fallbackRelease != null && UpdateJsonParser.isNewerThanInstalled(
                    remote = fallbackRelease,
                    installedVersionCode = BuildConfig.VERSION_CODE,
                    installedVersionName = BuildConfig.VERSION_NAME
                )
            ) {
                return@withContext Result.success(fallbackRelease)
            }
            return@withContext if (sawHttp404Only && lastError == null) {
                // update.json not published yet on repo; treat cleanly as no update available
                Result.success(null)
            } else {
                Result.failure(lastError ?: IOException("Could not reach update server"))
            }
        }

        val isNewer = UpdateJsonParser.isNewerThanInstalled(
            remote = parsedRemote,
            installedVersionCode = BuildConfig.VERSION_CODE,
            installedVersionName = BuildConfig.VERSION_NAME
        )
        if (!isNewer) {
            // Even if update.json still lists current version (e.g., user uploaded APK release without editing update.json),
            // check GitHub Releases latest tag once so uploading an APK release alone triggers the update!
            val fallbackRelease = fetchLatestReleaseFallback()
            if (fallbackRelease != null && UpdateJsonParser.isNewerThanInstalled(
                    remote = fallbackRelease,
                    installedVersionCode = BuildConfig.VERSION_CODE,
                    installedVersionName = BuildConfig.VERSION_NAME
                )
            ) {
                return@withContext Result.success(fallbackRelease)
            }
            return@withContext Result.success(null)
        }

        // Resolve direct GitHub Releases .apk URL if apkUrl is missing or points to a tag page
        val resolvedApkUrl = resolveDirectApkUrl(parsedRemote)
        if (resolvedApkUrl.isNullOrBlank()) {
            return@withContext Result.failure(
                IllegalStateException("APK asset not found in GitHub Releases")
            )
        }

        Result.success(parsedRemote.copy(apkUrl = resolvedApkUrl))
    }

    private fun fetchLatestReleaseFallback(): RemoteUpdateInfo? {
        val json = fetchTextUrl(
            GitHubUpdateConfig.LATEST_RELEASE_API_URL,
            acceptHeader = "application/vnd.github+json"
        ).getOrNull() ?: return null
        return UpdateJsonParser.parseLatestReleaseJson(json)
    }

    fun downloadApk(info: RemoteUpdateInfo): Flow<ApkDownloadProgress> = flow {
        val updatesDir = File(appContext.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        // Clear stale APKs before downloading the new one
        updatesDir.listFiles()?.forEach { existing ->
            if (existing.name != targetApkFileName(info)) {
                existing.delete()
            }
        }

        val finalFile = targetApkFile(info)
        if (finalFile.exists() && isValidApkFile(finalFile)) {
            val len = finalFile.length()
            emit(ApkDownloadProgress(len, len, 1f, finalFile.absolutePath))
            return@flow
        }

        val tempFile = File(updatesDir, "${targetApkFileName(info)}.tmp")
        if (tempFile.exists()) tempFile.delete()

        val conn = openConnectionFollowingRedirects(info.apkUrl)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw HttpStatusException(code, "APK download failed (HTTP $code)")
            }

            val totalBytes = conn.contentLengthLong.coerceAtLeast(0L)
            var downloaded = 0L
            var lastEmitMs = 0L

            emit(ApkDownloadProgress(0L, totalBytes, 0f, null))

            BufferedInputStream(conn.inputStream, 32 * 1024).use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val nowMs = System.currentTimeMillis()
                        if (nowMs - lastEmitMs >= 120L) {
                            lastEmitMs = nowMs
                            val progress = if (totalBytes > 0L) {
                                (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                            } else {
                                0f
                            }
                            emit(ApkDownloadProgress(downloaded, totalBytes, progress, null))
                        }
                    }
                    output.flush()
                }
            }

            if (!isValidApkFile(tempFile)) {
                tempFile.delete()
                throw IOException("Downloaded file is not a valid APK package")
            }

            if (finalFile.exists()) finalFile.delete()
            if (!tempFile.renameTo(finalFile)) {
                tempFile.copyTo(finalFile, overwrite = true)
                tempFile.delete()
            }

            val finalSize = finalFile.length()
            emit(ApkDownloadProgress(finalSize, maxOf(totalBytes, finalSize), 1f, finalFile.absolutePath))
        } finally {
            conn.disconnect()
        }
    }.flowOn(Dispatchers.IO)

    fun canRequestPackageInstalls(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            appContext.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownAppSourcesSettings(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${appContext.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchApkInstaller(apkPath: String): Boolean {
        val file = File(apkPath)
        if (!file.exists() || !isValidApkFile(file)) return false
        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                appContext,
                "${appContext.packageName}.fileprovider",
                file
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            appContext.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }

    private fun resolveDirectApkUrl(remote: RemoteUpdateInfo): String? {
        if (UpdateJsonParser.isDirectApkDownloadUrl(remote.apkUrl)) {
            return remote.apkUrl
        }
        val tagFromUrl = UpdateJsonParser.extractTagFromReleaseUrl(remote.apkUrl)
        val candidateApiUrls = buildList {
            if (!tagFromUrl.isNullOrBlank()) {
                add(GitHubUpdateConfig.releaseTagApiUrl(tagFromUrl))
            }
            if (remote.versionName.isNotBlank()) {
                val rawVer = remote.versionName.trim().removePrefix("v")
                add(GitHubUpdateConfig.releaseTagApiUrl("v$rawVer"))
                add(GitHubUpdateConfig.releaseTagApiUrl(rawVer))
            }
            add(GitHubUpdateConfig.LATEST_RELEASE_API_URL)
        }.distinct()

        for (apiUrl in candidateApiUrls) {
            val json = fetchTextUrl(apiUrl, acceptHeader = "application/vnd.github+json").getOrNull()
                ?: continue
            val assetUrl = UpdateJsonParser.extractApkAssetUrlFromReleaseJson(json)
            if (!assetUrl.isNullOrBlank()) {
                return assetUrl
            }
        }
        return null
    }

    private fun fetchTextUrl(
        urlString: String,
        acceptHeader: String = "application/json"
    ): Result<String> {
        return runCatching {
            val conn = openConnectionFollowingRedirects(urlString, acceptHeader)
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw HttpStatusException(code, "HTTP $code")
                }
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun openConnectionFollowingRedirects(
        initialUrl: String,
        acceptHeader: String = "*/*"
    ): HttpURLConnection {
        var currentUrl = initialUrl
        repeat(MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                requestMethod = "GET"
                setRequestProperty("User-Agent", "PingHandle-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", acceptHeader)
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = conn.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == 307 ||
                code == 308
            ) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect without Location header")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return conn
            }
        }
        throw IOException("Too many redirects while connecting to GitHub")
    }

    private fun targetApkFileName(info: RemoteUpdateInfo): String {
        val safeVer = info.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "latest" }
        return "PingHandle-v${safeVer}-${info.versionCode}.apk"
    }

    private fun targetApkFile(info: RemoteUpdateInfo): File {
        val dir = File(appContext.cacheDir, UPDATES_SUBDIR).apply { mkdirs() }
        return File(dir, targetApkFileName(info))
    }

    private fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || file.length() < 16 * 1024L) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() && // 'P'
                    header[1] == 0x4B.toByte() && // 'K'
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)
    }

    private class HttpStatusException(val code: Int, message: String) : IOException(message)
}
