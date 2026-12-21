package io.github.arrdock.core.network

import android.annotation.SuppressLint
import kotlinx.serialization.json.Json
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val latencyMs: Long = 0L) : ApiResult<T>
    data class Error(val message: String, val code: Int? = null) : ApiResult<Nothing>
}

object NetworkFactory {
    val json: Json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private class ScopedCookieJar : CookieJar {
        private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

        private fun scopeKey(url: HttpUrl): String = "${url.scheme}://${url.host}:${url.port}"

        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val hostCookies = store.getOrPut(scopeKey(url)) { mutableListOf() }
            synchronized(hostCookies) {
                cookies.forEach { newCookie ->
                    hostCookies.removeAll { it.name == newCookie.name && it.path == newCookie.path }
                    hostCookies.add(newCookie)
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val hostCookies = store[scopeKey(url)] ?: return emptyList()
            val now = System.currentTimeMillis()
            synchronized(hostCookies) {
                hostCookies.removeAll { it.expiresAt < now }
                return hostCookies.filter { it.matches(url) }
            }
        }
    }

    private val sharedCookieJar = ScopedCookieJar()

    // Remembers the last working base URL per logical service so Tailscale/remote switches stay instant.
    private val lastWorkingUrl = ConcurrentHashMap<String, String>()

    fun orderedUrls(cacheKey: String, candidates: List<String>): List<String> {
        val preferred = lastWorkingUrl[cacheKey]
        return if (preferred != null && preferred in candidates) {
            listOf(preferred) + candidates.filterNot { it == preferred }
        } else {
            candidates
        }
    }

    fun markWorkingUrl(cacheKey: String, url: String) {
        lastWorkingUrl[cacheKey] = url
    }

    fun clearWorkingUrl(cacheKey: String) {
        lastWorkingUrl.remove(cacheKey)
    }

    fun clearAllWorkingUrls() {
        lastWorkingUrl.clear()
    }

    private val baseStandardClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(sharedCookieJar)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    private val baseTrustAllClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(sharedCookieJar)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .also { applyTrustAll(it) }
            .build()
    }

    fun createClient(
        allowSelfSignedTls: Boolean = false,
        timeoutSeconds: Long = 10,
        connectTimeoutSeconds: Long = timeoutSeconds
    ): OkHttpClient {
        val base = if (allowSelfSignedTls) baseTrustAllClient else baseStandardClient
        return if (timeoutSeconds == 10L && connectTimeoutSeconds == 10L) {
            base
        } else {
            // Shares the exact same connection pool & dispatcher thread pool (zero extra overhead).
            base.newBuilder()
                .connectTimeout(connectTimeoutSeconds, TimeUnit.SECONDS)
                .readTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .writeTimeout(timeoutSeconds, TimeUnit.SECONDS)
                .build()
        }
    }

    @SuppressLint("TrustAllX509TrustManager", "CustomX509TrustManager")
    private fun applyTrustAll(builder: OkHttpClient.Builder) {
        val trustAll = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
            }
        )
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, trustAll, SecureRandom())
        }
        builder.sslSocketFactory(sslContext.socketFactory, trustAll[0] as X509TrustManager)
        builder.hostnameVerifier { _, _ -> true }
    }
}
