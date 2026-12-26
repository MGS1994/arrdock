package io.github.arrdock.data.arr

import io.github.arrdock.core.model.ArrCommandStatus
import io.github.arrdock.core.model.ArrQueueWarning
import io.github.arrdock.core.model.ArrTag
import io.github.arrdock.core.model.CalendarEntry
import io.github.arrdock.core.model.DiskInfo
import io.github.arrdock.core.model.HistoryEvent
import io.github.arrdock.core.model.LibraryMovie
import io.github.arrdock.core.model.LibrarySeries
import io.github.arrdock.core.model.LiveQueueItem
import io.github.arrdock.core.model.ManualImportCandidate
import io.github.arrdock.core.model.MediaSearchResult
import io.github.arrdock.core.model.QualityProfile
import io.github.arrdock.core.model.ReleaseCandidate
import io.github.arrdock.core.model.RootFolder
import io.github.arrdock.core.model.SeasonSummary
import io.github.arrdock.core.model.SeriesEpisode
import io.github.arrdock.core.model.SeriesMonitorMode
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.model.SystemHealthCheck
import io.github.arrdock.core.model.WantedItem
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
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

    private fun executeWithFallback(
        config: ServiceConfig,
        path: String,
        buildRequest: (String) -> Request
    ): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("${type.label} URL is empty")
        val cacheKey = if (config.instanceId == "default") type.name else "${type.name}:${config.instanceId}"
        val urls = NetworkFactory.orderedUrls(cacheKey, candidates)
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
                client.newCall(buildRequest("$base$path")).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) ApiResult.Success(body, elapsed)
                    else ApiResult.Error("${type.label} HTTP ${resp.code}: ${body.take(160)}", resp.code)
                }
            }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
            if (result is ApiResult.Success) {
                NetworkFactory.markWorkingUrl(cacheKey, base)
                return result
            }
            lastError = result as ApiResult.Error
            // Don't retry auth errors (401/403) against fallback URL
            if (lastError.code == 401 || lastError.code == 403) {
                NetworkFactory.markWorkingUrl(cacheKey, base)
                return lastError
            }
        }
        return lastError
    }

    private fun get(config: ServiceConfig, path: String): ApiResult<String> =
        executeWithFallback(config, path) { fullUrl ->
            Request.Builder()
                .url(fullUrl)
                .addHeader("X-Api-Key", config.apiKey)
                .get()
                .build()
        }

    private fun post(config: ServiceConfig, path: String, bodyJson: String): ApiResult<String> =
        executeWithFallback(config, path) { fullUrl ->
            Request.Builder()
                .url(fullUrl)
                .addHeader("X-Api-Key", config.apiKey)
                .post(bodyJson.toRequestBody(jsonMediaType))
                .build()
        }

    private fun put(config: ServiceConfig, path: String, bodyJson: String): ApiResult<String> =
        executeWithFallback(config, path) { fullUrl ->
            Request.Builder()
                .url(fullUrl)
                .addHeader("X-Api-Key", config.apiKey)
                .put(bodyJson.toRequestBody(jsonMediaType))
                .build()
        }

    private fun delete(config: ServiceConfig, path: String): ApiResult<String> =
        executeWithFallback(config, path) { fullUrl ->
            Request.Builder()
                .url(fullUrl)
                .addHeader("X-Api-Key", config.apiKey)
                .delete()
                .build()
        }

    suspend fun ping(config: ServiceConfig): ServiceHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ServiceHealth(type, configured = false, online = false)
        }
        when (val res = get(config, "/api/v3/system/status")) {
            is ApiResult.Success -> {
                val status = runCatching { json.decodeFromString<ArrStatusDto>(res.data) }.getOrNull()
                if (status?.version.isNullOrBlank()) {
                    ServiceHealth(
                        type = type,
                        configured = true,
                        online = false,
                        error = "Unexpected response from ${type.label} (expected system/status JSON)"
                    )
                } else {
                    ServiceHealth(
                        type = type,
                        configured = true,
                        online = true,
                        latencyMs = res.latencyMs,
                        version = status?.version
                    )
                }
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
                        id = rec.id,
                        source = type,
                        title = rec.title.ifBlank { "Unknown item" },
                        status = rec.status.orEmpty(),
                        trackedStatus = rec.trackedDownloadStatus.orEmpty(),
                        message = msg,
                        downloadId = rec.downloadId?.takeIf { it.isNotBlank() },
                        outputPath = rec.outputPath?.takeIf { it.isNotBlank() }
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

    suspend fun browseFilesystem(
        config: ServiceConfig,
        path: String
    ): ApiResult<io.github.arrdock.core.model.FilesystemListing> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("${type.label} is not configured")
        val encoded = URLEncoder.encode(path, "UTF-8")
        val endpoint = "/api/v3/filesystem?path=$encoded&includeFiles=false&allowFoldersWithoutTrailingSlashes=true"
        when (val res = get(config, endpoint)) {
            is ApiResult.Success -> runCatching {
                val obj = json.parseToJsonElement(res.data).jsonObject
                val parent = obj["parent"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                val dirs = obj["directories"]?.jsonArray?.mapNotNull { el ->
                    val d = el.jsonObject
                    val dPath = d["path"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val dName = d["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        ?: dPath.trimEnd('/', '\\').substringAfterLast('/').substringAfterLast('\\').ifBlank { dPath }
                    io.github.arrdock.core.model.FilesystemDir(name = dName, path = dPath)
                }.orEmpty().sortedBy { it.name.lowercase() }
                ApiResult.Success(
                    io.github.arrdock.core.model.FilesystemListing(
                        currentPath = path,
                        parent = parent,
                        directories = dirs
                    ),
                    res.latencyMs
                )
            }.getOrElse { ApiResult.Error("Could not read folder listing from ${type.label}") }
            is ApiResult.Error -> ApiResult.Error(
                if (res.code == 400 || res.code == 403 || res.code == 404 || res.code == 500) {
                    "Cannot access folder \"${path.ifBlank { "/" }}\" (HTTP ${res.code})"
                } else {
                    res.message
                },
                res.code
            )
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
                            alreadyAdded = it.id > 0,
                            posterUrl = extractPosterUrl(it.images, config, preferLocal = false)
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
        rootFolderPath: String,
        monitorMode: SeriesMonitorMode = SeriesMonitorMode.ALL,
        searchOnAdd: Boolean = true
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("${type.label} is not configured")

        val payload: JsonObject = if (type == ServiceType.SONARR) {
            buildJsonObject {
                put("title", item.title)
                put("tvdbId", item.externalId)
                put("qualityProfileId", qualityProfileId)
                put("rootFolderPath", rootFolderPath)
                put("monitored", monitorMode != SeriesMonitorMode.NONE)
                put("seasonFolder", true)
                putJsonObject("addOptions") {
                    put("monitor", monitorMode.apiValue)
                    put("searchForMissingEpisodes", searchOnAdd)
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
                    put("searchForMovie", searchOnAdd)
                }
            }
        }

        val endpoint = if (type == ServiceType.SONARR) "/api/v3/series" else "/api/v3/movie"
        when (val res = post(config, endpoint, payload.toString())) {
            is ApiResult.Success -> ApiResult.Success(Unit, res.latencyMs)
            is ApiResult.Error -> res
        }
    }

    suspend fun updateQualityProfile(config: ServiceConfig, itemId: Int, profileId: Int): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val path = if (type == ServiceType.SONARR) "/api/v3/series/$itemId" else "/api/v3/movie/$itemId"
            val existing = get(config, path)
            if (existing !is ApiResult.Success) return@withContext existing as ApiResult.Error
            val updated = runCatching {
                val obj = json.parseToJsonElement(existing.data).jsonObject.toMutableMap()
                obj["qualityProfileId"] = kotlinx.serialization.json.JsonPrimitive(profileId)
                JsonObject(obj).toString()
            }.getOrElse { return@withContext ApiResult.Error("Failed to update quality profile") }
            when (val res = put(config, path, updated)) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun getSeries(config: ServiceConfig): ApiResult<List<LibrarySeries>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("Sonarr is not configured")
        when (val res = get(config, "/api/v3/series")) {
            is ApiResult.Success -> runCatching {
                val items = json.decodeFromString<List<SonarrSeriesDto>>(res.data).map { s ->
                    val stats = s.statistics
                    LibrarySeries(
                        id = s.id,
                        title = s.title,
                        year = if (s.year > 0) s.year else null,
                        status = s.status.orEmpty(),
                        network = s.network,
                        overview = s.overview,
                        monitored = s.monitored,
                        qualityProfileId = s.qualityProfileId,
                        rootFolderPath = s.rootFolderPath,
                        episodeFileCount = stats?.episodeFileCount ?: 0,
                        totalEpisodeCount = stats?.episodeCount ?: stats?.totalEpisodeCount ?: 0,
                        sizeOnDisk = stats?.sizeOnDisk ?: 0L,
                        posterUrl = extractPosterUrl(s.images, config, preferLocal = true),
                        fallbackPosterUrl = extractPosterUrl(s.images, config, preferLocal = false),
                        tags = s.tags,
                        path = s.path,
                        seasonFolder = s.seasonFolder,
                        seriesType = s.seriesType?.takeIf { it.isNotBlank() } ?: "standard",
                        seasons = s.seasons.filter { it.seasonNumber > 0 }.map { sea ->
                            val seaStats = sea.statistics
                            SeasonSummary(
                                seasonNumber = sea.seasonNumber,
                                monitored = sea.monitored,
                                episodeFileCount = seaStats?.episodeFileCount ?: 0,
                                totalEpisodeCount = seaStats?.episodeCount ?: seaStats?.totalEpisodeCount ?: 0,
                                sizeOnDisk = seaStats?.sizeOnDisk ?: 0L
                            )
                        }
                    )
                }.sortedBy { it.title.lowercase() }
                ApiResult.Success(items, res.latencyMs)
            }.getOrElse { ApiResult.Error("Failed to parse Sonarr library") }
            is ApiResult.Error -> res
        }
    }

    suspend fun getMovies(config: ServiceConfig): ApiResult<List<LibraryMovie>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("Radarr is not configured")
        when (val res = get(config, "/api/v3/movie")) {
            is ApiResult.Success -> runCatching {
                val items = json.decodeFromString<List<RadarrMovieDto>>(res.data).map { m ->
                    LibraryMovie(
                        id = m.id,
                        title = m.title,
                        year = if (m.year > 0) m.year else null,
                        status = m.status.orEmpty(),
                        studio = m.studio,
                        overview = m.overview,
                        monitored = m.monitored,
                        hasFile = m.hasFile,
                        qualityProfileId = m.qualityProfileId,
                        rootFolderPath = m.rootFolderPath,
                        sizeOnDisk = m.sizeOnDisk,
                        posterUrl = extractPosterUrl(m.images, config, preferLocal = true),
                        fallbackPosterUrl = extractPosterUrl(m.images, config, preferLocal = false),
                        tags = m.tags
                    )
                }.sortedBy { it.title.lowercase() }
                ApiResult.Success(items, res.latencyMs)
            }.getOrElse { ApiResult.Error("Failed to parse Radarr library") }
            is ApiResult.Error -> res
        }
    }

    suspend fun toggleSeriesMonitored(config: ServiceConfig, id: Int, monitored: Boolean): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val existing = get(config, "/api/v3/series/$id")
            if (existing !is ApiResult.Success) return@withContext existing as ApiResult.Error
            val updated = runCatching {
                val obj = json.parseToJsonElement(existing.data).jsonObject.toMutableMap()
                obj["monitored"] = kotlinx.serialization.json.JsonPrimitive(monitored)
                JsonObject(obj).toString()
            }.getOrElse { return@withContext ApiResult.Error("Failed to update series payload") }
            when (val res = put(config, "/api/v3/series/$id", updated)) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun toggleMovieMonitored(config: ServiceConfig, id: Int, monitored: Boolean): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val existing = get(config, "/api/v3/movie/$id")
            if (existing !is ApiResult.Success) return@withContext existing as ApiResult.Error
            val updated = runCatching {
                val obj = json.parseToJsonElement(existing.data).jsonObject.toMutableMap()
                obj["monitored"] = kotlinx.serialization.json.JsonPrimitive(monitored)
                JsonObject(obj).toString()
            }.getOrElse { return@withContext ApiResult.Error("Failed to update movie payload") }
            when (val res = put(config, "/api/v3/movie/$id", updated)) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun triggerSeriesSearchMissing(config: ServiceConfig, seriesId: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "MissingEpisodeSearch")
            put("seriesId", seriesId)
        })

    suspend fun triggerSeasonSearch(config: ServiceConfig, seriesId: Int, seasonNumber: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "SeasonSearch")
            put("seriesId", seriesId)
            put("seasonNumber", seasonNumber)
        })

    suspend fun triggerEpisodeSearch(config: ServiceConfig, episodeId: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "EpisodeSearch")
            put("episodeIds", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(episodeId))))
        })

    suspend fun getEpisodes(config: ServiceConfig, seriesId: Int, seasonNumber: Int): ApiResult<List<SeriesEpisode>> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext ApiResult.Error("Sonarr is not configured")
            when (val res = get(config, "/api/v3/episode?seriesId=$seriesId&seasonNumber=$seasonNumber")) {
                is ApiResult.Success -> runCatching {
                    val items = json.decodeFromString<List<SonarrEpisodeDto>>(res.data)
                        .sortedBy { it.episodeNumber }
                        .map { ep ->
                            SeriesEpisode(
                                id = ep.id,
                                seasonNumber = ep.seasonNumber,
                                episodeNumber = ep.episodeNumber,
                                title = ep.title.ifBlank { "Episode ${ep.episodeNumber}" },
                                airDate = ep.airDate,
                                hasFile = ep.hasFile || ep.episodeFileId > 0,
                                monitored = ep.monitored,
                                overview = ep.overview
                            )
                        }
                    ApiResult.Success(items, res.latencyMs)
                }.getOrElse { ApiResult.Error("Failed to parse episodes") }
                is ApiResult.Error -> res
            }
        }

    suspend fun toggleEpisodeMonitored(config: ServiceConfig, episodeId: Int, monitored: Boolean): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("episodeIds", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(episodeId))))
                put("monitored", monitored)
            }
            when (val res = put(config, "/api/v3/episode/monitor", payload.toString())) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun triggerSeriesRefresh(config: ServiceConfig, seriesId: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "RefreshSeries")
            put("seriesId", seriesId)
        })

    suspend fun triggerMovieSearch(config: ServiceConfig, movieId: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "MoviesSearch")
            put("movieIds", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(movieId))))
        })

    suspend fun triggerMovieRefresh(config: ServiceConfig, movieId: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "RefreshMovie")
            put("movieIds", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(movieId))))
        })

    suspend fun deleteSeries(
        config: ServiceConfig,
        seriesId: Int,
        deleteFiles: Boolean,
        addImportListExclusion: Boolean
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val path = "/api/v3/series/$seriesId?deleteFiles=$deleteFiles&addImportListExclusion=$addImportListExclusion"
        when (val res = delete(config, path)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }

    suspend fun deleteMovie(
        config: ServiceConfig,
        movieId: Int,
        deleteFiles: Boolean,
        addImportExclusion: Boolean
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val path = "/api/v3/movie/$movieId?deleteFiles=$deleteFiles&addImportExclusion=$addImportExclusion"
        when (val res = delete(config, path)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }

    suspend fun deleteQueueItem(
        config: ServiceConfig,
        queueId: Int,
        removeFromClient: Boolean = true,
        blocklist: Boolean = true
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val path = "/api/v3/queue/$queueId?removeFromClient=$removeFromClient&blocklist=$blocklist"
        when (val res = delete(config, path)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }

    suspend fun triggerRescanDownloads(config: ServiceConfig): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", if (type == ServiceType.SONARR) "RefreshMonitoredDownloads" else "RefreshMonitoredDownloads")
        })

    suspend fun getRecentHistory(config: ServiceConfig, pageSize: Int = 6): List<HistoryEvent> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext emptyList()
            when (val res = get(config, "/api/v3/history?pageSize=$pageSize&sortKey=date&sortDirection=descending")) {
                is ApiResult.Success -> runCatching {
                    val records = json.parseToJsonElement(res.data).jsonObject["records"]?.jsonArray ?: return@runCatching emptyList()
                    records.mapNotNull { el ->
                        val obj = el.jsonObject
                        val title = obj["sourceTitle"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        val ev = obj["eventType"]?.jsonPrimitive?.contentOrNull ?: "event"
                        val date = obj["date"]?.jsonPrimitive?.contentOrNull.orEmpty().take(10)
                        HistoryEvent(
                            source = type,
                            title = title,
                            eventType = ev,
                            date = date
                        )
                    }
                }.getOrDefault(emptyList())
                is ApiResult.Error -> emptyList()
            }
        }

    suspend fun updateSeriesMonitorMode(config: ServiceConfig, seriesId: Int, mode: SeriesMonitorMode): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("seriesId", seriesId)
                put("monitoringOptions", buildJsonObject {
                    put("monitor", mode.apiValue)
                })
            }
            when (val res = post(config, "/api/v3/seasonpass", payload.toString())) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun updateSeries(
        config: ServiceConfig,
        seriesId: Int,
        monitored: Boolean,
        seasonFolder: Boolean,
        qualityProfileId: Int,
        seriesType: String,
        path: String,
        moveFiles: Boolean
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("Sonarr is not configured")
        val existing = get(config, "/api/v3/series/$seriesId")
        val currentJson = when (existing) {
            is ApiResult.Success -> existing.data
            is ApiResult.Error -> return@withContext existing
        }
        val updated = runCatching {
            val obj = json.parseToJsonElement(currentJson).jsonObject.toMutableMap()
            obj["monitored"] = kotlinx.serialization.json.JsonPrimitive(monitored)
            obj["seasonFolder"] = kotlinx.serialization.json.JsonPrimitive(seasonFolder)
            if (qualityProfileId > 0) {
                obj["qualityProfileId"] = kotlinx.serialization.json.JsonPrimitive(qualityProfileId)
            }
            if (seriesType.isNotBlank()) {
                obj["seriesType"] = kotlinx.serialization.json.JsonPrimitive(seriesType)
            }
            val cleanedPath = path.trim()
            if (cleanedPath.isNotBlank()) {
                obj["path"] = kotlinx.serialization.json.JsonPrimitive(cleanedPath)
            }
            JsonObject(obj).toString()
        }.getOrElse { return@withContext ApiResult.Error("Failed to prepare series update") }
        when (val res = put(config, "/api/v3/series/$seriesId?moveFiles=$moveFiles", updated)) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }

    suspend fun getUpcomingCalendar(config: ServiceConfig, daysAhead: Int = 7): List<CalendarEntry> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext emptyList()
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            val now = java.util.Calendar.getInstance()
            val start = fmt.format(now.time)
            now.add(java.util.Calendar.DAY_OF_YEAR, daysAhead)
            val end = fmt.format(now.time)
            val extra = if (type == ServiceType.SONARR) "&includeSeries=true" else ""
            when (val res = get(config, "/api/v3/calendar?start=$start&end=$end$extra")) {
                is ApiResult.Success -> runCatching {
                    val arr = json.parseToJsonElement(res.data).jsonArray
                    arr.take(12).mapNotNull { el ->
                        val obj = el.jsonObject
                        if (type == ServiceType.SONARR) {
                            val epTitle = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            val sNum = obj["seasonNumber"]?.jsonPrimitive?.contentOrNull ?: "0"
                            val eNum = obj["episodeNumber"]?.jsonPrimitive?.contentOrNull?.padStart(2, '0') ?: "00"
                            val air = obj["airDate"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            val hasFile = obj["hasFile"]?.jsonPrimitive?.booleanOrNull == true
                            val seriesTitle = obj["series"]?.jsonObject?.get("title")?.jsonPrimitive?.contentOrNull ?: "Series"
                            CalendarEntry(
                                source = type,
                                title = seriesTitle,
                                subtitle = "S${sNum}E${eNum} • $epTitle",
                                date = air,
                                hasFile = hasFile
                            )
                        } else {
                            val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                            val date = obj["digitalRelease"]?.jsonPrimitive?.contentOrNull
                                ?: obj["inCinemas"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            val hasFile = obj["hasFile"]?.jsonPrimitive?.booleanOrNull == true
                            CalendarEntry(
                                source = type,
                                title = title,
                                subtitle = if (hasFile) "Downloaded" else "Upcoming movie",
                                date = date.take(10),
                                hasFile = hasFile
                            )
                        }
                    }
                }.getOrDefault(emptyList())
                is ApiResult.Error -> emptyList()
            }
        }

    suspend fun getReleases(
        config: ServiceConfig,
        episodeId: Int? = null,
        movieId: Int? = null,
        seriesId: Int? = null,
        seasonNumber: Int? = null
    ): ApiResult<List<ReleaseCandidate>> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext ApiResult.Error("${type.label} is not configured")
            val query = when {
                episodeId != null -> "episodeId=$episodeId"
                seriesId != null && seasonNumber != null -> "seriesId=$seriesId&seasonNumber=$seasonNumber"
                movieId != null -> "movieId=$movieId"
                else -> return@withContext ApiResult.Error("Missing episodeId, seasonNumber, or movieId")
            }
            when (val res = get(config, "/api/v3/release?$query")) {
                is ApiResult.Success -> runCatching {
                    val arr = json.parseToJsonElement(res.data).jsonArray
                    val items = arr.take(30).mapNotNull { el ->
                        val obj = el.jsonObject
                        val guid = obj["guid"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                        val indexerId = obj["indexerId"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return@mapNotNull null
                        val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: guid
                        val quality = obj["quality"]?.jsonObject
                            ?.get("quality")?.jsonObject
                            ?.get("name")?.jsonPrimitive?.contentOrNull ?: "Unknown"
                        val indexer = obj["indexer"]?.jsonPrimitive?.contentOrNull ?: "Indexer"
                        val size = obj["size"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                        val seeders = obj["seeders"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                        val leechers = obj["leechers"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                        val rejected = obj["rejected"]?.jsonPrimitive?.booleanOrNull == true
                        val customFormats = obj["customFormats"]?.jsonArray?.mapNotNull { cfEl ->
                            cfEl.jsonObject["name"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                        }.orEmpty()
                        val customFormatScore = obj["customFormatScore"]?.jsonPrimitive?.intOrNull ?: 0
                        val rejections = obj["rejections"]?.jsonArray?.mapNotNull { rEl ->
                            rEl.jsonPrimitive.contentOrNull?.takeIf { it.isNotBlank() }
                        }.orEmpty()
                        ReleaseCandidate(
                            guid = guid,
                            indexerId = indexerId,
                            title = title,
                            quality = quality,
                            indexer = indexer,
                            sizeBytes = size,
                            seeders = seeders,
                            leechers = leechers,
                            rejected = rejected,
                            customFormats = customFormats,
                            customFormatScore = customFormatScore,
                            rejections = rejections
                        )
                    }.sortedWith(
                        compareBy<ReleaseCandidate> { it.rejected }
                            .thenByDescending { it.customFormatScore }
                            .thenByDescending { it.seeders ?: 0 }
                    )
                    ApiResult.Success(items, res.latencyMs)
                }.getOrElse { ApiResult.Error("Failed to parse releases") }
                is ApiResult.Error -> res
            }
        }

    suspend fun grabRelease(config: ServiceConfig, candidate: ReleaseCandidate): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            val payload = buildJsonObject {
                put("guid", candidate.guid)
                put("indexerId", candidate.indexerId)
            }
            when (val res = post(config, "/api/v3/release", payload.toString())) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    suspend fun getSystemHealthChecks(config: ServiceConfig): List<SystemHealthCheck> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext emptyList()
            when (val res = get(config, "/api/v3/health")) {
                is ApiResult.Success -> runCatching {
                    json.parseToJsonElement(res.data).jsonArray.mapNotNull { el ->
                        val obj = el.jsonObject
                        val msg = obj["message"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                            ?: return@mapNotNull null
                        SystemHealthCheck(
                            source = type,
                            type = obj["type"]?.jsonPrimitive?.contentOrNull ?: "warning",
                            message = msg,
                            wikiUrl = obj["wikiUrl"]?.jsonPrimitive?.contentOrNull
                        )
                    }
                }.getOrDefault(emptyList())
                is ApiResult.Error -> emptyList()
            }
        }

    suspend fun getQueueItems(config: ServiceConfig): List<LiveQueueItem> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext emptyList()
            when (val res = get(config, "/api/v3/queue?pageSize=100&includeUnknownSeriesItems=true&includeUnknownMovieItems=true")) {
                is ApiResult.Success -> runCatching {
                    val records = json.parseToJsonElement(res.data).jsonObject["records"]?.jsonArray ?: return@runCatching emptyList()
                    records.mapNotNull { el ->
                        val obj = el.jsonObject
                        LiveQueueItem(
                            id = obj["id"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: 0,
                            source = type,
                            seriesId = obj["seriesId"]?.jsonPrimitive?.contentOrNull?.toIntOrNull(),
                            episodeId = obj["episodeId"]?.jsonPrimitive?.contentOrNull?.toIntOrNull(),
                            movieId = obj["movieId"]?.jsonPrimitive?.contentOrNull?.toIntOrNull(),
                            title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            status = obj["status"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            trackedStatus = obj["trackedDownloadStatus"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            trackedState = obj["trackedDownloadState"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                            sizeBytes = obj["size"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.toLong() ?: 0L,
                            sizeLeftBytes = obj["sizeleft"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.toLong() ?: 0L
                        )
                    }
                }.getOrDefault(emptyList())
                is ApiResult.Error -> emptyList()
            }
        }

    suspend fun getWantedMissing(config: ServiceConfig, pageSize: Int = 30): List<WantedItem> =
        fetchWanted(config, "/api/v3/wanted/missing?pageSize=$pageSize&sortKey=airDateUtc&sortDirection=descending", isCutoff = false)

    suspend fun getWantedCutoff(config: ServiceConfig, pageSize: Int = 30): List<WantedItem> =
        fetchWanted(config, "/api/v3/wanted/cutoff?pageSize=$pageSize&sortKey=airDateUtc&sortDirection=descending", isCutoff = true)

    private suspend fun fetchWanted(config: ServiceConfig, path: String, isCutoff: Boolean): List<WantedItem> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext emptyList()
            val extra = if (type == ServiceType.SONARR) "&includeSeries=true" else ""
            when (val res = get(config, "$path$extra")) {
                is ApiResult.Success -> runCatching {
                    val records = json.parseToJsonElement(res.data).jsonObject["records"]?.jsonArray ?: return@runCatching emptyList()
                    records.mapNotNull { el ->
                        val obj = el.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return@mapNotNull null
                        if (type == ServiceType.SONARR) {
                            val seriesObj = obj["series"]?.jsonObject
                            val seriesTitle = seriesObj?.get("title")?.jsonPrimitive?.contentOrNull ?: "Series"
                            val sNum = obj["seasonNumber"]?.jsonPrimitive?.contentOrNull ?: "0"
                            val eNum = obj["episodeNumber"]?.jsonPrimitive?.contentOrNull?.padStart(2, '0') ?: "00"
                            val epTitle = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            val air = obj["airDate"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            WantedItem(
                                id = id,
                                source = type,
                                title = seriesTitle,
                                subtitle = "S${sNum}E${eNum} • $epTitle",
                                airDate = air,
                                isCutoffUnmet = isCutoff,
                                seriesId = obj["seriesId"]?.jsonPrimitive?.contentOrNull?.toIntOrNull(),
                                seasonNumber = sNum.toIntOrNull()
                            )
                        } else {
                            val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                            val year = obj["year"]?.jsonPrimitive?.contentOrNull
                            WantedItem(
                                id = id,
                                source = type,
                                title = title,
                                subtitle = buildString {
                                    if (!year.isNullOrBlank() && year != "0") append("$year • ")
                                    append(if (isCutoff) "Cutoff unmet" else "Missing movie")
                                },
                                airDate = (obj["digitalRelease"]?.jsonPrimitive?.contentOrNull
                                    ?: obj["inCinemas"]?.jsonPrimitive?.contentOrNull.orEmpty()).take(10),
                                isCutoffUnmet = isCutoff
                            )
                        }
                    }
                }.getOrDefault(emptyList())
                is ApiResult.Error -> emptyList()
            }
        }

    suspend fun triggerRssSync(config: ServiceConfig): ApiResult<Unit> =
        postCommand(config, buildJsonObject { put("name", "RssSync") })

    suspend fun triggerRenameSeries(config: ServiceConfig, seriesId: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "RenameSeries")
            put("seriesIds", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(seriesId))))
        })

    suspend fun triggerRenameMovie(config: ServiceConfig, movieId: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "RenameMovie")
            put("movieIds", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(movieId))))
        })

    suspend fun triggerRescanSeries(config: ServiceConfig, seriesId: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "RescanSeries")
            put("seriesId", seriesId)
        })

    suspend fun triggerRescanMovie(config: ServiceConfig, movieId: Int): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "RescanMovie")
            put("movieId", movieId)
        })

    suspend fun triggerRssSyncTracked(config: ServiceConfig): ApiResult<Int?> =
        postCommandForId(config, buildJsonObject { put("name", "RssSync") })

    suspend fun triggerRenameSeriesTracked(config: ServiceConfig, seriesId: Int): ApiResult<Int?> =
        postCommandForId(config, buildJsonObject {
            put("name", "RenameSeries")
            put("seriesIds", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(seriesId))))
        })

    suspend fun triggerRenameMovieTracked(config: ServiceConfig, movieId: Int): ApiResult<Int?> =
        postCommandForId(config, buildJsonObject {
            put("name", "RenameMovie")
            put("movieIds", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(movieId))))
        })

    suspend fun triggerRescanSeriesTracked(config: ServiceConfig, seriesId: Int): ApiResult<Int?> =
        postCommandForId(config, buildJsonObject {
            put("name", "RescanSeries")
            put("seriesId", seriesId)
        })

    suspend fun triggerRescanMovieTracked(config: ServiceConfig, movieId: Int): ApiResult<Int?> =
        postCommandForId(config, buildJsonObject {
            put("name", "RescanMovie")
            put("movieId", movieId)
        })

    suspend fun triggerBatchEpisodeSearch(config: ServiceConfig, episodeIds: List<Int>): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "EpisodeSearch")
            put("episodeIds", JsonArray(episodeIds.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        })

    suspend fun triggerBatchMovieSearch(config: ServiceConfig, movieIds: List<Int>): ApiResult<Unit> =
        postCommand(config, buildJsonObject {
            put("name", "MoviesSearch")
            put("movieIds", JsonArray(movieIds.map { kotlinx.serialization.json.JsonPrimitive(it) }))
        })

    suspend fun getTags(config: ServiceConfig): List<ArrTag> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext emptyList()
        when (val res = get(config, "/api/v3/tag")) {
            is ApiResult.Success -> runCatching {
                json.parseToJsonElement(res.data).jsonArray.mapNotNull { el ->
                    val obj = el.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: return@mapNotNull null
                    val label = obj["label"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    ArrTag(id = id, label = label)
                }.sortedBy { it.label.lowercase() }
            }.getOrDefault(emptyList())
            is ApiResult.Error -> emptyList()
        }
    }

    suspend fun bulkEditItems(
        config: ServiceConfig,
        ids: List<Int>,
        monitored: Boolean? = null,
        qualityProfileId: Int? = null
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        if (ids.isEmpty()) return@withContext ApiResult.Error("No items selected")
        val idKey = if (type == ServiceType.SONARR) "seriesIds" else "movieIds"
        val path = if (type == ServiceType.SONARR) "/api/v3/series/editor" else "/api/v3/movie/editor"
        val payload = buildJsonObject {
            put(idKey, JsonArray(ids.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            if (monitored != null) put("monitored", monitored)
            if (qualityProfileId != null) put("qualityProfileId", qualityProfileId)
        }
        when (val res = put(config, path, payload.toString())) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }

    suspend fun getManualImports(config: ServiceConfig, folder: String): ApiResult<List<ManualImportCandidate>> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext ApiResult.Error("${type.label} is not configured")
            val encoded = URLEncoder.encode(folder.trim(), "UTF-8")
            parseManualImportResponse(get(config, "/api/v3/manualimport?folder=$encoded&filterExistingFiles=true"))
        }

    suspend fun getManualImportsByDownloadId(
        config: ServiceConfig,
        downloadId: String
    ): ApiResult<List<ManualImportCandidate>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("${type.label} is not configured")
        val encoded = URLEncoder.encode(downloadId.trim(), "UTF-8")
        parseManualImportResponse(get(config, "/api/v3/manualimport?downloadId=$encoded&filterExistingFiles=true"))
    }

    private fun parseManualImportResponse(res: ApiResult<String>): ApiResult<List<ManualImportCandidate>> =
        when (res) {
            is ApiResult.Success -> runCatching {
                val arr = json.parseToJsonElement(res.data).jsonArray
                val items = arr.take(50).mapNotNull { el ->
                    val obj = el.jsonObject
                    val path = obj["path"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val id = obj["id"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: path.hashCode()
                    val relPath = obj["relativePath"]?.jsonPrimitive?.contentOrNull ?: path
                    val name = obj["name"]?.jsonPrimitive?.contentOrNull ?: relPath.substringAfterLast('/')
                    val quality = obj["quality"]?.jsonObject
                        ?.get("quality")?.jsonObject
                        ?.get("name")?.jsonPrimitive?.contentOrNull ?: "Unknown"
                    val size = obj["size"]?.jsonPrimitive?.contentOrNull?.toDoubleOrNull()?.toLong() ?: 0L
                    val rejections = obj["rejections"]?.jsonArray?.mapNotNull { r ->
                        r.jsonObject["reason"]?.jsonPrimitive?.contentOrNull
                    }.orEmpty()
                    val seriesObj = obj["series"]?.jsonObject
                    val movieObj = obj["movie"]?.jsonObject
                    val epIds = obj["episodes"]?.jsonArray?.mapNotNull { e ->
                        e.jsonObject["id"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    }.orEmpty()
                    val targetLabel = when {
                        seriesObj != null -> {
                            val st = seriesObj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                            val epCount = epIds.size
                            if (epCount > 0) "$st ($epCount ep)" else st
                        }
                        movieObj != null -> movieObj["title"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        else -> "Unmatched"
                    }
                    ManualImportCandidate(
                        id = id,
                        source = type,
                        path = path,
                        relativePath = relPath,
                        name = name,
                        quality = quality,
                        sizeBytes = size,
                        rejections = rejections,
                        seriesId = seriesObj?.get("id")?.jsonPrimitive?.contentOrNull?.toIntOrNull(),
                        movieId = movieObj?.get("id")?.jsonPrimitive?.contentOrNull?.toIntOrNull(),
                        episodeIds = epIds,
                        targetLabel = targetLabel
                    )
                }
                ApiResult.Success(items, res.latencyMs)
            }.getOrElse { ApiResult.Error("Failed to parse manual import files") }
            is ApiResult.Error -> res
        }

    suspend fun executeManualImport(
        config: ServiceConfig,
        candidate: ManualImportCandidate,
        importMode: String = "move"
    ): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val fileObj = buildJsonObject {
            put("path", candidate.path)
            if (candidate.seriesId != null) put("seriesId", candidate.seriesId)
            if (candidate.movieId != null) put("movieId", candidate.movieId)
            if (candidate.episodeIds.isNotEmpty()) {
                put("episodeIds", JsonArray(candidate.episodeIds.map { kotlinx.serialization.json.JsonPrimitive(it) }))
            }
        }
        postCommand(config, buildJsonObject {
            put("name", "ManualImport")
            put("importMode", importMode)
            put("files", JsonArray(listOf(fileObj)))
        })
    }

    private suspend fun postCommand(config: ServiceConfig, payload: JsonObject): ApiResult<Unit> =
        withContext(Dispatchers.IO) {
            when (val res = post(config, "/api/v3/command", payload.toString())) {
                is ApiResult.Success -> ApiResult.Success(Unit)
                is ApiResult.Error -> res
            }
        }

    private suspend fun postCommandForId(config: ServiceConfig, payload: JsonObject): ApiResult<Int?> =
        withContext(Dispatchers.IO) {
            when (val res = post(config, "/api/v3/command", payload.toString())) {
                is ApiResult.Success -> {
                    val cmdId = runCatching {
                        json.parseToJsonElement(res.data).jsonObject["id"]?.jsonPrimitive?.intOrNull
                    }.getOrNull()
                    ApiResult.Success(cmdId)
                }
                is ApiResult.Error -> res
            }
        }

    suspend fun getCommandStatus(config: ServiceConfig, commandId: Int): ApiResult<ArrCommandStatus> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext ApiResult.Error("${type.label} is not configured")
            when (val res = get(config, "/api/v3/command/$commandId")) {
                is ApiResult.Success -> runCatching {
                    val obj = json.parseToJsonElement(res.data).jsonObject
                    val status = obj["status"]?.jsonPrimitive?.contentOrNull ?: "queued"
                    val message = obj["message"]?.jsonPrimitive?.contentOrNull
                    ApiResult.Success(ArrCommandStatus(id = commandId, status = status, message = message))
                }.getOrElse { ApiResult.Error(it.message ?: "Failed to parse command status") }
                is ApiResult.Error -> res
            }
        }

    /**
     * For library items, prefer the server's local /api/v3/MediaCover URL (privacy-first, no external CDN ping).
     * For unadded search results, fall back to `remoteUrl` so posters still display before adding.
     */
    private fun extractPosterUrl(images: JsonArray?, config: ServiceConfig, preferLocal: Boolean): String? {
        if (images == null) return null
        val posterObj = images.firstOrNull { el ->
            el.jsonObject["coverType"]?.jsonPrimitive?.contentOrNull.equals("poster", ignoreCase = true)
        }?.jsonObject ?: return null

        val localPath = posterObj["url"]?.jsonPrimitive?.contentOrNull
        val remoteUrl = posterObj["remoteUrl"]?.jsonPrimitive?.contentOrNull

        return if (preferLocal) {
            when {
                !localPath.isNullOrBlank() && localPath.startsWith("http", ignoreCase = true) -> localPath
                !localPath.isNullOrBlank() && localPath.startsWith("/MediaCover/", ignoreCase = true) ->
                    "${config.normalizedBaseUrl()}/api/v3$localPath"
                !localPath.isNullOrBlank() -> "${config.normalizedBaseUrl()}${if (localPath.startsWith("/")) "" else "/"}$localPath"
                !remoteUrl.isNullOrBlank() -> remoteUrl
                else -> null
            }
        } else {
            when {
                !remoteUrl.isNullOrBlank() -> remoteUrl
                !localPath.isNullOrBlank() && localPath.startsWith("http", ignoreCase = true) -> localPath
                !localPath.isNullOrBlank() && localPath.startsWith("/MediaCover/", ignoreCase = true) ->
                    "${config.normalizedBaseUrl()}/api/v3$localPath"
                !localPath.isNullOrBlank() -> "${config.normalizedBaseUrl()}${if (localPath.startsWith("/")) "" else "/"}$localPath"
                else -> null
            }
        }
    }

    @Serializable
    private data class SonarrEpisodeDto(
        val id: Int = 0,
        val seasonNumber: Int = 0,
        val episodeNumber: Int = 0,
        val title: String = "",
        val airDate: String? = null,
        val hasFile: Boolean = false,
        val episodeFileId: Int = 0,
        val monitored: Boolean = false,
        val overview: String? = null
    )

    @Serializable
    private data class SonarrSeriesDto(
        val id: Int = 0,
        val title: String = "",
        val year: Int = 0,
        val status: String? = null,
        val network: String? = null,
        val overview: String? = null,
        val monitored: Boolean = false,
        val qualityProfileId: Int = 0,
        val rootFolderPath: String = "",
        val path: String = "",
        val seasonFolder: Boolean = true,
        val seriesType: String? = null,
        val statistics: SonarrStatsDto? = null,
        val seasons: List<SonarrSeasonDto> = emptyList(),
        val images: JsonArray? = null,
        val tags: List<Int> = emptyList()
    )

    @Serializable
    private data class SonarrSeasonDto(
        val seasonNumber: Int = 0,
        val monitored: Boolean = false,
        val statistics: SonarrStatsDto? = null
    )

    @Serializable
    private data class SonarrStatsDto(
        val episodeFileCount: Int = 0,
        val episodeCount: Int = 0,
        val totalEpisodeCount: Int = 0,
        val sizeOnDisk: Long = 0L
    )

    @Serializable
    private data class RadarrMovieDto(
        val id: Int = 0,
        val title: String = "",
        val year: Int = 0,
        val status: String? = null,
        val studio: String? = null,
        val overview: String? = null,
        val monitored: Boolean = false,
        val hasFile: Boolean = false,
        val qualityProfileId: Int = 0,
        val rootFolderPath: String = "",
        val sizeOnDisk: Long = 0L,
        val images: JsonArray? = null,
        val tags: List<Int> = emptyList()
    )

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
        val id: Int = 0,
        val title: String = "",
        val status: String? = null,
        val trackedDownloadStatus: String? = null,
        val downloadId: String? = null,
        val outputPath: String? = null,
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
