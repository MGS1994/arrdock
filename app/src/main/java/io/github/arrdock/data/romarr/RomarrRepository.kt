package io.github.arrdock.data.romarr

import io.github.arrdock.core.model.RomarrStatus
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.Request

/**
 * Optional / Beta integration for ROMarr (default port 6868).
 * Uses X-Api-Key header auth, Dual-URL failover, optional self-signed TLS,
 * and tolerant JSON parsing across ROMarr /api/v1/* releases.
 */
class RomarrRepository {
    private val json = NetworkFactory.json

    private fun execute(config: ServiceConfig, path: String, authenticated: Boolean = true): ApiResult<String> {
        val candidates = config.candidateUrls()
        if (candidates.isEmpty()) return ApiResult.Error("ROMarr URL is empty")
        val cacheKey = if (config.instanceId == "default") ServiceType.ROMARR.name else "${ServiceType.ROMARR.name}:${config.instanceId}"
        val urls = NetworkFactory.orderedUrls(cacheKey, candidates)
        val connectTimeout = if (urls.size > 1) 2L else 10L
        var lastError: ApiResult.Error = ApiResult.Error("Network error")
        for (base in urls) {
            val start = System.currentTimeMillis()
            val result = runCatching {
                val client = NetworkFactory.createClient(config.allowSelfSignedTls, 10L, connectTimeout)
                val rb = Request.Builder()
                    .url("$base$path")
                    .get()
                if (authenticated && config.apiKey.isNotBlank()) {
                    rb.addHeader("X-Api-Key", config.apiKey)
                }
                client.newCall(rb.build()).execute().use { resp ->
                    val elapsed = System.currentTimeMillis() - start
                    val text = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) ApiResult.Success(text, elapsed)
                    else ApiResult.Error("ROMarr HTTP ${resp.code}", resp.code)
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
            return@withContext ServiceHealth(ServiceType.ROMARR, configured = false, online = false)
        }
        // Prefer authenticated /api/v1/system/status so Test Connection verifies API key too.
        when (val statusRes = execute(config, "/api/v1/system/status", authenticated = true)) {
            is ApiResult.Success -> {
                val ver = runCatching {
                    val obj = json.parseToJsonElement(statusRes.data).jsonObject
                    obj.stringOf("version", "app_version", "appVersion")
                }.getOrNull()
                ServiceHealth(
                    type = ServiceType.ROMARR,
                    configured = true,
                    online = true,
                    latencyMs = statusRes.latencyMs,
                    version = ver
                )
            }
            is ApiResult.Error -> {
                // If auth failed explicitly, surface that directly instead of masking it with /api/health.
                if (statusRes.code == 401 || statusRes.code == 403) {
                    return@withContext ServiceHealth(
                        type = ServiceType.ROMARR,
                        configured = true,
                        online = false,
                        error = "Auth failed (${statusRes.code}) — check ROMarr API key"
                    )
                }
                // Fallback to /api/health for older/minimal ROMarr deployments.
                when (val healthRes = execute(config, "/api/health", authenticated = false)) {
                    is ApiResult.Success -> {
                        val ver = runCatching {
                            json.parseToJsonElement(healthRes.data).jsonObject.stringOf("version", "app_version")
                        }.getOrNull()
                        ServiceHealth(
                            type = ServiceType.ROMARR,
                            configured = true,
                            online = true,
                            latencyMs = healthRes.latencyMs,
                            version = ver
                        )
                    }
                    is ApiResult.Error -> ServiceHealth(
                        type = ServiceType.ROMARR,
                        configured = true,
                        online = false,
                        error = statusRes.message
                    )
                }
            }
        }
    }

    suspend fun getStatus(config: ServiceConfig): RomarrStatus = withContext(Dispatchers.IO) {
        if (!config.isConfigured) return@withContext RomarrStatus()

        var gamesCount = 0
        var wantedCount = 0
        var queueCount = 0
        var activeDownloads = 0
        var dlSpeed = 0L

        when (val sys = execute(config, "/api/v1/system/status")) {
            is ApiResult.Success -> runCatching {
                val obj = json.parseToJsonElement(sys.data).jsonObject
                gamesCount = obj.intOf("games_count", "gamesCount", "total_games", "totalGames", "library_count", "libraryCount") ?: 0
                wantedCount = obj.intOf("wanted_count", "wantedCount", "missing_count", "missingCount") ?: 0
                queueCount = obj.intOf("queue_count", "queueCount", "active_downloads", "activeDownloads") ?: 0
                val libraryObj = obj["library"]?.jsonObjectOrNull()
                if (gamesCount == 0 && libraryObj != null) {
                    gamesCount = libraryObj.intOf("total", "games", "count") ?: 0
                }
                val wantedObj = obj["wanted"]?.jsonObjectOrNull()
                if (wantedCount == 0 && wantedObj != null) {
                    wantedCount = wantedObj.intOf("total", "count", "missing") ?: 0
                }
            }
            is ApiResult.Error -> Unit
        }

        // Live multi-downloader progress monitor (added in ROMarr v1.32.0+)
        when (val mon = execute(config, "/api/v1/downloads/monitor")) {
            is ApiResult.Success -> runCatching {
                val obj = json.parseToJsonElement(mon.data).jsonObject
                val summary = obj["summary"]?.jsonObjectOrNull() ?: obj
                dlSpeed = summary.longOf("total_speed_bps", "speed_bps", "dl_speed", "download_speed", "totalSpeed") ?: 0L
                val jobs = obj["jobs"]?.jsonArrayOrNull() ?: obj["items"]?.jsonArrayOrNull() ?: obj["downloads"]?.jsonArrayOrNull()
                if (jobs != null) {
                    queueCount = maxOf(queueCount, jobs.size)
                    activeDownloads = jobs.count { el ->
                        val state = el.jsonObjectOrNull()?.stringOf("state", "status")?.lowercase().orEmpty()
                        state.contains("download") || state.contains("active") || state.contains("fetch")
                    }
                } else {
                    activeDownloads = summary.intOf("active_count", "activeCount", "active") ?: activeDownloads
                    queueCount = maxOf(queueCount, summary.intOf("total_count", "totalCount", "count") ?: 0)
                }
            }
            is ApiResult.Error -> Unit
        }

        RomarrStatus(
            activeDownloads = activeDownloads,
            queueCount = queueCount,
            wantedCount = wantedCount,
            dlSpeedBytesPerSec = dlSpeed,
            gamesCount = gamesCount
        )
    }

    private fun JsonObject.stringOf(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { k -> this[k]?.jsonPrimitiveOrNull()?.contentOrNull?.takeIf { it.isNotBlank() } }

    private fun JsonObject.intOf(vararg keys: String): Int? =
        keys.firstNotNullOfOrNull { k -> this[k]?.jsonPrimitiveOrNull()?.intOrNull }

    private fun JsonObject.longOf(vararg keys: String): Long? =
        keys.firstNotNullOfOrNull { k -> this[k]?.jsonPrimitiveOrNull()?.longOrNull }

    private fun JsonElement.jsonObjectOrNull() = runCatching { this.jsonObject }.getOrNull()
    private fun JsonElement.jsonArrayOrNull() = runCatching { this.jsonArray }.getOrNull()
    private fun JsonElement.jsonPrimitiveOrNull() = runCatching { this.jsonPrimitive }.getOrNull()
}
