package io.github.arrdock.data.arr

import io.github.arrdock.core.model.ArrQueueWarning
import io.github.arrdock.core.model.DiskInfo
import io.github.arrdock.core.model.MediaSearchResult
import io.github.arrdock.core.model.QualityProfile
import io.github.arrdock.core.model.RootFolder
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder

/**
 * Shared client for Sonarr (v3/v4) and Radarr (v3/v4/v5) REST APIs.
 * Both share the /api/v3/ contract for status, diskspace, queue, qualityprofile, rootfolder, and lookup/add.
 */
class ArrRepository(private val type: ServiceType) {
    private val json = NetworkFactory.json
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun get(config: ServiceConfig, path: String): ApiResult<String> {
        val start = System.currentTimeMillis()
        return runCatching {
            val url = "${config.normalizedBaseUrl()}$path"
            val client = NetworkFactory.createClient(config.allowSelfSignedTls)
            val request = Request.Builder()
                .url(url)
                .addHeader("X-Api-Key", config.apiKey)
                .get()
                .build()
            client.newCall(request).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) ApiResult.Success(body, elapsed)
                else ApiResult.Error("${type.label} HTTP ${resp.code}", resp.code)
            }
        }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
    }

    private fun post(config: ServiceConfig, path: String, bodyJson: String): ApiResult<String> {
        val start = System.currentTimeMillis()
        return runCatching {
            val url = "${config.normalizedBaseUrl()}$path"
            val client = NetworkFactory.createClient(config.allowSelfSignedTls)
            val request = Request.Builder()
                .url(url)
                .addHeader("X-Api-Key", config.apiKey)
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()
            client.newCall(request).execute().use { resp ->
                val elapsed = System.currentTimeMillis() - start
                val body = resp.body?.string().orEmpty()
                if (resp.isSuccessful) ApiResult.Success(body, elapsed)
                else ApiResult.Error("${type.label} HTTP ${resp.code}: ${body.take(160)}", resp.code)
            }
        }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
    }

    suspend fun ping(config: ServiceConfig): ServiceHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ServiceHealth(type, configured = false, online = false)
        }
        when (val res = get(config, "/api/v3/system/status")) {
            is ApiResult.Success -> {
                val status = runCatching { json.decodeFromString<ArrStatusDto>(res.data) }.getOrNull()
                ServiceHealth(
                    type = type,
                    configured = true,
                    online = true,
                    latencyMs = res.latencyMs,
                    version = status?.version
                )
            }
            is ApiResult.Error -> ServiceHealth(
                type = type,
                configured = true,
                online = false,
                error = res.message
            )
        }
    }

    suspend fun getDiskSpace(config: ServiceConfig): List<DiskInfo> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext emptyList()
        when (val res = get(config, "/api/v3/diskspace")) {
            is ApiResult.Success -> runCatching {
                json.decodeFromString<List<ArrDiskDto>>(res.data).map {
                    DiskInfo(
                        source = type,
                        path = it.path,
                        label = it.label.ifBlank { it.path },
                        freeBytes = it.freeSpace,
                        totalBytes = it.totalSpace
                    )
                }
            }.getOrDefault(emptyList())
            is ApiResult.Error -> emptyList()
        }
    }

    suspend fun getQueueWarnings(config: ServiceConfig): List<ArrQueueWarning> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext emptyList()
        when (val res = get(config, "/api/v3/queue?pageSize=20&includeUnknownSeriesItems=true&includeUnknownMovieItems=true")) {
            is ApiResult.Success -> runCatching {
                val page = json.decodeFromString<ArrQueuePageDto>(res.data)
                page.records.filter { rec ->
                    val status = rec.trackedDownloadStatus.orEmpty()
                    status.equals("warning", ignoreCase = true) ||
                        status.equals("error", ignoreCase = true) ||
                        rec.status.equals("warning", ignoreCase = true)
                }.map { rec ->
                    val msg = rec.statusMessages.firstOrNull()?.messages?.firstOrNull()
                    ArrQueueWarning(
                        source = type,
                        title = rec.title.ifBlank { "Unknown item" },
                        status = rec.status.orEmpty(),
                        trackedStatus = rec.trackedDownloadStatus.orEmpty(),
                        message = msg
                    )
                }
            }.getOrDefault(emptyList())
            is ApiResult.Error -> emptyList()
        }
    }

    suspend fun getQualityProfiles(config: ServiceConfig): List<QualityProfile> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext emptyList()
        when (val res = get(config, "/api/v3/qualityprofile")) {
            is ApiResult.Success -> runCatching {
                json.decodeFromString<List<ArrQualityProfileDto>>(res.data)
                    .map { QualityProfile(it.id, it.name) }
            }.getOrDefault(emptyList())
            is ApiResult.Error -> emptyList()
        }
    }

    suspend fun getRootFolders(config: ServiceConfig): List<RootFolder> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext emptyList()
        when (val res = get(config, "/api/v3/rootfolder")) {
            is ApiResult.Success -> runCatching {
                json.decodeFromString<List<ArrRootFolderDto>>(res.data)
                    .map { RootFolder(it.path, it.freeSpace) }
            }.getOrDefault(emptyList())
            is ApiResult.Error -> emptyList()
        }
    }

    suspend fun search(config: ServiceConfig, query: String): ApiResult<List<MediaSearchResult>> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext ApiResult.Error("${type.label} is not configured")
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val endpoint = if (type == ServiceType.SONARR) {
                "/api/v3/series/lookup?term=$encoded"
            } else {
                "/api/v3/movie/lookup?term=$encoded"
            }
            when (val res = get(config, endpoint)) {
                is ApiResult.Success -> runCatching {
                    val items = json.decodeFromString<List<ArrLookupDto>>(res.data).take(25).map {
                        MediaSearchResult(
                            type = type,
                            externalId = if (type == ServiceType.SONARR) it.tvdbId else it.tmdbId,
                            title = it.title,
                            year = if (it.year > 0) it.year else null,
                            overview = it.overview,
                            status = it.status,
                            alreadyAdded = it.id > 0
                        )
                    }
                    ApiResult.Success(items, res.latencyMs)
                }.getOrElse { ApiResult.Error("Failed to parse ${type.label} search results") }
                is ApiResult.Error -> res
            }
        }

    suspend fun addMedia(
        config: ServiceConfig,
        item: MediaSearchResult,
        qualityProfileId: Int,
        rootFolderPath: String
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("${type.label} is not configured")

        val payload: JsonObject = if (type == ServiceType.SONARR) {
            buildJsonObject {
                put("title", item.title)
                put("tvdbId", item.externalId)
                put("qualityProfileId", qualityProfileId)
                put("rootFolderPath", rootFolderPath)
                put("monitored", true)
                put("seasonFolder", true)
                putJsonObject("addOptions") {
                    put("searchForMissingEpisodes", true)
                }
            }
        } else {
            buildJsonObject {
                put("title", item.title)
                put("tmdbId", item.externalId)
                put("qualityProfileId", qualityProfileId)
                put("rootFolderPath", rootFolderPath)
                put("monitored", true)
                putJsonObject("addOptions") {
                    put("searchForMovie", true)
                }
            }
        }

        val endpoint = if (type == ServiceType.SONARR) "/api/v3/series" else "/api/v3/movie"
        when (val res = post(config, endpoint, payload.toString())) {
            is ApiResult.Success -> ApiResult.Success(Unit, res.latencyMs)
            is ApiResult.Error -> res
        }
    }

    @Serializable
    private data class ArrStatusDto(val version: String? = null)

    @Serializable
    private data class ArrDiskDto(
        val path: String = "",
        val label: String = "",
        val freeSpace: Long = 0L,
        val totalSpace: Long = 0L
    )

    @Serializable
    private data class ArrQueuePageDto(val records: List<ArrQueueRecordDto> = emptyList())

    @Serializable
    private data class ArrQueueRecordDto(
        val title: String = "",
        val status: String? = null,
        val trackedDownloadStatus: String? = null,
        val statusMessages: List<ArrStatusMessageDto> = emptyList()
    )

    @Serializable
    private data class ArrStatusMessageDto(
        val title: String? = null,
        val messages: List<String> = emptyList()
    )

    @Serializable
    private data class ArrQualityProfileDto(val id: Int = 0, val name: String = "")

    @Serializable
    private data class ArrRootFolderDto(val path: String = "", val freeSpace: Long = 0L)

    @Serializable
    private data class ArrLookupDto(
        val id: Int = 0,
        val tvdbId: Int = 0,
        val tmdbId: Int = 0,
        val title: String = "",
        val year: Int = 0,
        val overview: String? = null,
        val status: String? = null,
        val images: JsonArray? = null
    )
}
