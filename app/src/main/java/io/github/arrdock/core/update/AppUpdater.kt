package io.github.arrdock.core.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.arrdock.BuildConfig
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

data class UpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val htmlUrl: String,
    val apkDownloadUrl: String?,
    val apkFileName: String? = null,
    val checksumsUrl: String? = null,
    val isNewer: Boolean
)

/**
 * Opt-in GitHub Releases update checker.
 * Never runs automatically in the background (zero telemetry / zero unsolicited traffic).
 * In-app APK download & install is enabled only on the `github` flavor; `fdroid` builds keep updates to F-Droid.
 */
class AppUpdater {
    private val json = NetworkFactory.json
    private val client = NetworkFactory.createClient(allowSelfSignedTls = false, timeoutSeconds = 20)

    suspend fun checkForUpdate(
        githubRepo: String = BuildConfig.GITHUB_REPO,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): ApiResult<UpdateInfo> = withContext(Dispatchers.IO) {
        val url = "https://api.github.com/repos/$githubRepo/releases/latest"
        val request = Request.Builder()
            .url(url)
            .addHeader("Accept", "application/vnd.github+json")
            .addHeader("User-Agent", "ArrDock/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        runCatching {
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error("GitHub API HTTP ${resp.code}", resp.code)
                }
                val body = resp.body?.string().orEmpty()
                val dto = json.decodeFromString<GitHubReleaseDto>(body)
                val latestVersion = dto.tagName.trimStart('v', 'V')
                val apkAsset = dto.assets.firstOrNull {
                    it.name.endsWith(".apk", ignoreCase = true) &&
                        (it.name.contains("github", ignoreCase = true) || !it.name.contains("fdroid", ignoreCase = true))
                }
                val checksumsAsset = dto.assets.firstOrNull {
                    it.name.equals("SHA256SUMS.txt", ignoreCase = true)
                }
                ApiResult.Success(
                    UpdateInfo(
                        tagName = dto.tagName,
                        versionName = latestVersion,
                        releaseNotes = dto.body.orEmpty(),
                        htmlUrl = dto.htmlUrl,
                        apkDownloadUrl = apkAsset?.browserDownloadUrl,
                        apkFileName = apkAsset?.name,
                        checksumsUrl = checksumsAsset?.browserDownloadUrl,
                        isNewer = isVersionNewer(latestVersion, currentVersion)
                    )
                )
            }
        }.getOrElse {
            ApiResult.Error(it.message ?: "Failed to check for updates")
        }
    }

    suspend fun downloadAndInstallApk(
        context: Context,
        downloadUrl: String,
        expectedFileName: String? = null,
        checksumsUrl: String? = null,
        onProgress: (Float) -> Unit
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!BuildConfig.SELF_UPDATE_ENABLED) {
            return@withContext ApiResult.Error("In-app APK install is disabled in the F-Droid flavor.")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(permIntent)
            return@withContext ApiResult.Error("Grant 'Install unknown apps' permission and tap Update again.")
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "arrdock-update.apk")

        runCatching {
            val request = Request.Builder().url(downloadUrl).get().build()
            client.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext ApiResult.Error("APK download HTTP ${resp.code}", resp.code)
                }
                val body = resp.body ?: return@withContext ApiResult.Error("Empty APK response")
                val total = body.contentLength()
                var downloaded = 0L
                body.byteStream().use { input ->
                    targetFile.outputStream().use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (total > 0L) {
                                onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }

            if (!checksumsUrl.isNullOrBlank() && !expectedFileName.isNullOrBlank()) {
                val expectedHash = fetchExpectedSha256(checksumsUrl, expectedFileName)
                if (expectedHash != null) {
                    val actualHash = sha256Hex(targetFile)
                    if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                        targetFile.delete()
                        return@withContext ApiResult.Error("APK SHA-256 checksum mismatch! Update aborted.")
                    }
                }
            }

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                targetFile
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApiResult.Success(Unit)
        }.getOrElse {
            ApiResult.Error(it.message ?: "Failed to download/install update")
        }
    }

    private fun fetchExpectedSha256(checksumsUrl: String, fileName: String): String? = runCatching {
        val req = Request.Builder().url(checksumsUrl).get().build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val lines = resp.body?.string().orEmpty().lineSequence()
            lines.firstOrNull { it.trim().endsWith(fileName) }
                ?.trim()
                ?.split(Regex("\\s+"))
                ?.firstOrNull()
                ?.takeIf { it.length == 64 }
        }
    }.getOrNull()

    private fun sha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                digest.update(buf, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    internal fun isVersionNewer(candidate: String, current: String): Boolean {
        val cParts = candidate.split(".", "-").mapNotNull { it.toIntOrNull() }
        val curParts = current.split(".", "-").mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(cParts.size, curParts.size)
        for (i in 0 until maxLen) {
            val c = cParts.getOrElse(i) { 0 }
            val cur = curParts.getOrElse(i) { 0 }
            if (c != cur) return c > cur
        }
        return false
    }

    @Serializable
    private data class GitHubReleaseDto(
        @SerialName("tag_name") val tagName: String = "",
        val body: String? = null,
        @SerialName("html_url") val htmlUrl: String = "",
        val assets: List<GitHubAssetDto> = emptyList()
    )

    @Serializable
    private data class GitHubAssetDto(
        val name: String = "",
        @SerialName("browser_download_url") val browserDownloadUrl: String = ""
    )
}
