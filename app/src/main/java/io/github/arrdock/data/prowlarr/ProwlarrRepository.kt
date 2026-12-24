package io.github.arrdock.data.prowlarr

import io.github.arrdock.core.model.ProwlarrHealth
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class ProwlarrRepository {
    private val json = NetworkFactory.json
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun execute(config: ServiceConfig, path: String, method: String = "GET", body: String? = null): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("Prowlarr URL is empty")
        val urls = NetworkFactory.orderedUrls(ServiceType.PROWLARR.name, candidates)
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
                val rb = Request.Builder()
                    .url("$base$path")
                    .addHeader("X-Api-Key", config.apiKey)
                if (method == "POST") {
                    rb.post((body ?: "{}").toRequestBody(jsonMediaType))
                } else {
                    rb.get()
                }
                client.newCall(rb.build()).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val text = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) ApiResult.Success(text, elapsed)
                    else ApiResult.Error("Prowlarr HTTP ${resp.code}", resp.code)
                }
            }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
            if (result is ApiResult.Success) {
                NetworkFactory.markWorkingUrl(ServiceType.PROWLARR.name, base)
                return result
            }
            lastError = result as ApiResult.Error
            if (lastError.code == 401 || lastError.code == 403) {
                NetworkFactory.markWorkingUrl(ServiceType.PROWLARR.name, base)
                return lastError
            }
        }
        return lastError
    }

    suspend fun ping(config: ServiceConfig): ServiceHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ServiceHealth(ServiceType.PROWLARR, configured = false, online = false)
        }
        when (val res = execute(config, "/api/v1/system/status")) {
            is ApiResult.Success -> {
                val ver = runCatching {
                    json.parseToJsonElement(res.data).jsonObject["version"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                ServiceHealth(ServiceType.PROWLARR, configured = true, online = true, latencyMs = res.latencyMs, version = ver)
            }
            is ApiResult.Error -> ServiceHealth(ServiceType.PROWLARR, configured = true, online = false, error = res.message)
        }
    }

    suspend fun getHealth(config: ServiceConfig): ProwlarrHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ProwlarrHealth()
        val indexers = when (val res = execute(config, "/api/v1/indexer")) {
            is ApiResult.Success -> runCatching {
                json.parseToJsonElement(res.data).jsonArray
            }.getOrNull()
            is ApiResult.Error -> null
        } ?: return@withContext ProwlarrHealth()

        val failing = when (val res = execute(config, "/api/v1/indexerstatus")) {
            is ApiResult.Success -> runCatching {
                json.parseToJsonElement(res.data).jsonArray.mapNotNull { el ->
                    el.jsonObject["indexerId"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                }.toSet()
            }.getOrDefault(emptySet())
            is ApiResult.Error -> emptySet()
        }

        val enabled = indexers.filter { el ->
            el.jsonObject["enable"]?.jsonPrimitive?.booleanOrNull != false
        }
        val failingNames = enabled.mapNotNull { el ->
            val id = el.jsonObject["id"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
            if (id != null && id in failing) el.jsonObject["name"]?.jsonPrimitive?.contentOrNull else null
        }
        ProwlarrHealth(
            totalIndexers = enabled.size,
            healthyIndexers = (enabled.size - failingNames.size).coerceAtLeast(0),
            failingNames = failingNames
        )
    }

    suspend fun testAllIndexers(config: ServiceConfig): ApiResult<Unit> = withContext(Dispatchers.IO) {
        when (val res = execute(config, "/api/v1/indexer/testall", method = "POST", body = "{}")) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }

    suspend fun searchIndexers(
        config: ServiceConfig,
        query: String,
        limit: Int = 15
    ): ApiResult<List<io.github.arrdock.core.model.ProwlarrSearchResult>> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext ApiResult.Error("Prowlarr is not configured")
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext ApiResult.Success(emptyList())
        val encoded = java.net.URLEncoder.encode(trimmed, "UTF-8")
        when (val res = execute(config, "/api/v1/search?query=$encoded&type=search&limit=$limit")) {
            is ApiResult.Success -> runCatching {
                val arr = json.parseToJsonElement(res.data).jsonArray
                val items = arr.take(limit).mapNotNull { el ->
                    val obj = el.jsonObject
                    val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val guid = obj["guid"]?.jsonPrimitive?.contentOrNull ?: title
                    val indexer = obj["indexer"]?.jsonPrimitive?.contentOrNull ?: "Indexer"
                    val size = obj["size"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                    val seeders = obj["seeders"]?.jsonPrimitive?.contentOrNull?.toIntOrNull()
                    val dlUrl = obj["downloadUrl"]?.jsonPrimitive?.contentOrNull
                        ?: obj["magnetUrl"]?.jsonPrimitive?.contentOrNull
                    io.github.arrdock.core.model.ProwlarrSearchResult(
                        guid = guid,
                        title = title,
                        indexer = indexer,
                        sizeBytes = size,
                        seeders = seeders,
                        downloadUrl = dlUrl
                    )
                }.sortedByDescending { it.seeders ?: 0 }
                ApiResult.Success(items, res.latencyMs)
            }.getOrElse { ApiResult.Error("Failed to parse Prowlarr results") }
            is ApiResult.Error -> res
        }
    }

    suspend fun getSystemHealthChecks(config: ServiceConfig): List<io.github.arrdock.core.model.SystemHealthCheck> =
        withContext(Dispatchers.IO) {
            if (!config.isConfigured) return@withContext emptyList()
            when (val res = execute(config, "/api/v1/health")) {
                is ApiResult.Success -> runCatching {
                    json.parseToJsonElement(res.data).jsonArray.mapNotNull { el ->
                        val obj = el.jsonObject
                        val msg = obj["message"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
                            ?: return@mapNotNull null
                        io.github.arrdock.core.model.SystemHealthCheck(
                            source = ServiceType.PROWLARR,
                            type = obj["type"]?.jsonPrimitive?.contentOrNull ?: "warning",
                            message = msg,
                            wikiUrl = obj["wikiUrl"]?.jsonPrimitive?.contentOrNull
                        )
                    }
                }.getOrDefault(emptyList())
                is ApiResult.Error -> emptyList()
            }
        }
}
