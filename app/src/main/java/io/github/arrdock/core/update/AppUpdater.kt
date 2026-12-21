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
import kotlinx.coroutines.CancellationException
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
 * GitHub Releases update checker with fail-closed SHA-256 verification.
 * In-app APK download & install is enabled only on the `github` flavor; `fdroid` builds keep updates to F-Droid.
 */
class AppUpdater {
    private val json = NetworkFactory.json
    private val metadataClient = NetworkFactory.createClient(
        allowSelfSignedTls = false,
        timeoutSeconds = 20,
        connectTimeoutSeconds = 10
    )
    private val downloadClient = NetworkFactory.createClient(
        allowSelfSignedTls = false,
        timeoutSeconds = 120,
        connectTimeoutSeconds = 15
    )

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

        try {
            metadataClient.newCall(request).execute().use { resp ->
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
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "Failed to check for updates")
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

        // Fail closed: refuse to install without SHA256SUMS.txt + exact asset filename.
        if (checksumsUrl.isNullOrBlank() || expectedFileName.isNullOrBlank()) {
            return@withContext ApiResult.Error("Missing SHA256SUMS.txt metadata; refusing unverified APK install.")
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

        val expectedHash = fetchExpectedSha256(checksumsUrl, expectedFileName)
            ?: return@withContext ApiResult.Error("Could not verify SHA-256 checksum from release; update aborted.")

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "arrdock-update.apk")

        try {
            targetFile.delete()
            val request = Request.Builder().url(downloadUrl).get().build()
            downloadClient.newCall(request).execute().use { resp ->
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

            val actualHash = sha256Hex(targetFile)
            if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                targetFile.delete()
                return@withContext ApiResult.Error("APK SHA-256 checksum mismatch! Update aborted.")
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
        } catch (ce: CancellationException) {
            targetFile.delete()
            throw ce
        } catch (e: Exception) {
            targetFile.delete()
            ApiResult.Error(e.message ?: "Failed to download/install update")
        }
    }

    internal fun parseSha256Line(checksumsBody: String, fileName: String): String? {
        for (rawLine in checksumsBody.lineSequence()) {
            val parts = rawLine.trim().split(Regex("\\s+"))
            if (parts.size < 2) continue
            val hash = parts[0]
            val candidateName = parts[1].removePrefix("*")
            if (candidateName == fileName && hash.length == 64 && hash.all { it.isLetterOrDigit() }) {
                return hash.lowercase()
            }
        }
        return null
    }

    private fun fetchExpectedSha256(checksumsUrl: String, fileName: String): String? = try {
        val req = Request.Builder().url(checksumsUrl).get().build()
        metadataClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            parseSha256Line(resp.body?.string().orEmpty(), fileName)
        }
    } catch (ce: CancellationException) {
        throw ce
    } catch (_: Exception) {
        null
    }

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
        val (candCore, candPre) = splitSemVer(candidate)
        val (curCore, curPre) = splitSemVer(current)

        val maxLen = maxOf(candCore.size, curCore.size)
        for (i in 0 until maxLen) {
            val c = candCore.getOrElse(i) { 0 }
            val cur = curCore.getOrElse(i) { 0 }
            if (c != cur) return c > cur
        }

        // Core versions equal: stable release > pre-release.
        if (candPre == null && curPre == null) return false
        if (candPre == null) return true
        if (curPre == null) return false

        val cParts = candPre.split(".")
        val curParts = curPre.split(".")
        val maxPre = maxOf(cParts.size, curParts.size)
        for (i in 0 until maxPre) {
            val cp = cParts.getOrNull(i) ?: return false
            val curp = curParts.getOrNull(i) ?: return true
            val ci = cp.toIntOrNull()
            val curi = curp.toIntOrNull()
            if (ci != null && curi != null) {
                if (ci != curi) return ci > curi
            } else if (cp != curp) {
                return cp > curp
            }
        }
        return false
    }

    private fun splitSemVer(version: String): Pair<List<Int>, String?> {
        val clean = version.trim().trimStart('v', 'V').substringBefore('+')
        val dashIdx = clean.indexOf('-')
        val coreStr = if (dashIdx >= 0) clean.substring(0, dashIdx) else clean
        val preStr = if (dashIdx >= 0) clean.substring(dashIdx + 1).takeIf { it.isNotBlank() } else null
        val core = coreStr.split(".").mapNotNull { it.toIntOrNull() }
        return core to preStr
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
