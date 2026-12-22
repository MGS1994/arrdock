package io.github.arrdock.data.qbittorrent

import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.model.TorrentDetails
import io.github.arrdock.core.model.TorrentItem
import io.github.arrdock.core.model.TorrentTrackerInfo
import io.github.arrdock.core.model.TransferSummary
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class QBittorrentRepository {
    private val json = NetworkFactory.json

    private fun executeWithFallback(
        config: ServiceConfig,
        path: String,
        stopOnAuthError: Boolean = true,
        buildRequest: (base: String, fullUrl: String) -> Request
    ): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("qBittorrent URL is empty")
        val urls = NetworkFactory.orderedUrls(ServiceType.QBITTORRENT.name, candidates)
        val connectTimeout = if (urls.size > 1) 2L else 10L
        var lastError: ApiResult.Error = ApiResult.Error("Network error")
        for (base in urls) {
            val start = System.currentTimeMillis()
            val result = runCatching {
                val client = NetworkFactory.createClient(
                    allowSelfSignedTls = config.allowSelfSignedTls,
                    timeoutSeconds = 10L,
                    connectTimeoutSeconds = connectTimeout
                )
                client.newCall(buildRequest(base, "$base$path")).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) ApiResult.Success(body, elapsed)
                    else ApiResult.Error("qBittorrent HTTP ${resp.code}", resp.code)
                }
            }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
            if (result is ApiResult.Success) {
                NetworkFactory.markWorkingUrl(ServiceType.QBITTORRENT.name, base)
                return result
            }
            lastError = result as ApiResult.Error
            if (stopOnAuthError && (lastError.code == 401 || lastError.code == 403)) {
                NetworkFactory.markWorkingUrl(ServiceType.QBITTORRENT.name, base)
                return lastError
            }
        }
        return lastError
    }

    private fun login(config: ServiceConfig): ApiResult<Unit> {
        val body = FormBody.Builder()
            .add("username", config.username)
            .add("password", config.password)
            .build()
        return when (val res = executeWithFallback(config, "/api/v2/auth/login") { base, fullUrl ->
            Request.Builder()
                .url(fullUrl)
                .addHeader("Referer", base)
                .post(body)
                .build()
        }) {
            is ApiResult.Success -> {
                // qBittorrent WebUI v2 returns literally "Ok." on valid authentication.
                if (res.data.trim() == "Ok.") ApiResult.Success(Unit)
                else ApiResult.Error("Unexpected qBittorrent login response: ${res.data.trim().take(60)}")
            }
            is ApiResult.Error -> res
        }
    }

    private fun getWithAuth(config: ServiceConfig, path: String): ApiResult<String> {
        val first = rawGet(config, path)
        if (first is ApiResult.Error && first.code == 403 && config.username.isNotBlank()) {
            val auth = login(config)
            if (auth is ApiResult.Success) {
                return rawGet(config, path)
            }
            return ApiResult.Error((auth as ApiResult.Error).message, auth.code)
        }
        return first
    }

    private fun rawGet(config: ServiceConfig, path: String): ApiResult<String> =
        executeWithFallback(config, path) { _, fullUrl ->
            Request.Builder().url(fullUrl).get().build()
        }

    private fun postForm(config: ServiceConfig, path: String, fields: Map<String, String>): ApiResult<String> {
        fun executeOnce(): ApiResult<String> {
            val form = FormBody.Builder().apply {
                fields.forEach { (k, v) -> add(k, v) }
            }.build()
            return executeWithFallback(config, path) { base, fullUrl ->
                Request.Builder()
                    .url(fullUrl)
                    .addHeader("Referer", base)
                    .post(form)
                    .build()
            }
        }

        val first = executeOnce()
        if (first is ApiResult.Error && first.code == 403 && config.username.isNotBlank()) {
            val auth = login(config)
            if (auth is ApiResult.Success) return executeOnce()
        }
        return first
    }

    suspend fun ping(config: ServiceConfig): ServiceHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ServiceHealth(ServiceType.QBITTORRENT, configured = false, online = false)
        }
        when (val res = getWithAuth(config, "/api/v2/app/version")) {
            is ApiResult.Success -> ServiceHealth(
                type = ServiceType.QBITTORRENT,
                configured = true,
                online = true,
                latencyMs = res.latencyMs,
                version = res.data.trim()
            )
            is ApiResult.Error -> ServiceHealth(
                type = ServiceType.QBITTORRENT,
                configured = true,
                online = false,
                error = res.message
            )
        }
    }

    suspend fun getTorrents(config: ServiceConfig): List<TorrentItem> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext emptyList()
        when (val res = getWithAuth(config, "/api/v2/torrents/info?sort=added_on&reverse=true")) {
            is ApiResult.Success -> runCatching {
                json.decodeFromString<List<QBitTorrentDto>>(res.data).map {
                    TorrentItem(
                        hash = it.hash,
                        name = it.name,
                        state = it.state,
                        progress = it.progress.toFloat().coerceIn(0f, 1f),
                        dlSpeed = it.dlspeed,
                        ulSpeed = it.upspeed,
                        etaSeconds = it.eta,
                        sizeBytes = it.size,
                        ratio = it.ratio,
                        seeds = it.numSeeds,
                        leechers = it.numLeechs,
                        category = it.category,
                        savePath = it.savePath
                    )
                }
            }.getOrDefault(emptyList())
            is ApiResult.Error -> emptyList()
        }
    }

    suspend fun getTransferSummary(config: ServiceConfig, torrents: List<TorrentItem>): TransferSummary =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext TransferSummary()
            val transfer = when (val res = getWithAuth(config, "/api/v2/transfer/info")) {
                is ApiResult.Success -> runCatching { json.decodeFromString<QBitTransferInfoDto>(res.data) }.getOrNull()
                is ApiResult.Error -> null
            }
            val altSpeed = when (val res = getWithAuth(config, "/api/v2/transfer/speedLimitsMode")) {
                is ApiResult.Success -> res.data.trim() == "1"
                is ApiResult.Error -> false
            }
            val paused = torrents.count { it.isPaused }
            TransferSummary(
                dlSpeedBytesPerSec = transfer?.dlInfoSpeed ?: torrents.sumOf { it.dlSpeed },
                ulSpeedBytesPerSec = transfer?.upInfoSpeed ?: torrents.sumOf { it.ulSpeed },
                altSpeedEnabled = altSpeed,
                activeDownloading = torrents.count { it.isDownloading },
                activeSeeding = torrents.count { it.isSeeding },
                pausedCount = paused,
                stalledCount = torrents.count { it.isStalled },
                allPaused = torrents.isNotEmpty() && paused == torrents.size
            )
        }

    suspend fun toggleAltSpeed(config: ServiceConfig): ApiResult<Unit> = withContext(Dispatchers.IO) {
        when (val res = postForm(config, "/api/v2/transfer/toggleSpeedLimitsMode", emptyMap())) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }

    /**
     * Supports both qBittorrent 4.x (/pause, /resume) and 5.x (/stop, /start).
     */
    suspend fun setPaused(config: ServiceConfig, hashes: String, pause: Boolean): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val primaryPath = if (pause) "/api/v2/torrents/stop" else "/api/v2/torrents/start"
            val legacyPath = if (pause) "/api/v2/torrents/pause" else "/api/v2/torrents/resume"
            val primary = postForm(config, primaryPath, mapOf("hashes" to hashes))
            if (primary is ApiResult.Success) return@withContext ApiResult.Success(Unit)
            when (val legacy = postForm(config, legacyPath, mapOf("hashes" to hashes))) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> legacy
            }
        }

    suspend fun reannounce(config: ServiceConfig, hash: String): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = postForm(config, "/api/v2/torrents/reannounce", mapOf("hashes" to hash))) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun deleteTorrent(config: ServiceConfig, hash: String, deleteFiles: Boolean): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = postForm(
                config,
                "/api/v2/torrents/delete",
                mapOf("hashes" to hash, "deleteFiles" to deleteFiles.toString())
            )) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun getTorrentDetails(config: ServiceConfig, hash: String): ApiResult<TorrentDetails> =
        withContext(Dispatchers.IO) {
            val props = when (val res = getWithAuth(config, "/api/v2/torrents/properties?hash=$hash")) {
                is ApiResult.Success -> runCatching { json.decodeFromString<QBitPropsDto>(res.data) }.getOrNull()
                is ApiResult.Error -> return@withContext res
            }
            val trackers = when (val res = getWithAuth(config, "/api/v2/torrents/trackers?hash=$hash")) {
                is ApiResult.Success -> runCatching {
                    json.decodeFromString<List<QBitTrackerDto>>(res.data)
                        .filter { it.url.startsWith("http", ignoreCase = true) || it.url.startsWith("udp", ignoreCase = true) }
                        .take(10)
                        .map {
                            TorrentTrackerInfo(
                                url = it.url,
                                status = when (it.status) {
                                    2 -> "Working"
                                    3 -> "Updating"
                                    4 -> "Error"
                                    else -> "Disabled"
                                },
                                peers = it.numPeers.coerceAtLeast(0)
                            )
                        }
                }.getOrDefault(emptyList())
                is ApiResult.Error -> emptyList()
            }
            val info = when (val res = getWithAuth(config, "/api/v2/torrents/info?hashes=$hash")) {
                is ApiResult.Success -> runCatching { json.decodeFromString<List<QBitSeqDto>>(res.data).firstOrNull() }.getOrNull()
                is ApiResult.Error -> null
            }
            ApiResult.Success(
                TorrentDetails(
                    hash = hash,
                    dlLimitBytesPerSec = props?.dlLimit ?: 0L,
                    ulLimitBytesPerSec = props?.upLimit ?: 0L,
                    sequentialDownload = info?.seqDl == true,
                    trackers = trackers
                )
            )
        }

    suspend fun toggleSequentialDownload(config: ServiceConfig, hash: String): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = postForm(config, "/api/v2/torrents/toggleSequentialDownload", mapOf("hashes" to hash))) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun setTorrentDlLimit(config: ServiceConfig, hash: String, limitBytesPerSec: Long): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = postForm(
                config,
                "/api/v2/torrents/setDownloadLimit",
                mapOf("hashes" to hash, "limit" to limitBytesPerSec.coerceAtLeast(0L).toString())
            )) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun setTorrentUlLimit(config: ServiceConfig, hash: String, limitBytesPerSec: Long): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = postForm(
                config,
                "/api/v2/torrents/setUploadLimit",
                mapOf("hashes" to hash, "limit" to limitBytesPerSec.coerceAtLeast(0L).toString())
            )) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun setCategory(config: ServiceConfig, hashes: String, category: String): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = postForm(
                config,
                "/api/v2/torrents/setCategory",
                mapOf("hashes" to hashes, "category" to category)
            )) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun setLocation(config: ServiceConfig, hashes: String, location: String): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = postForm(
                config,
                "/api/v2/torrents/setLocation",
                mapOf("hashes" to hashes, "location" to location)
            )) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun addMagnet(config: ServiceConfig, magnetUrl: String, category: String = ""): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val fields = mutableMapOf("urls" to magnetUrl)
            if (category.isNotBlank()) fields["category"] = category
            when (val res = postForm(config, "/api/v2/torrents/add", fields)) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun addTorrentFile(
        config: ServiceConfig,
        fileName: String,
        bytes: ByteArray,
        category: String = ""
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("qBittorrent is not configured")
        val safeName = if (fileName.endsWith(".torrent", ignoreCase = true)) fileName else "$fileName.torrent"
        fun executeOnce(): ApiResult<String> {
            val mediaType = "application/x-bittorrent".toMediaType()
            val multipart = okhttp3.MultipartBody.Builder()
                .setType(okhttp3.MultipartBody.FORM)
                .addFormDataPart(
                    "torrents",
                    safeName,
                    bytes.toRequestBody(mediaType)
                )
                .apply {
                    if (category.isNotBlank()) addFormDataPart("category", category)
                }
                .build()
            return executeWithFallback(config, "/api/v2/torrents/add") { base, fullUrl ->
                Request.Builder()
                    .url(fullUrl)
                    .addHeader("Referer", base)
                    .post(multipart)
                    .build()
            }
        }
        val first = executeOnce()
        val finalRes = if (first is ApiResult.Error && first.code == 403 && config.username.isNotBlank()) {
            val auth = login(config)
            if (auth is ApiResult.Success) executeOnce() else ApiResult.Error((auth as ApiResult.Error).message, auth.code)
        } else first
        when (finalRes) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> finalRes
        }
    }

    suspend fun getGlobalLimits(config: ServiceConfig): io.github.arrdock.core.model.GlobalSpeedLimits =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext io.github.arrdock.core.model.GlobalSpeedLimits()
            val dl = when (val res = getWithAuth(config, "/api/v2/transfer/downloadLimit")) {
                is ApiResult.Success -> res.data.trim().toLongOrNull() ?: 0L
                is ApiResult.Error -> 0L
            }
            val ul = when (val res = getWithAuth(config, "/api/v2/transfer/uploadLimit")) {
                is ApiResult.Success -> res.data.trim().toLongOrNull() ?: 0L
                is ApiResult.Error -> 0L
            }
            io.github.arrdock.core.model.GlobalSpeedLimits(dlLimitBytesPerSec = dl, ulLimitBytesPerSec = ul)
        }

    suspend fun setGlobalDownloadLimit(config: ServiceConfig, bytesPerSec: Long): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = postForm(
                config,
                "/api/v2/transfer/setDownloadLimit",
                mapOf("limit" to bytesPerSec.coerceAtLeast(0L).toString())
            )) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun setGlobalUploadLimit(config: ServiceConfig, bytesPerSec: Long): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = postForm(
                config,
                "/api/v2/transfer/setUploadLimit",
                mapOf("limit" to bytesPerSec.coerceAtLeast(0L).toString())
            )) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    @Serializable
    private data class QBitPropsDto(
        @SerialName("dl_limit") val dlLimit: Long = 0L,
        @SerialName("up_limit") val upLimit: Long = 0L
    )

    @Serializable
    private data class QBitSeqDto(
        @SerialName("seq_dl") val seqDl: Boolean = false
    )

    @Serializable
    private data class QBitTrackerDto(
        val url: String = "",
        val status: Int = 0,
        @SerialName("num_peers") val numPeers: Int = 0
    )

    @Serializable
    private data class QBitTransferInfoDto(
        @SerialName("dl_info_speed") val dlInfoSpeed: Long = 0L,
        @SerialName("up_info_speed") val upInfoSpeed: Long = 0L
    )

    @Serializable
    private data class QBitTorrentDto(
        val hash: String = "",
        val name: String = "",
        val state: String = "",
        val progress: Double = 0.0,
        val dlspeed: Long = 0L,
        val upspeed: Long = 0L,
        val eta: Long = 0L,
        val size: Long = 0L,
        val ratio: Double = 0.0,
        @SerialName("num_seeds") val numSeeds: Int = 0,
        @SerialName("num_leechs") val numLeechs: Int = 0,
        val category: String = "",
        @SerialName("save_path") val savePath: String = ""
    )
}
