package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ChangelogEntry(
    val version: String,
    val date: String,
    val notes: List<String>
)

enum class UpdateCheckFrequency(
    val label: String,
    val subtitle: String,
    val intervalMs: Long
) {
    DAILY(
        label = "Einmal pro Tag (Standard)",
        subtitle = "Prüft automatisch beim App-Start, wenn der letzte Check ≥ 24 Std. her ist",
        intervalMs = 24L * 60L * 60L * 1000L
    ),
    EVERY_LAUNCH(
        label = "Bei jedem App-Start",
        subtitle = "Prüft bei wirklich jedem Öffnen der App auf ein neues Release",
        intervalMs = 0L
    ),
    WEEKLY(
        label = "Einmal pro Woche",
        subtitle = "Prüft alle 7 Tage automatisch beim App-Start",
        intervalMs = 7L * 24L * 60L * 60L * 1000L
    ),
    MANUAL_ONLY(
        label = "Nur manuell",
        subtitle = "Keine automatische Prüfung – nur über den Button in den Update-Einstellungen",
        intervalMs = Long.MAX_VALUE
    )
}

data class ReleaseInfo(
    val version: String,
    val tagName: String,
    val title: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String?,
    val apkSizeBytes: Long
)

sealed interface UpdateStatus {
    data object Idle : UpdateStatus
    data object Checking : UpdateStatus
    data class UpToDate(val checkedAt: Long) : UpdateStatus
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateStatus
    data class Downloading(
        val release: ReleaseInfo,
        val progressPercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : UpdateStatus
    data class ReadyToInstall(val release: ReleaseInfo, val apkFile: File) : UpdateStatus
    data class NeedsInstallPermission(val release: ReleaseInfo, val apkFile: File) : UpdateStatus
    data class Error(val message: String) : UpdateStatus
}

enum class InstallLaunchResult {
    LAUNCHED,
    NEEDS_PERMISSION,
    FAILED
}

@JsonClass(generateAdapter = true)
internal data class GitHubReleaseDto(
    @Json(name = "tag_name") val tagName: String = "",
    val name: String? = null,
    val body: String? = null,
    @Json(name = "html_url") val htmlUrl: String = "",
    val assets: List<GitHubAssetDto> = emptyList()
)

@JsonClass(generateAdapter = true)
internal data class GitHubAssetDto(
    val name: String = "",
    @Json(name = "browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0L
)

class UpdatePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "feltstack_updates",
        Context.MODE_PRIVATE
    )

    fun getFrequency(): UpdateCheckFrequency {
        val raw = prefs.getString(KEY_FREQUENCY, UpdateCheckFrequency.DAILY.name)
        return runCatching { UpdateCheckFrequency.valueOf(raw ?: "") }
            .getOrDefault(UpdateCheckFrequency.DAILY)
    }

    fun setFrequency(frequency: UpdateCheckFrequency) {
        prefs.edit().putString(KEY_FREQUENCY, frequency.name).apply()
    }

    fun getLastCheckTimestamp(): Long = prefs.getLong(KEY_LAST_CHECK, 0L)

    fun setLastCheckTimestamp(timestamp: Long) {
        prefs.edit().putLong(KEY_LAST_CHECK, timestamp).apply()
    }

    fun getGithubRepo(): String {
        val stored = prefs.getString(KEY_GITHUB_REPO, null)?.trim()
        if (!stored.isNullOrBlank()) return stored
        return BuildConfig.GITHUB_REPO.trim().ifBlank { DEFAULT_GITHUB_REPO }
    }

    fun setGithubRepo(repo: String) {
        val normalized = normalizeRepoSlug(repo)
        prefs.edit().putString(KEY_GITHUB_REPO, normalized).apply()
    }

    fun shouldAutoCheckNow(now: Long = System.currentTimeMillis()): Boolean {
        if (getGithubRepo().isBlank()) return false
        val frequency = getFrequency()
        return when (frequency) {
            UpdateCheckFrequency.MANUAL_ONLY -> false
            UpdateCheckFrequency.EVERY_LAUNCH -> true
            UpdateCheckFrequency.DAILY,
            UpdateCheckFrequency.WEEKLY -> {
                val last = getLastCheckTimestamp()
                last == 0L || (now - last) >= frequency.intervalMs
            }
        }
    }

    companion object {
        private const val KEY_FREQUENCY = "update_check_frequency"
        private const val KEY_LAST_CHECK = "update_last_check_ts"
        private const val KEY_GITHUB_REPO = "update_github_repo"
        const val DEFAULT_GITHUB_REPO = "raphuchur/feltstack"

        fun normalizeRepoSlug(raw: String): String {
            val cleaned = raw.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .removePrefix("github.com/")
                .trim('/')
            return cleaned
        }
    }
}

object AppUpdateManager {
    val currentVersionName: String = BuildConfig.VERSION_NAME
    val currentVersionCode: Int = BuildConfig.VERSION_CODE

    val LOCAL_FALLBACK_CHANGELOG: List<ChangelogEntry> = listOf(
        ChangelogEntry(
            version = "1.2.1",
            date = "2026-12-07",
            notes = listOf(
                "GitHub-Actions-Build behoben: Wechsel auf JDK 21 und direkte Android-SDK-Lizenzannahme ohne das veraltete tools-Paket.",
                "Standard-Repository raphuchur/feltstack als Fallback für die In-App-Update-Prüfung hinterlegt."
            )
        ),
        ChangelogEntry(
            version = "1.2.0",
            date = "2026-12-07",
            notes = listOf(
                "Integrierte In-App-Update-Prüfung über GitHub Releases mit automatischem APK-Download, Fortschrittsanzeige und direkter Installation.",
                "Einstellbare Prüf-Frequenz beim App-Start (Standard: einmal pro Tag, optional bei jedem Start, wöchentlich oder nur manuell) sowie Änderungsverlauf in der App.",
                "GitHub-Vorbereitung mit automatischem Build- und Release-Workflow bei jedem Push sowie nutzerfreundlicher README mit Anleitung und Release-Links."
            )
        ),
        ChangelogEntry(
            version = "1.1.0",
            date = "2026-12-07",
            notes = listOf(
                "Erstveröffentlichung von FeltStack im Club-Filz-Design (Dunkelgrün & Warmgold).",
                "100 % lokale LAN-Synchronisation (Host-TCP-Server, NSD/mDNS + UDP-Discovery, IP/PIN-Beitritt und Auto-Reconnect).",
                "Zwei umschaltbare Spielmodi: Poker-Engine mit automatischen Side-Pots & Split-Pots sowie Freier Chip-Tracker.",
                "Host-gesteuerter Rebuy-Workflow, Snapshot-Undo, manuelle Stack-Korrektur und Event-Log.",
                "Zwei Tablet-Modi (Tisch-Board & Single-Tablet Pass-and-Play) sowie lokale Room-Speicherung für Presets und Historie."
            )
        )
    )

    private val REPO_REGEX = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")
    private val ALLOWED_HOSTS = setOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val releaseAdapter = moshi.adapter(GitHubReleaseDto::class.java)

    fun isValidRepoSlug(repo: String): Boolean = REPO_REGEX.matches(repo.trim())

    fun isAllowedGithubDownloadUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase() ?: return false
        return host in ALLOWED_HOSTS || host.endsWith(".githubusercontent.com")
    }

    /**
     * Compares two SemVer strings (e.g., "v1.3.0" vs "1.2.0").
     * Returns > 0 if [remoteVersion] is newer than [currentVersion].
     */
    fun compareSemVer(remoteVersion: String, currentVersion: String): Int {
        val r = parseSemVer(remoteVersion)
        val c = parseSemVer(currentVersion)
        for (i in 0 until 3) {
            if (r[i] != c[i]) return r[i].compareTo(c[i])
        }
        return 0
    }

    private fun parseSemVer(version: String): IntArray {
        val clean = version.trim().removePrefix("v").removePrefix("V").substringBefore("-")
        val parts = clean.split(".")
        return IntArray(3) { idx ->
            parts.getOrNull(idx)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        }
    }

    suspend fun fetchLatestRelease(repoSlug: String): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        val cleanRepo = UpdatePreferences.normalizeRepoSlug(repoSlug)
        if (!isValidRepoSlug(cleanRepo)) {
            return@withContext Result.failure(
                IllegalArgumentException("Ungültiges GitHub-Repository (Format: Benutzer/Repository)")
            )
        }

        val apiUrl = "https://api.github.com/repos/$cleanRepo/releases/latest"
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "FeltStack-Android/$currentVersionName")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                return@withContext Result.success(null)
            }
            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("GitHub-Abfrage fehlgeschlagen (HTTP $code)")
                )
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val dto = releaseAdapter.fromJson(body)
                ?: return@withContext Result.failure(IllegalStateException("Antwort konnte nicht gelesen werden"))

            val apkAsset = dto.assets
                .filter { it.name.endsWith(".apk", ignoreCase = true) }
                .sortedBy { it.name.contains("debug", ignoreCase = true) }
                .firstOrNull()

            val safeDownloadUrl = apkAsset?.browserDownloadUrl?.takeIf { isAllowedGithubDownloadUrl(it) }
            val safeHtmlUrl = dto.htmlUrl.takeIf { isAllowedGithubDownloadUrl(it) }
                ?: "https://github.com/$cleanRepo/releases"

            val normalizedVersion = dto.tagName.trim().removePrefix("v").removePrefix("V")
            val release = ReleaseInfo(
                version = normalizedVersion.ifBlank { dto.tagName },
                tagName = dto.tagName,
                title = dto.name?.takeIf { it.isNotBlank() } ?: "FeltStack ${dto.tagName}",
                releaseNotes = dto.body?.trim().orEmpty(),
                htmlUrl = safeHtmlUrl,
                apkDownloadUrl = safeDownloadUrl,
                apkFileName = apkAsset?.name,
                apkSizeBytes = apkAsset?.size ?: 0L
            )
            Result.success(release)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Keine Verbindung zu GitHub (offline?)", e))
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadReleaseApk(
        context: Context,
        release: ReleaseInfo,
        onProgress: (percent: Int, downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val initialUrl = release.apkDownloadUrl
            ?: return@withContext Result.failure(IllegalStateException("Dieses Release enthält keine APK-Datei."))

        if (!isAllowedGithubDownloadUrl(initialUrl)) {
            return@withContext Result.failure(IllegalArgumentException("Download-Quelle nicht erlaubt."))
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "feltstack-update.apk")
        val canonicalBase = updatesDir.canonicalPath + File.separator
        if (!targetFile.canonicalPath.startsWith(canonicalBase)) {
            return@withContext Result.failure(SecurityException("Ungültiger Zielpfad"))
        }

        var currentUrl = initialUrl
        var redirects = 0
        var connection: HttpURLConnection? = null

        try {
            while (true) {
                if (!isAllowedGithubDownloadUrl(currentUrl)) {
                    return@withContext Result.failure(SecurityException("Weiterleitung auf nicht erlaubten Host blockiert."))
                }
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "FeltStack-Android/$currentVersionName")
                }

                val status = connection.responseCode
                if (status in listOf(301, 302, 303, 307, 308)) {
                    val location = connection.getHeaderField("Location")
                        ?: return@withContext Result.failure(IllegalStateException("Fehlerhafte Weiterleitung"))
                    connection.disconnect()
                    connection = null
                    redirects++
                    if (redirects > 5) {
                        return@withContext Result.failure(IllegalStateException("Zu viele Weiterleitungen"))
                    }
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                if (status !in 200..299) {
                    return@withContext Result.failure(IllegalStateException("APK-Download fehlgeschlagen (HTTP $status)"))
                }
                break
            }

            val conn = connection ?: return@withContext Result.failure(IllegalStateException("Verbindung fehlgeschlagen"))
            val totalBytes = conn.contentLengthLong.takeIf { it > 0L } ?: release.apkSizeBytes
            if (targetFile.exists()) targetFile.delete()

            conn.inputStream.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var downloaded = 0L
                    var lastReportedPercent = -1
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val percent = if (totalBytes > 0L) {
                            ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                        } else 0
                        if (percent != lastReportedPercent) {
                            lastReportedPercent = percent
                            onProgress(percent, downloaded, totalBytes)
                        }
                    }
                    output.flush()
                    onProgress(100, downloaded, totalBytes.coerceAtLeast(downloaded))
                }
            }
            Result.success(targetFile)
        } catch (e: Exception) {
            runCatching { if (targetFile.exists()) targetFile.delete() }
            Result.failure(IllegalStateException("Download abgebrochen: ${e.message ?: "Netzwerkfehler"}", e))
        } finally {
            connection?.disconnect()
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesSettingsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchApkInstall(context: Context, apkFile: File): InstallLaunchResult {
        if (!apkFile.exists()) return InstallLaunchResult.FAILED
        if (!canInstallPackages(context)) return InstallLaunchResult.NEEDS_PERMISSION

        return runCatching {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.LAUNCHED
        }.getOrDefault(InstallLaunchResult.FAILED)
    }
}
