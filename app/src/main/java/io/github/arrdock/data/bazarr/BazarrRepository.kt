package io.github.arrdock.data.bazarr

import io.github.arrdock.core.model.BazarrStatus
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class BazarrRepository {
    private val json = NetworkFactory.json
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun execute(config: ServiceConfig, path: String, method: String = "GET"): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("Bazarr URL is empty")
        val urls = NetworkFactory.orderedUrls(ServiceType.BAZARR.name, candidates)
        val connectTimeout = if (urls.size > 1) 2L else 10L
        var lastError: ApiResult.Error = ApiResult.Error("Network error")
        for (base in urls) {
            val start = System.currentTimeMillis()
            val result = runCatching {
                val client = NetworkFactory.createClient(config.allowSelfSignedTls, 10L, connectTimeout)
                val rb = Request.Builder()
                    .url("$base$path")
                    .addHeader("X-API-KEY", config.apiKey)
                if (method == "PATCH") {
                    rb.patch("{}".toRequestBody(jsonMediaType))
                } else {
                    rb.get()
                }
                client.newCall(rb.build()).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val text = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) ApiResult.Success(text, elapsed)
                    else ApiResult.Error("Bazarr HTTP ${resp.code}", resp.code)
                }
            }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
            if (result is ApiResult.Success) {
                NetworkFactory.markWorkingUrl(ServiceType.BAZARR.name, base)
                return result
            }
            lastError = result as ApiResult.Error
            if (lastError.code == 401 || lastError.code == 403) {
                NetworkFactory.markWorkingUrl(ServiceType.BAZARR.name, base)
                return lastError
            }
        }
        return lastError
    }

    suspend fun ping(config: ServiceConfig): ServiceHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ServiceHealth(ServiceType.BAZARR, configured = false, online = false)
        }
        when (val res = execute(config, "/api/system/status")) {
            is ApiResult.Success -> {
                val ver = runCatching {
                    json.parseToJsonElement(res.data).jsonObject["data"]?.jsonObject?.get("bazarr_version")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                ServiceHealth(ServiceType.BAZARR, configured = true, online = true, latencyMs = res.latencyMs, version = ver)
            }
            is ApiResult.Error -> ServiceHealth(ServiceType.BAZARR, configured = true, online = false, error = res.message)
        }
    }

    suspend fun getStatus(config: ServiceConfig): BazarrStatus = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext BazarrStatus()
        when (val res = execute(config, "/api/badges")) {
            is ApiResult.Success -> runCatching {
                val obj = json.parseToJsonElement(res.data).jsonObject
                BazarrStatus(
                    missingEpisodes = obj["episodes"]?.jsonPrimitive?.intOrNull ?: 0,
                    missingMovies = obj["movies"]?.jsonPrimitive?.intOrNull ?: 0
                )
            }.getOrDefault(BazarrStatus())
            is ApiResult.Error -> BazarrStatus()
        }
    }

    suspend fun searchMissingSubtitles(config: ServiceConfig): ApiResult<Unit> = withContext(Dispatchers.IO) {
        val epRes = execute(config, "/api/system/tasks?taskid=wanted_search_missing_subtitles_series", method = "PATCH")
        val mvRes = execute(config, "/api/system/tasks?taskid=wanted_search_missing_subtitles_movies", method = "PATCH")
        if (epRes is ApiResult.Success || mvRes is ApiResult.Success) ApiResult.Success(Unit)
        else ApiResult.Error("Failed to trigger Bazarr subtitle search")
    }
}
