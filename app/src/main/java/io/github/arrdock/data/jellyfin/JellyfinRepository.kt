package io.github.arrdock.data.jellyfin

import io.github.arrdock.core.model.JellyfinPulse
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.Request

class JellyfinRepository {
    private val json = NetworkFactory.json

    private fun get(config: ServiceConfig, path: String): ApiResult<String> {
        val start = System.currentTimeMillis()
        return runCatching {
            val client = NetworkFactory.createClient(config.allowSelfSignedTls)
            val request = Request.Builder()
                .url("${config.normalizedBaseUrl()}$path")
                .addHeader(
                    "Authorization",
                    "MediaBrowser Client=\"ArrDock\", Device=\"Android\", DeviceId=\"arrdock-android\", Version=\"1.0.0\", Token=\"${config.apiKey}\""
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
        val playing = sessions.mapNotNull { it.nowPlayingItem?.name }.filter { it.isNotBlank() }
        JellyfinPulse(
            activeStreams = playing.size,
            movieCount = counts?.movieCount ?: 0,
            seriesCount = counts?.seriesCount ?: 0,
            episodeCount = counts?.episodeCount ?: 0,
            nowPlaying = playing.take(3)
        )
    }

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
        @SerialName("NowPlayingItem") val nowPlayingItem: JellyfinNowPlayingDto? = null
    )

    @Serializable
    private data class JellyfinNowPlayingDto(
        @SerialName("Name") val name: String? = null
    )
}
