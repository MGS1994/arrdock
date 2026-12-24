package io.github.arrdock.data.jellyfin

import io.github.arrdock.core.model.JellyfinPulse
import io.github.arrdock.core.model.JellyfinRecentItem
import io.github.arrdock.core.model.JellyfinResumeItem
import io.github.arrdock.core.model.JellyfinSessionInfo
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class JellyfinRepository {
    private val json = NetworkFactory.json
    @Volatile private var cachedUserId: String? = null

    private fun get(config: ServiceConfig, path: String): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("Jellyfin URL is empty")
        val urls = NetworkFactory.orderedUrls(ServiceType.JELLYFIN.name, candidates)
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
                val request = Request.Builder()
                    .url("$base$path")
                    .addHeader(
                        "Authorization",
                        "MediaBrowser Client=\"ArrDock\", Device=\"Android\", DeviceId=\"arrdock-android\", Version=\"2.0.0\", Token=\"${config.apiKey}\""
                    )
                    .addHeader("X-Emby-Token", config.apiKey)
                    .get()
                    .build()
                client.newCall(request).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) ApiResult.Success(body, elapsed)
                    else ApiResult.Error("Jellyfin HTTP ${resp.code}", resp.code)
                }
            }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
            if (result is ApiResult.Success) {
                NetworkFactory.markWorkingUrl(ServiceType.JELLYFIN.name, base)
                return result
            }
            lastError = result as ApiResult.Error
            if (lastError.code == 401 || lastError.code == 403) {
                NetworkFactory.markWorkingUrl(ServiceType.JELLYFIN.name, base)
                return lastError
            }
        }
        return lastError
    }

    suspend fun ping(config: ServiceConfig): ServiceHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ServiceHealth(ServiceType.JELLYFIN, configured = false, online = false)
        }
        when (val res = get(config, "/System/Info")) {
            is ApiResult.Success -> {
                val info = runCatching { json.decodeFromString<JellyfinInfoDto>(res.data) }.getOrNull()
                ServiceHealth(
                    type = ServiceType.JELLYFIN,
                    configured = true,
                    online = true,
                    latencyMs = res.latencyMs,
                    version = info?.version
                )
            }
            is ApiResult.Error -> ServiceHealth(
                type = ServiceType.JELLYFIN,
                configured = true,
                online = false,
                error = res.message
            )
        }
    }

    private fun resolveUserId(config: ServiceConfig): String? {
        cachedUserId?.takeIf { it.isNotBlank() }?.let { return it }
        val res = get(config, "/Users")
        if (res is ApiResult.Success) {
            val users = runCatching { json.decodeFromString<List<JellyfinUserDto>>(res.data) }.getOrDefault(emptyList())
            val firstId = users.firstOrNull { !it.id.isNullOrBlank() }?.id
            if (!firstId.isNullOrBlank()) {
                cachedUserId = firstId
                return firstId
            }
        }
        return null
    }

    suspend fun getPulse(config: ServiceConfig): JellyfinPulse = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext JellyfinPulse()
        val counts = when (val res = get(config, "/Items/Counts")) {
            is ApiResult.Success -> runCatching { json.decodeFromString<JellyfinCountsDto>(res.data) }.getOrNull()
            is ApiResult.Error -> null
        }
        val sessions = when (val res = get(config, "/Sessions")) {
            is ApiResult.Success -> runCatching { json.decodeFromString<List<JellyfinSessionDto>>(res.data) }.getOrDefault(emptyList())
            is ApiResult.Error -> emptyList()
        }
        val activeSessions = sessions.mapNotNull { s ->
            val item = s.nowPlayingItem ?: return@mapNotNull null
            val title = buildString {
                if (!item.seriesName.isNullOrBlank()) append("${item.seriesName} — ")
                append(item.name.orEmpty())
            }.trim()
            if (title.isBlank()) return@mapNotNull null
            val pos = s.playState?.positionTicks
            val runtime = item.runTimeTicks
            val progress = if (pos != null && runtime != null && runtime > 0L) {
                (pos.toFloat() / runtime.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
            JellyfinSessionInfo(
                id = s.id.orEmpty(),
                userName = s.userName.orEmpty().ifBlank { "Unknown" },
                title = title,
                deviceName = s.deviceName.orEmpty().ifBlank { "Device" },
                client = s.client.orEmpty().ifBlank { "Jellyfin" },
                progress = progress,
                isPaused = s.playState?.isPaused == true,
                playMethod = s.playState?.playMethod
            )
        }
        val latest = when (val res = get(config, "/Items/Latest?Limit=5&Fields=ProductionYear")) {
            is ApiResult.Success -> runCatching {
                json.decodeFromString<List<JellyfinLatestDto>>(res.data).map { item ->
                    JellyfinRecentItem(
                        id = item.id,
                        name = buildString {
                            if (!item.seriesName.isNullOrBlank()) append("${item.seriesName} — ")
                            append(item.name.orEmpty())
                        }.trim().ifBlank { "Untitled" },
                        type = item.type.orEmpty().ifBlank { "Media" },
                        year = item.productionYear
                    )
                }
            }.getOrDefault(emptyList())
            is ApiResult.Error -> emptyList()
        }
        val resumeList = mutableListOf<JellyfinResumeItem>()
        val userId = resolveUserId(config)
        if (!userId.isNullOrBlank()) {
            when (val res = get(config, "/Users/$userId/Items/Resume?Limit=5&MediaTypes=Video")) {
                is ApiResult.Success -> {
                    val items = runCatching {
                        json.decodeFromString<JellyfinItemsEnvelopeDto>(res.data).items
                    }.getOrDefault(emptyList())
                    items.forEach { itItem ->
                        val itemId = itItem.id ?: return@forEach
                        val title = itItem.seriesName?.takeIf { s -> s.isNotBlank() } ?: itItem.name.orEmpty().ifBlank { "Untitled" }
                        val epCode = if (itItem.parentIndexNumber != null && itItem.indexNumber != null) {
                            "S${itItem.parentIndexNumber}E${itItem.indexNumber.toString().padStart(2, '0')} • ${itItem.name.orEmpty()}"
                        } else {
                            itItem.type.orEmpty().ifBlank { "Resume" }
                        }
                        val pct = itItem.userData?.playedPercentage?.let { p -> (p / 100.0).toFloat().coerceIn(0f, 1f) }
                        resumeList += JellyfinResumeItem(
                            id = itemId,
                            title = title,
                            subtitle = epCode.trim(),
                            type = itItem.type.orEmpty().ifBlank { "Video" },
                            progress = pct,
                            isNextUp = false
                        )
                    }
                }
                is ApiResult.Error -> Unit
            }
            if (resumeList.size < 6) {
                when (val res = get(config, "/Shows/NextUp?UserId=$userId&Limit=4")) {
                    is ApiResult.Success -> {
                        val items = runCatching {
                            json.decodeFromString<JellyfinItemsEnvelopeDto>(res.data).items
                        }.getOrDefault(emptyList())
                        items.forEach { itItem ->
                            val itemId = itItem.id ?: return@forEach
                            if (resumeList.any { r -> r.id == itemId }) return@forEach
                            val epLabel = if (itItem.parentIndexNumber != null && itItem.indexNumber != null) {
                                "Next • S${itItem.parentIndexNumber}E${itItem.indexNumber.toString().padStart(2, '0')}"
                            } else "Next Up"
                            resumeList += JellyfinResumeItem(
                                id = itemId,
                                title = itItem.seriesName?.takeIf { s -> s.isNotBlank() } ?: itItem.name.orEmpty().ifBlank { "Untitled" },
                                subtitle = "$epLabel — ${itItem.name.orEmpty()}".trim(),
                                type = itItem.type.orEmpty().ifBlank { "Episode" },
                                progress = null,
                                isNextUp = true
                            )
                        }
                    }
                    is ApiResult.Error -> Unit
                }
            }
        }
        JellyfinPulse(
            activeStreams = activeSessions.size,
            movieCount = counts?.movieCount ?: 0,
            seriesCount = counts?.seriesCount ?: 0,
            episodeCount = counts?.episodeCount ?: 0,
            nowPlaying = activeSessions.map { it.title }.take(3),
            sessions = activeSessions,
            recentlyAdded = latest,
            resumeItems = resumeList.take(8)
        )
    }

    suspend fun resolveItemId(
        config: ServiceConfig,
        title: String,
        isMovie: Boolean?
    ): String? = withContext(Dispatchers.IO) {
        if (!config.isConfigured || title.isBlank()) return@withContext null
        val encoded = java.net.URLEncoder.encode(title.trim(), Charsets.UTF_8.name())
        val typeParam = when (isMovie) {
            true -> "&IncludeItemTypes=Movie"
            false -> "&IncludeItemTypes=Series"
            null -> "&IncludeItemTypes=Movie,Series"
        }
        val res = get(config, "/Items?SearchTerm=$encoded$typeParam&Recursive=true&Limit=5")
        if (res is ApiResult.Success) {
            val items = runCatching {
                json.decodeFromString<JellyfinItemsEnvelopeDto>(res.data).items
            }.getOrDefault(emptyList())
            val exact = items.firstOrNull {
                it.name.equals(title.trim(), ignoreCase = true) && !it.id.isNullOrBlank()
            }
            (exact ?: items.firstOrNull { !it.id.isNullOrBlank() })?.id
        } else {
            null
        }
    }

    suspend fun scanLibrary(config: ServiceConfig): ApiResult<Unit> =
        postSessionOrLibrary(config, "/Library/Refresh")

    suspend fun controlPlayback(config: ServiceConfig, sessionId: String, stop: Boolean): ApiResult<Unit> {
        if (sessionId.isBlank()) return ApiResult.Error("Missing session ID")
        val cmd = if (stop) "Stop" else "PlayPause"
        return postSessionOrLibrary(config, "/Sessions/$sessionId/Playing/$cmd")
    }

    suspend fun sendMessage(
        config: ServiceConfig,
        sessionId: String,
        text: String,
        header: String = "ArrDock"
    ): ApiResult<Unit> {
        if (sessionId.isBlank()) return ApiResult.Error("Missing session ID")
        val payload = "{\"Header\":\"${header.replace("\"", "\\\"")}\",\"Text\":\"${text.replace("\"", "\\\"")}\",\"TimeoutMs\":6000}"
        return postSessionOrLibrary(config, "/Sessions/$sessionId/Message", jsonBody = payload)
    }

    private suspend fun postSessionOrLibrary(
        config: ServiceConfig,
        path: String,
        jsonBody: String? = null
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("Jellyfin is not configured")
        val urls = NetworkFactory.orderedUrls(ServiceType.JELLYFIN.name, config.candidateUrls())
        val connectTimeout = if (urls.size > 1) 2L else 10L
        var lastError: ApiResult.Error = ApiResult.Error("Network error")
        for (base in urls) {
            val res = runCatching {
                val client = NetworkFactory.createClient(config.allowSelfSignedTls, 10L, connectTimeout)
                val body = if (jsonBody != null) {
                    jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
                } else {
                    ByteArray(0).toRequestBody(null)
                }
                val req = Request.Builder()
                    .url("$base$path")
                    .addHeader(
                        "Authorization",
                        "MediaBrowser Client=\"ArrDock\", Device=\"Android\", DeviceId=\"arrdock-android\", Version=\"2.0.0\", Token=\"${config.apiKey}\""
                    )
                    .addHeader("X-Emby-Token", config.apiKey)
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) ApiResult.Success(Unit)
                    else ApiResult.Error("Jellyfin HTTP ${resp.code}", resp.code)
                }
            }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
            if (res is ApiResult.Success) {
                NetworkFactory.markWorkingUrl(ServiceType.JELLYFIN.name, base)
                return@withContext res
            }
            lastError = res as ApiResult.Error
        }
        lastError
    }

    @Serializable
    private data class JellyfinUserDto(
        @SerialName("Id") val id: String? = null
    )

    @Serializable
    private data class JellyfinItemsEnvelopeDto(
        @SerialName("Items") val items: List<JellyfinResumeDto> = emptyList()
    )

    @Serializable
    private data class JellyfinUserDataDto(
        @SerialName("PlayedPercentage") val playedPercentage: Double? = null
    )

    @Serializable
    private data class JellyfinResumeDto(
        @SerialName("Id") val id: String? = null,
        @SerialName("Name") val name: String? = null,
        @SerialName("SeriesName") val seriesName: String? = null,
        @SerialName("Type") val type: String? = null,
        @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
        @SerialName("IndexNumber") val indexNumber: Int? = null,
        @SerialName("UserData") val userData: JellyfinUserDataDto? = null
    )

    @Serializable
    private data class JellyfinLatestDto(
        @SerialName("Id") val id: String? = null,
        @SerialName("Name") val name: String? = null,
        @SerialName("SeriesName") val seriesName: String? = null,
        @SerialName("Type") val type: String? = null,
        @SerialName("ProductionYear") val productionYear: Int? = null
    )

    @Serializable
    private data class JellyfinInfoDto(
        @SerialName("Version") val version: String? = null
    )

    @Serializable
    private data class JellyfinCountsDto(
        @SerialName("MovieCount") val movieCount: Int = 0,
        @SerialName("SeriesCount") val seriesCount: Int = 0,
        @SerialName("EpisodeCount") val episodeCount: Int = 0
    )

    @Serializable
    private data class JellyfinSessionDto(
        @SerialName("Id") val id: String? = null,
        @SerialName("UserName") val userName: String? = null,
        @SerialName("DeviceName") val deviceName: String? = null,
        @SerialName("Client") val client: String? = null,
        @SerialName("NowPlayingItem") val nowPlayingItem: JellyfinNowPlayingDto? = null,
        @SerialName("PlayState") val playState: JellyfinPlayStateDto? = null
    )

    @Serializable
    private data class JellyfinNowPlayingDto(
        @SerialName("Name") val name: String? = null,
        @SerialName("SeriesName") val seriesName: String? = null,
        @SerialName("RunTimeTicks") val runTimeTicks: Long? = null
    )

    @Serializable
    private data class JellyfinPlayStateDto(
        @SerialName("PositionTicks") val positionTicks: Long? = null,
        @SerialName("IsPaused") val isPaused: Boolean = false,
        @SerialName("PlayMethod") val playMethod: String? = null
    )
}
