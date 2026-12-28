package io.github.arrdock.data.mediaarr

import io.github.arrdock.core.model.MediaArrSummary
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Request

/**
 * Lightweight optional monitoring repository for Lidarr (music) and Readarr (books).
 * Both expose /api/v1/* endpoints with X-Api-Key auth.
 */
class MediaArrRepository(private val type: ServiceType) {
    private val json = NetworkFactory.json

    private fun execute(config: ServiceConfig, path: String): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("${type.label} URL is empty")
        val cacheKey = if (config.instanceId == "default") type.name else "${type.name}:${config.instanceId}"
        val urls = NetworkFactory.orderedUrls(cacheKey, candidates)
        val connectTimeout = if (urls.size > 1) 2L else 10L
        var lastError: ApiResult.Error = ApiResult.Error("Network error")
        for (base in urls) {
            val start = System.currentTimeMillis()
            val result = runCatching {
                val client = NetworkFactory.createClient(config.allowSelfSignedTls, 10L, connectTimeout)
                val req = Request.Builder()
                    .url("$base$path")
                    .addHeader("X-Api-Key", config.apiKey)
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val text = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) ApiResult.Success(text, elapsed)
                    else ApiResult.Error("${type.label} HTTP ${resp.code}", resp.code)
                }
            }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
            if (result is ApiResult.Success) {
                NetworkFactory.markWorkingUrl(cacheKey, base)
                return result
            }
            lastError = result as ApiResult.Error
            if (lastError.code == 401 || lastError.code == 403) {
                NetworkFactory.markWorkingUrl(cacheKey, base)
                return lastError
            }
        }
        return lastError
    }

    suspend fun ping(config: ServiceConfig): ServiceHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ServiceHealth(type, configured = false, online = false)
        }
        when (val res = execute(config, "/api/v1/system/status")) {
            is ApiResult.Success -> {
                val ver = runCatching {
                    json.parseToJsonElement(res.data).jsonObject["version"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                ServiceHealth(type, configured = true, online = true, latencyMs = res.latencyMs, version = ver)
            }
            is ApiResult.Error -> ServiceHealth(type, configured = true, online = false, error = res.message)
        }
    }

    suspend fun getSummary(config: ServiceConfig): MediaArrSummary = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext MediaArrSummary(service = type)
        val libraryEndpoint = if (type == ServiceType.LIDARR) "/api/v1/artist" else "/api/v1/author"
        val totalItems = when (val res = execute(config, libraryEndpoint)) {
            is ApiResult.Success -> runCatching { json.parseToJsonElement(res.data).jsonArray.size }.getOrDefault(0)
            is ApiResult.Error -> 0
        }
        val wantedCount = when (val res = execute(config, "/api/v1/wanted/missing?pageSize=1")) {
            is ApiResult.Success -> runCatching {
                json.parseToJsonElement(res.data).jsonObject["totalRecords"]?.jsonPrimitive?.intOrNull ?: 0
            }.getOrDefault(0)
            is ApiResult.Error -> 0
        }
        val queueCount = when (val res = execute(config, "/api/v1/queue?pageSize=1")) {
            is ApiResult.Success -> runCatching {
                json.parseToJsonElement(res.data).jsonObject["totalRecords"]?.jsonPrimitive?.intOrNull ?: 0
            }.getOrDefault(0)
            is ApiResult.Error -> 0
        }
        val freeBytes = when (val res = execute(config, "/api/v1/diskspace")) {
            is ApiResult.Success -> runCatching {
                val arr = json.parseToJsonElement(res.data).jsonArray
                arr.mapNotNull { it.jsonObject["freeSpace"]?.jsonPrimitive?.longOrNull }.maxOrNull() ?: 0L
            }.getOrDefault(0L)
            is ApiResult.Error -> 0L
        }
        MediaArrSummary(
            service = type,
            totalItems = totalItems,
            wantedCount = wantedCount,
            queueCount = queueCount,
            diskFreeBytes = freeBytes
        )
    }
}
