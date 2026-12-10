package com.example.update

import org.json.JSONObject

object GitHubUpdateConfig {
    const val OWNER = "shishirkh123-byte"
    const val REPO = "friend-zone"
    const val REPO_URL = "https://github.com/$OWNER/$REPO"

    val UPDATE_JSON_CANDIDATES = listOf(
        "https://raw.githubusercontent.com/$OWNER/$REPO/main/update.json",
        "https://raw.githubusercontent.com/$OWNER/$REPO/master/update.json",
        "https://github.com/$OWNER/$REPO/releases/latest/download/update.json"
    )

    const val LATEST_RELEASE_API_URL =
        "https://api.github.com/repos/$OWNER/$REPO/releases/latest"

    fun releaseTagApiUrl(tag: String): String {
        val cleanTag = tag.trim().removePrefix("v").let { raw ->
            tag.trim().ifBlank { "latest" }
        }
        return if (cleanTag == "latest") {
            LATEST_RELEASE_API_URL
        } else {
            "https://api.github.com/repos/$OWNER/$REPO/releases/tags/$cleanTag"
        }
    }
}

data class RemoteUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val releaseNotes: String,
    val forceUpdate: Boolean = false
) {
    val uniqueVersionKey: String
        get() = "${versionCode}_${versionName.trim()}"
}

sealed class AppUpdateCheckState {
    data object Idle : AppUpdateCheckState()
    data object Checking : AppUpdateCheckState()
    data class Available(val info: RemoteUpdateInfo) : AppUpdateCheckState()
    data class Downloading(
        val info: RemoteUpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progress: Float
    ) : AppUpdateCheckState()

    data class ReadyToInstall(
        val info: RemoteUpdateInfo,
        val apkFilePath: String,
        val needsInstallPermission: Boolean = false
    ) : AppUpdateCheckState()

    data class UpToDate(
        val versionName: String,
        val versionCode: Int
    ) : AppUpdateCheckState()

    data class Error(
        val message: String,
        val info: RemoteUpdateInfo? = null
    ) : AppUpdateCheckState()
}

data class ApkDownloadProgress(
    val downloadedBytes: Long,
    val totalBytes: Long,
    val progress: Float,
    val completedFilePath: String? = null
)

object UpdateJsonParser {

    fun parseUpdateJson(rawJson: String): RemoteUpdateInfo? {
        val trimmed = rawJson.trim()
        if (!trimmed.startsWith("{")) return null
        return runCatching {
            val obj = JSONObject(trimmed)
            val versionCode = obj.optIntCompat(
                "versionCode",
                "latestVersionCode",
                "version_code",
                "code",
                "build"
            )
            val versionName = obj.optStringCompat(
                "versionName",
                "latestVersion",
                "version_name",
                "version",
                "tag_name",
                "tag"
            ).trim()

            if (versionCode <= 0 && versionName.isBlank()) return@runCatching null

            val rawApkUrl = obj.optStringCompat(
                "apkUrl",
                "downloadUrl",
                "apk_url",
                "download_url",
                "apk",
                "url"
            ).trim()

            val normalizedApkUrl = normalizeDirectUrl(rawApkUrl)
            val releaseNotes = obj.optStringCompat(
                "releaseNotes",
                "changelog",
                "notes",
                "whatsNew",
                "whats_new",
                "message",
                "description"
            ).trim()

            val forceUpdate = obj.optBooleanCompat("forceUpdate", "mandatory", "force")

            val effectiveVersionName = versionName.ifBlank {
                if (versionCode > 0) versionCode.toString() else "1.0"
            }

            RemoteUpdateInfo(
                versionCode = versionCode,
                versionName = effectiveVersionName.removePrefix("v").removePrefix("V"),
                apkUrl = normalizedApkUrl,
                releaseNotes = releaseNotes,
                forceUpdate = forceUpdate
            )
        }.getOrNull()
    }

    fun extractApkAssetUrlFromReleaseJson(rawReleaseJson: String): String? {
        val trimmed = rawReleaseJson.trim()
        if (!trimmed.startsWith("{")) return null
        return runCatching {
            val obj = JSONObject(trimmed)
            val assets = obj.optJSONArray("assets") ?: return@runCatching null
            var fallbackUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "").trim().lowercase()
                val downloadUrl = asset.optString("browser_download_url", "").trim()
                if (!isHttpUrl(downloadUrl)) continue
                if (name.endsWith(".apk") || downloadUrl.lowercase().contains(".apk")) {
                    // Prefer universal / release APK if multiple APKs exist
                    if (name.contains("release") || fallbackUrl == null) {
                        fallbackUrl = downloadUrl
                    }
                    if (name.contains("release")) break
                }
            }
            fallbackUrl
        }.getOrNull()
    }

    fun parseLatestReleaseJson(rawReleaseJson: String): RemoteUpdateInfo? {
        val trimmed = rawReleaseJson.trim()
        if (!trimmed.startsWith("{")) return null
        return runCatching {
            val obj = JSONObject(trimmed)
            val apkUrl = extractApkAssetUrlFromReleaseJson(trimmed) ?: return@runCatching null
            val tagName = obj.optString("tag_name", "").trim()
            val releaseName = obj.optString("name", "").trim()
            val rawVer = tagName.ifBlank { releaseName }.removePrefix("v").removePrefix("V").trim()
            if (rawVer.isBlank()) return@runCatching null

            val body = obj.optString("body", "").trim()
            val codeMatch = Regex("""versionCode\s*[:=]\s*(\d+)""", RegexOption.IGNORE_CASE).find(body)
            val parsedCode = codeMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

            RemoteUpdateInfo(
                versionCode = parsedCode,
                versionName = rawVer,
                apkUrl = apkUrl,
                releaseNotes = body,
                forceUpdate = false
            )
        }.getOrNull()
    }

    fun isNewerThanInstalled(
        remote: RemoteUpdateInfo,
        installedVersionCode: Int,
        installedVersionName: String
    ): Boolean {
        if (remote.versionCode > 0) {
            if (remote.versionCode > installedVersionCode) return true
            if (remote.versionCode < installedVersionCode) return false
        }
        return compareSemanticVersions(remote.versionName, installedVersionName) > 0
    }

    fun compareSemanticVersions(remoteName: String, localName: String): Int {
        val remoteParts = parseVersionParts(remoteName)
        val localParts = parseVersionParts(localName)
        if (remoteParts.isEmpty() || localParts.isEmpty()) return 0
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r.compareTo(l)
        }
        return 0
    }

    fun isDirectApkDownloadUrl(url: String): Boolean {
        if (!isHttpUrl(url)) return false
        val lower = url.lowercase()
        // A GitHub releases /tag/ or repo root HTML page is NOT a direct APK download
        if (lower.contains("github.com/") &&
            (lower.contains("/releases/tag/") || lower.endsWith("/releases") || lower.endsWith("/releases/latest"))
        ) {
            return false
        }
        return lower.contains(".apk") || lower.contains("/releases/download/") || lower.contains("/releases/latest/download/")
    }

    fun extractTagFromReleaseUrl(url: String): String? {
        val marker = "/releases/tag/"
        val idx = url.indexOf(marker, ignoreCase = true)
        if (idx < 0) return null
        return url.substring(idx + marker.length).substringBefore('?').substringBefore('/').trim()
            .takeIf { it.isNotBlank() }
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val clean = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-')
            .substringBefore('+')
        if (clean.isBlank()) return emptyList()
        return clean.split('.')
            .mapNotNull { seg ->
                val digits = seg.takeWhile { it.isDigit() }
                digits.toIntOrNull()
            }
    }

    private fun normalizeDirectUrl(url: String): String {
        if (url.isBlank()) return ""
        val trimmed = url.trim()
        // Convert github.com/owner/repo/blob/branch/path to raw.githubusercontent.com if accidentally put in update.json
        val regex = Regex("""^https?://github\.com/([^/]+)/([^/]+)/blob/([^/]+)/(.+)$""", RegexOption.IGNORE_CASE)
        val match = regex.matchEntire(trimmed)
        if (match != null) {
            val (owner, repo, branch, path) = match.destructured
            return "https://raw.githubusercontent.com/$owner/$repo/$branch/$path"
        }
        return trimmed
    }

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)

    private fun JSONObject.optIntCompat(vararg keys: String): Int {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                val value = opt(k)
                when (value) {
                    is Number -> return value.toInt()
                    is String -> value.trim().toIntOrNull()?.let { return it }
                }
            }
        }
        return 0
    }

    private fun JSONObject.optStringCompat(vararg keys: String): String {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                val s = optString(k, "").trim()
                if (s.isNotEmpty() && !s.equals("null", ignoreCase = true)) {
                    return s
                }
            }
        }
        return ""
    }

    private fun JSONObject.optBooleanCompat(vararg keys: String): Boolean {
        for (k in keys) {
            if (has(k) && !isNull(k)) {
                return optBoolean(k, false)
            }
        }
        return false
    }
}
