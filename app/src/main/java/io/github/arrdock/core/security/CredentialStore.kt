package io.github.arrdock.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

interface CredentialStore {
    val configs: StateFlow<Map<ServiceType, ServiceConfig>>
    val pollingIntervalSeconds: StateFlow<Int>

    fun getConfig(type: ServiceType): ServiceConfig
    fun saveConfig(config: ServiceConfig)
    fun setPollingIntervalSeconds(seconds: Int)
    fun clearAll()
}

/**
 * Local-only vault backed by Android Keystore via EncryptedSharedPreferences.
 * Isolated behind [CredentialStore] so swapping to Tink + DataStore later is a single-file change.
 */
class EncryptedCredentialStore(context: Context) : CredentialStore {

    private val json = Json { ignoreUnknownKeys = true }

    private val prefs: SharedPreferences = createEncryptedPrefs(context)

    private val _configs = MutableStateFlow(loadAllConfigs())
    override val configs: StateFlow<Map<ServiceType, ServiceConfig>> = _configs.asStateFlow()

    private val _pollingIntervalSeconds = MutableStateFlow(prefs.getInt(KEY_POLL_SECONDS, 5))
    override val pollingIntervalSeconds: StateFlow<Int> = _pollingIntervalSeconds.asStateFlow()

    override fun getConfig(type: ServiceType): ServiceConfig =
        _configs.value[type] ?: ServiceConfig(type = type)

    override fun saveConfig(config: ServiceConfig) {
        val encoded = json.encodeToString(config)
        prefs.edit().putString(keyFor(config.type), encoded).apply()
        _configs.value = _configs.value.toMutableMap().apply { put(config.type, config) }
    }

    override fun setPollingIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 60) // 0 = manual only
        prefs.edit().putInt(KEY_POLL_SECONDS, clamped).apply()
        _pollingIntervalSeconds.value = clamped
    }

    override fun clearAll() {
        prefs.edit().clear().apply()
        _configs.value = ServiceType.entries.associateWith { ServiceConfig(type = it) }
        _pollingIntervalSeconds.value = 5
    }

    private fun loadAllConfigs(): Map<ServiceType, ServiceConfig> =
        ServiceType.entries.associateWith { type ->
            val raw = prefs.getString(keyFor(type), null)
            if (raw.isNullOrBlank()) {
                ServiceConfig(type = type)
            } else {
                runCatching { json.decodeFromString<ServiceConfig>(raw) }
                    .getOrDefault(ServiceConfig(type = type))
            }
        }

    private fun keyFor(type: ServiceType): String = "service_${type.name.lowercase()}"

    companion object {
        private const val PREFS_FILE = "arrdock_secure_vault"
        private const val KEY_POLL_SECONDS = "poll_interval_seconds"

        private fun createEncryptedPrefs(context: Context): SharedPreferences {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            return EncryptedSharedPreferences.create(
                context,
                PREFS_FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }
    }
}
