package io.github.arrdock.data.sabnzbd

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
import okhttp3.Request
import java.net.URLEncoder

/**
 * Lightweight optional client for SABnzbd (Usenet).
 */
class SabnzbdRepository {
    private val json = NetworkFactory.json

    private fun get(config: ServiceConfig, query: String): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("SABnzbd URL is empty")
        val cacheKey = if (config.instanceId == "default") ServiceType.SABNZBD.name else "${ServiceType.SABNZBD.name}:${config.instanceId}"
        val urls = NetworkFactory.orderedUrls(cacheKey, candidates)
        val connectTimeout = if (urls.size > 1) 2L else 10L
        var lastError: ApiResult.Error = ApiResult.Error("Network error")
        val encodedKey = URLEncoder.encode(config.apiKey.trim(), "UTF-8")
        for (base in urls) {
            val start = System.currentTimeMillis()
            val res = runCatching {
                val client = NetworkFactory.createClient(
                    allowSelfSignedTls = config.allowSelfSignedTls,
                    timeoutSeconds = 10L,
                    connectTimeoutSeconds = connectTimeout
                )
                val req = Request.Builder()
                    .url("$base/api?$query&apikey=$encodedKey&output=json")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val body = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) ApiResult.Success(body, elapsed)
                    else ApiResult.Error("SABnzbd HTTP ${resp.code}", resp.code)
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
            return@withContext ServiceHealth(ServiceType.SABNZBD, configured = false, online = false)
        }
        when (val res = get(config, "mode=version")) {
            is ApiResult.Success -> {
                val version = runCatching {
                    json.parseToJsonElement(res.data).jsonObject["version"]?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                ServiceHealth(
                    type = ServiceType.SABNZBD,
                    configured = true,
                    online = true,
                    latencyMs = res.latencyMs,
                    version = version
                )
            }
            is ApiResult.Error -> ServiceHealth(
                type = ServiceType.SABNZBD,
                configured = true,
                online = false,
                error = res.message
            )
        }
    }

    suspend fun getSpeedBytesPerSec(config: ServiceConfig): Long = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext 0L
        when (val res = get(config, "mode=queue&limit=1")) {
            is ApiResult.Success -> runCatching {
                val kbStr = json.parseToJsonElement(res.data).jsonObject["queue"]
                    ?.jsonObject?.get("kbpersec")?.jsonPrimitive?.contentOrNull
                ((kbStr?.toDoubleOrNull() ?: 0.0) * 1024.0).toLong()
            }.getOrDefault(0L)
            is ApiResult.Error -> 0L
        }
    }
}
