package io.github.arrdock.data.transmission

import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * Lightweight optional client for Transmission RPC (handles X-Transmission-Session-Id 409 handshake).
 */
class TransmissionRepository {
    private val json = NetworkFactory.json
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    @Volatile private var sessionId: String = ""

    private fun rpc(config: ServiceConfig, method: String): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("Transmission URL is empty")
        val cacheKey = if (config.instanceId == "default") ServiceType.TRANSMISSION.name else "${ServiceType.TRANSMISSION.name}:${config.instanceId}"
        val urls = NetworkFactory.orderedUrls(cacheKey, candidates)
        val connectTimeout = if (urls.size > 1) 2L else 10L
        val payload = "{\"method\":\"$method\"}"
        var lastError: ApiResult.Error = ApiResult.Error("Network error")

        for (base in urls) {
            val start = System.currentTimeMillis()
            val client = NetworkFactory.createClient(
                allowSelfSignedTls = config.allowSelfSignedTls,
                timeoutSeconds = 10L,
                connectTimeoutSeconds = connectTimeout
            )
            val endpoint = if (base.endsWith("/transmission/rpc")) base else "$base/transmission/rpc"

            fun buildReq(sid: String): Request {
                val b = Request.Builder()
                    .url(endpoint)
                    .post(payload.toRequestBody(jsonMedia))
                if (sid.isNotBlank()) b.addHeader("X-Transmission-Session-Id", sid)
                if (config.username.isNotBlank() || config.password.isNotBlank()) {
                    b.addHeader("Authorization", Credentials.basic(config.username, config.password))
                }
                return b.build()
            }

            val res = runCatching {
                client.newCall(buildReq(sessionId)).execute().use { resp ->
                    if (resp.code == 409) {
                        val newSid = resp.header("X-Transmission-Session-Id").orEmpty()
                        if (newSid.isNotBlank()) {
                            sessionId = newSid
                            client.newCall(buildReq(newSid)).execute().use { retry ->
                                val elapsed = System.currentTimeMillis() - start
                                val body = retry.body?.string().orEmpty()
                                if (retry.isSuccessful) ApiResult.Success(body, elapsed)
                                else ApiResult.Error("Transmission HTTP ${retry.code}", retry.code)
                            }
                        } else {
                            ApiResult.Error("Transmission missing session header", 409)
                        }
                    } else {
                        val elapsed = System.currentTimeMillis() - start
                        val body = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) ApiResult.Success(body, elapsed)
                        else ApiResult.Error("Transmission HTTP ${resp.code}", resp.code)
                    }
                }
            }.getOrElse { ApiResult.Error(it.message ?: "Network error") }

            if (res is ApiResult.Success) {
                NetworkFactory.markWorkingUrl(cacheKey, base)
                return res
            }
            lastError = res as ApiResult.Error
            if (lastError.code == 401 || lastError.code == 403) {
                NetworkFactory.markWorkingUrl(cacheKey, base)
                return lastError
            }
        }
        return lastError
    }

    suspend fun ping(config: ServiceConfig): ServiceHealth = withContext(Dispatchers.IO) {
        if (!config.isConfigured) {
            return@withContext ServiceHealth(ServiceType.TRANSMISSION, configured = false, online = false)
        }
        when (val res = rpc(config, "session-get")) {
            is ApiResult.Success -> {
                val version = runCatching {
                    json.parseToJsonElement(res.data).jsonObject["arguments"]
                        ?.jsonObject?.get("version")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                ServiceHealth(
                    type = ServiceType.TRANSMISSION,
                    configured = true,
                    online = true,
                    latencyMs = res.latencyMs,
                    version = version
                )
            }
            is ApiResult.Error -> ServiceHealth(
                type = ServiceType.TRANSMISSION,
                configured = true,
                online = false,
                error = res.message
            )
        }
    }

    suspend fun getTransferSpeeds(config: ServiceConfig): Pair<Long, Long> = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext 0L to 0L
        when (val res = rpc(config, "session-stats")) {
            is ApiResult.Success -> runCatching {
                val args = json.parseToJsonElement(res.data).jsonObject["arguments"]?.jsonObject
                val dl = args?.get("downloadSpeed")?.jsonPrimitive?.longOrNull ?: 0L
                val ul = args?.get("uploadSpeed")?.jsonPrimitive?.longOrNull ?: 0L
                dl to ul
            }.getOrDefault(0L to 0L)
            is ApiResult.Error -> 0L to 0L
        }
    }
}
