package io.github.arrdock.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File
import java.security.MessageDigest

/**
 * Lightweight, privacy-first poster loader using OkHttp + in-memory LruCache + bounded disk cache.
 * Zero extra dependencies (keeps ArrDock ~1.6 MB and F-Droid friendly).
 * Injects `X-Api-Key` only for self-hosted server URLs when provided.
 */
class PosterLoader(context: Context) {
    private val cacheDir = File(context.applicationContext.cacheDir, "posters").apply { mkdirs() }

    private val maxMemoryKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
    private val memCache = object : LruCache<String, Bitmap>((maxMemoryKb / 10).coerceAtLeast(4 * 1024)) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    suspend fun load(
        url: String,
        fallbackUrl: String? = null,
        apiKey: String? = null,
        allowSelfSignedTls: Boolean = false
    ): Bitmap? = withContext(Dispatchers.IO) {
        if (url.isBlank() && fallbackUrl.isNullOrBlank()) return@withContext null

        val primaryKey = sha256(url.ifBlank { fallbackUrl.orEmpty() })
        memCache.get(primaryKey)?.let { return@withContext it }

        val diskFile = File(cacheDir, "$primaryKey.img")
        if (diskFile.exists() && diskFile.length() > 0L) {
            decodeSampled(diskFile.readBytes())?.also {
                memCache.put(primaryKey, it)
                return@withContext it
            }
        }

        // 1. Try primary URL with X-Api-Key header (privacy-first local /api/v3/mediacover).
        var bytes: ByteArray? = if (url.isNotBlank()) {
            fetchBytes(url, apiKey, allowSelfSignedTls)
        } else null

        // 2. Retry local URL with ?apikey= query param (helps proxies/versions that drop header on images).
        if (bytes == null && url.isNotBlank() && !apiKey.isNullOrBlank() && !url.contains("apikey=", ignoreCase = true)) {
            val sep = if (url.contains("?")) "&" else "?"
            bytes = fetchBytes("$url${sep}apikey=$apiKey", null, allowSelfSignedTls)
        }

        // 3. Fall back to remoteUrl WITHOUT sending X-Api-Key (never leak API keys externally).
        if (bytes == null && !fallbackUrl.isNullOrBlank() && fallbackUrl != url) {
            bytes = fetchBytes(fallbackUrl, null, allowSelfSignedTls = false)
        }

        if (bytes == null) return@withContext null

        val bitmap = decodeSampled(bytes) ?: return@withContext null
        memCache.put(primaryKey, bitmap)
        runCatching {
            diskFile.writeBytes(bytes)
            pruneDiskCacheIfNeeded()
        }
        bitmap
    }

    private fun fetchBytes(
        url: String,
        apiKey: String?,
        allowSelfSignedTls: Boolean
    ): ByteArray? = runCatching {
        val client = NetworkFactory.createClient(allowSelfSignedTls, timeoutSeconds = 12)
        val reqBuilder = Request.Builder().url(url).get()
        if (!apiKey.isNullOrBlank()) {
            reqBuilder.addHeader("X-Api-Key", apiKey)
        }
        client.newCall(reqBuilder.build()).execute().use { resp ->
            if (!resp.isSuccessful) return@runCatching null
            resp.body?.bytes()
        }
    }.getOrNull()

    private fun decodeSampled(bytes: ByteArray, reqWidth: Int = 360, reqHeight: Int = 540): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (bounds.outHeight / sample > reqHeight * 2 || bounds.outWidth / sample > reqWidth * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) }.getOrNull()
    }

    fun clearCache() {
        memCache.evictAll()
        runCatching {
            cacheDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun pruneDiskCacheIfNeeded() {
        val files = cacheDir.listFiles() ?: return
        var total = files.sumOf { it.length() }
        if (total <= MAX_DISK_BYTES) return
        files.sortedBy { it.lastModified() }.forEach { file ->
            if (total <= MAX_DISK_BYTES / 2) return
            val len = file.length()
            if (file.delete()) total -= len
        }
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(24)
    }

    companion object {
        private const val MAX_DISK_BYTES = 40L * 1024L * 1024L // 40 MB cap
    }
}
