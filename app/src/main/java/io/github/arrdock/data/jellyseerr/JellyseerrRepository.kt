package io.github.arrdock.data.jellyseerr

import io.github.arrdock.core.model.JellyseerrRequest
import io.github.arrdock.core.model.SeerrCounts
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
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class JellyseerrRepository {
    private val json = NetworkFactory.json
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun execute(config: ServiceConfig, path: String, method: String = "GET"): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("Seerr URL is empty")
        val urls = NetworkFactory.orderedUrls(ServiceType.JELLYSEERR.name, candidates)
        val connectTimeout = if (urls.size > 1) 2L else 10L
        var lastError: ApiResult.Error = ApiResult.Error("Network error")
        for (base in urls) {
            val start = System.currentTimeMillis()
            val result = runCatching {
                val client = NetworkFactory.createClient(config.allowSelfSignedTls, 10L, connectTimeout)
                val rb = Request.Builder()
                    .url("$base$path")
                    .addHeader("X-Api-Key", config.apiKey)
                if (method == "POST") {
                    rb.post("{}".toRequestBody(jsonMediaType))
                } else {
                    rb.get()
                }
                client.newCall(rb.build()).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val text = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) ApiResult.Success(text, elapsed)
                    else ApiResult.Error("Seerr HTTP ${resp.code}", resp.code)
                }
            }.getOrElse { ApiResult.Error(it.message ?: "Network error") }
            if (result is ApiResult.Success) {
                NetworkFactory.markWorkingUrl(ServiceType.JELLYSEERR.name, base)
                return result
            }
            lastError = result as ApiResult.Error
            if (lastError.code == 401 || lastError.code == 403) {
                NetworkFactory.markWorkingUrl(ServiceType.JELLYSEERR.name, base)
                return lastError
            }
        }
        return lastError
    }

    suspend fun ping(config: ServiceConfig): ServiceHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ServiceHealth(ServiceType.JELLYSEERR, configured = false, online = false)
        }
        when (val res = execute(config, "/api/v1/status")) {
            is ApiResult.Success -> {
                val ver = runCatching {
                    json.parseToJsonElement(res.data).jsonObject["version"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                ServiceHealth(ServiceType.JELLYSEERR, configured = true, online = true, latencyMs = res.latencyMs, version = ver)
            }
            is ApiResult.Error -> ServiceHealth(ServiceType.JELLYSEERR, configured = true, online = false, error = res.message)
        }
    }

    suspend fun getRequestCounts(config: ServiceConfig): SeerrCounts = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext SeerrCounts()
        when (val res = execute(config, "/api/v1/request/count")) {
            is ApiResult.Success -> runCatching {
                val obj = json.parseToJsonElement(res.data).jsonObject
                SeerrCounts(
                    pending = obj["pending"]?.jsonPrimitive?.intOrNull ?: 0,
                    approved = obj["approved"]?.jsonPrimitive?.intOrNull ?: 0,
                    available = obj["available"]?.jsonPrimitive?.intOrNull ?: 0,
                    completed = obj["completed"]?.jsonPrimitive?.intOrNull ?: 0
                )
            }.getOrDefault(SeerrCounts())
            is ApiResult.Error -> SeerrCounts()
        }
    }

    suspend fun getPendingRequests(config: ServiceConfig): List<JellyseerrRequest> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext emptyList()
        when (val res = execute(config, "/api/v1/request?take=10&filter=pending&sort=added")) {
            is ApiResult.Success -> runCatching {
                val results = json.parseToJsonElement(res.data).jsonObject["results"]?.jsonArray ?: return@runCatching emptyList()
                results.mapNotNull { el ->
                    val obj = el.jsonObject
                    val id = obj["id"]?.jsonPrimitive?.intOrNull ?: return@mapNotNull null
                    val mediaObj = obj["media"]?.jsonObject
                    val mediaType = obj["type"]?.jsonPrimitive?.contentOrNull ?: mediaObj?.get("mediaType")?.jsonPrimitive?.contentOrNull ?: "media"
                    val tmdbId = mediaObj?.get("tmdbId")?.jsonPrimitive?.contentOrNull ?: id.toString()
                    val user = obj["requestedBy"]?.jsonObject?.get("displayName")?.jsonPrimitive?.contentOrNull
                        ?: obj["requestedBy"]?.jsonObject?.get("email")?.jsonPrimitive?.contentOrNull
                        ?: "User"
                    val status = obj["status"]?.jsonPrimitive?.intOrNull ?: 1
                    JellyseerrRequest(
                        id = id,
                        title = "${mediaType.replaceFirstChar { it.uppercase() }} #$tmdbId",
                        mediaType = mediaType,
                        requestedBy = user,
                        status = status
                    )
                }
            }.getOrDefault(emptyList())
            is ApiResult.Error -> emptyList()
        }
    }

    suspend fun approveRequest(config: ServiceConfig, requestId: Int): ApiResult<Unit> = withContext(Dispatchers.IO) {
        when (val res = execute(config, "/api/v1/request/$requestId/approve", method = "POST")) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }

    suspend fun declineRequest(config: ServiceConfig, requestId: Int): ApiResult<Unit> = withContext(Dispatchers.IO) {
        when (val res = execute(config, "/api/v1/request/$requestId/decline", method = "POST")) {
            is ApiResult.Success -> ApiResult.Success(Unit)
            is ApiResult.Error -> res
        }
    }
}
