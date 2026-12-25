package io.github.arrdock.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.Keep
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import io.github.arrdock.core.model.AccentTheme
import io.github.arrdock.core.model.CockpitCardId
import io.github.arrdock.core.model.QueueSwipeAction
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.network.NetworkFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.KeyStore

@Keep
@Serializable
internal data class BackupPayload(
    val version: Int = 2,
    val pollingIntervalSeconds: Int = 5,
    val services: List<ServiceConfig> = emptyList(),
    val extraInstances: List<ServiceConfig> = emptyList()
)

interface CredentialStore {
    val configs: StateFlow<Map<ServiceType, ServiceConfig>>
    val extraInstances: StateFlow<List<ServiceConfig>>
    val pollingIntervalSeconds: StateFlow<Int>
    val autoCheckUpdates: StateFlow<Boolean>
    val appLockEnabled: StateFlow<Boolean>
    val localAlertsEnabled: StateFlow<Boolean>
    val accentTheme: StateFlow<AccentTheme>
    val oledPureBlack: StateFlow<Boolean>
    val libraryGridView: StateFlow<Boolean>
    val queueSwipeLeft: StateFlow<QueueSwipeAction>
    val queueSwipeRight: StateFlow<QueueSwipeAction>
    val freeSpacePauseGb: StateFlow<Int>
    val freeSpaceUseAltSpeed: StateFlow<Boolean>
    val defaultJellyfinPackage: StateFlow<String>
    val lastManualImportFolder: StateFlow<String>
    val cockpitCardOrder: StateFlow<List<CockpitCardId>>
    val hiddenCockpitCards: StateFlow<Set<CockpitCardId>>

    fun getConfig(type: ServiceType): ServiceConfig
    fun saveConfig(config: ServiceConfig)
    fun saveExtraInstance(config: ServiceConfig)
    fun removeExtraInstance(type: ServiceType, instanceId: String)
    fun setPollingIntervalSeconds(seconds: Int)
    fun setAutoCheckUpdates(enabled: Boolean)
    fun setAppLockEnabled(enabled: Boolean)
    fun setLocalAlertsEnabled(enabled: Boolean)
    fun setAccentTheme(theme: AccentTheme)
    fun setOledPureBlack(enabled: Boolean)
    fun setLibraryGridView(enabled: Boolean)
    fun setQueueSwipeLeft(action: QueueSwipeAction)
    fun setQueueSwipeRight(action: QueueSwipeAction)
    fun setFreeSpacePauseGb(gb: Int)
    fun setFreeSpaceUseAltSpeed(useAltSpeed: Boolean)
    fun setDefaultJellyfinPackage(packageName: String)
    fun setLastManualImportFolder(folder: String)
    fun setCockpitCardOrder(order: List<CockpitCardId>)
    fun setCockpitCardHidden(card: CockpitCardId, hidden: Boolean)
    fun exportJson(passphrase: String? = null): String
    fun importJson(raw: String, passphrase: String? = null): Result<Int>
    fun getLastProfileId(type: ServiceType): Int?
    fun getLastRootFolder(type: ServiceType): String?
    fun saveLastAddSelection(type: ServiceType, profileId: Int, rootFolderPath: String)
    fun clearAll()
}

/**
 * Local-only vault backed by Android Keystore via EncryptedSharedPreferences.
 * Isolated behind [CredentialStore] so swapping to Tink + DataStore later is a single-file change.
 */
class EncryptedCredentialStore(context: Context) : CredentialStore {

    private val json = NetworkFactory.json
    private val prettyJson = Json { prettyPrint = true }

    private val prefs: SharedPreferences = createEncryptedPrefsSafely(context)

    private val _configs = MutableStateFlow(loadAllConfigs())
    override val configs: StateFlow<Map<ServiceType, ServiceConfig>> = _configs.asStateFlow()

    private val _extraInstances = MutableStateFlow(loadExtraInstances())
    override val extraInstances: StateFlow<List<ServiceConfig>> = _extraInstances.asStateFlow()

    private val _pollingIntervalSeconds = MutableStateFlow(prefs.getInt(KEY_POLL_SECONDS, 5))
    override val pollingIntervalSeconds: StateFlow<Int> = _pollingIntervalSeconds.asStateFlow()

    private val _autoCheckUpdates = MutableStateFlow(prefs.getBoolean(KEY_AUTO_CHECK_UPDATES, true))
    override val autoCheckUpdates: StateFlow<Boolean> = _autoCheckUpdates.asStateFlow()

    private val _appLockEnabled = MutableStateFlow(prefs.getBoolean(KEY_APP_LOCK, false))
    override val appLockEnabled: StateFlow<Boolean> = _appLockEnabled.asStateFlow()

    private val _localAlertsEnabled = MutableStateFlow(prefs.getBoolean(KEY_LOCAL_ALERTS, false))
    override val localAlertsEnabled: StateFlow<Boolean> = _localAlertsEnabled.asStateFlow()

    private val _accentTheme = MutableStateFlow(
        runCatching {
            AccentTheme.valueOf(prefs.getString(KEY_ACCENT_THEME, AccentTheme.CYAN.name) ?: AccentTheme.CYAN.name)
        }.getOrDefault(AccentTheme.CYAN)
    )
    override val accentTheme: StateFlow<AccentTheme> = _accentTheme.asStateFlow()

    private val _oledPureBlack = MutableStateFlow(prefs.getBoolean(KEY_OLED_PURE_BLACK, false))
    override val oledPureBlack: StateFlow<Boolean> = _oledPureBlack.asStateFlow()

    private val _libraryGridView = MutableStateFlow(prefs.getBoolean(KEY_LIBRARY_GRID_VIEW, false))
    override val libraryGridView: StateFlow<Boolean> = _libraryGridView.asStateFlow()

    private val _queueSwipeLeft = MutableStateFlow(
        runCatching {
            QueueSwipeAction.valueOf(prefs.getString(KEY_SWIPE_LEFT, QueueSwipeAction.DELETE.name) ?: QueueSwipeAction.DELETE.name)
        }.getOrDefault(QueueSwipeAction.DELETE)
    )
    override val queueSwipeLeft: StateFlow<QueueSwipeAction> = _queueSwipeLeft.asStateFlow()

    private val _queueSwipeRight = MutableStateFlow(
        runCatching {
            QueueSwipeAction.valueOf(prefs.getString(KEY_SWIPE_RIGHT, QueueSwipeAction.PAUSE_RESUME.name) ?: QueueSwipeAction.PAUSE_RESUME.name)
        }.getOrDefault(QueueSwipeAction.PAUSE_RESUME)
    )
    override val queueSwipeRight: StateFlow<QueueSwipeAction> = _queueSwipeRight.asStateFlow()

    private val _freeSpacePauseGb = MutableStateFlow(prefs.getInt(KEY_FREE_SPACE_GB, 0))
    override val freeSpacePauseGb: StateFlow<Int> = _freeSpacePauseGb.asStateFlow()

    private val _freeSpaceUseAltSpeed = MutableStateFlow(prefs.getBoolean(KEY_FREE_SPACE_ALT_SPEED, true))
    override val freeSpaceUseAltSpeed: StateFlow<Boolean> = _freeSpaceUseAltSpeed.asStateFlow()

    private val _defaultJellyfinPackage = MutableStateFlow(prefs.getString(KEY_JELLYFIN_CLIENT_PKG, "") ?: "")
    override val defaultJellyfinPackage: StateFlow<String> = _defaultJellyfinPackage.asStateFlow()

    private val _lastManualImportFolder = MutableStateFlow(prefs.getString(KEY_LAST_IMPORT_FOLDER, "") ?: "")
    override val lastManualImportFolder: StateFlow<String> = _lastManualImportFolder.asStateFlow()

    private val _cockpitCardOrder = MutableStateFlow(loadCardOrder())
    override val cockpitCardOrder: StateFlow<List<CockpitCardId>> = _cockpitCardOrder.asStateFlow()

    private val _hiddenCockpitCards = MutableStateFlow(loadHiddenCards())
    override val hiddenCockpitCards: StateFlow<Set<CockpitCardId>> = _hiddenCockpitCards.asStateFlow()

    override fun getConfig(type: ServiceType): ServiceConfig =
        _configs.value[type] ?: ServiceConfig(type = type)

    override fun saveConfig(config: ServiceConfig) {
        val encoded = json.encodeToString(config)
        // commit() guarantees synchronous disk flush so quick app close never drops credentials.
        prefs.edit().putString(keyFor(config.type), encoded).commit()
        _configs.value = _configs.value.toMutableMap().apply { put(config.type, config) }
    }

    override fun saveExtraInstance(config: ServiceConfig) {
        val normalizedId = config.instanceId.trim().ifBlank { "inst_${System.currentTimeMillis()}" }
        val updated = config.copy(instanceId = normalizedId)
        val next = _extraInstances.value
            .filterNot { it.type == updated.type && it.instanceId == updated.instanceId } + updated
        prefs.edit().putString(KEY_EXTRA_INSTANCES, json.encodeToString(next)).commit()
        _extraInstances.value = next
    }

    override fun removeExtraInstance(type: ServiceType, instanceId: String) {
        val next = _extraInstances.value.filterNot { it.type == type && it.instanceId == instanceId }
        prefs.edit().putString(KEY_EXTRA_INSTANCES, json.encodeToString(next)).commit()
        _extraInstances.value = next
    }

    override fun setPollingIntervalSeconds(seconds: Int) {
        val clamped = seconds.coerceIn(0, 60) // 0 = manual only
        prefs.edit().putInt(KEY_POLL_SECONDS, clamped).commit()
        _pollingIntervalSeconds.value = clamped
    }

    override fun setAutoCheckUpdates(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_CHECK_UPDATES, enabled).commit()
        _autoCheckUpdates.value = enabled
    }

    override fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK, enabled).commit()
        _appLockEnabled.value = enabled
    }

    override fun setLocalAlertsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LOCAL_ALERTS, enabled).commit()
        _localAlertsEnabled.value = enabled
    }

    override fun setAccentTheme(theme: AccentTheme) {
        prefs.edit().putString(KEY_ACCENT_THEME, theme.name).commit()
        _accentTheme.value = theme
    }

    override fun setOledPureBlack(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_OLED_PURE_BLACK, enabled).commit()
        _oledPureBlack.value = enabled
    }

    override fun setLibraryGridView(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_LIBRARY_GRID_VIEW, enabled).commit()
        _libraryGridView.value = enabled
    }

    override fun setQueueSwipeLeft(action: QueueSwipeAction) {
        prefs.edit().putString(KEY_SWIPE_LEFT, action.name).commit()
        _queueSwipeLeft.value = action
    }

    override fun setQueueSwipeRight(action: QueueSwipeAction) {
        prefs.edit().putString(KEY_SWIPE_RIGHT, action.name).commit()
        _queueSwipeRight.value = action
    }

    override fun setFreeSpacePauseGb(gb: Int) {
        val clamped = gb.coerceIn(0, 5000)
        prefs.edit().putInt(KEY_FREE_SPACE_GB, clamped).commit()
        _freeSpacePauseGb.value = clamped
    }

    override fun setFreeSpaceUseAltSpeed(useAltSpeed: Boolean) {
        prefs.edit().putBoolean(KEY_FREE_SPACE_ALT_SPEED, useAltSpeed).commit()
        _freeSpaceUseAltSpeed.value = useAltSpeed
    }

    override fun setDefaultJellyfinPackage(packageName: String) {
        val cleaned = packageName.trim()
        prefs.edit().putString(KEY_JELLYFIN_CLIENT_PKG, cleaned).commit()
        _defaultJellyfinPackage.value = cleaned
    }

    override fun setLastManualImportFolder(folder: String) {
        val cleaned = folder.trim()
        prefs.edit().putString(KEY_LAST_IMPORT_FOLDER, cleaned).commit()
        _lastManualImportFolder.value = cleaned
    }

    override fun setCockpitCardOrder(order: List<CockpitCardId>) {
        val normalized = (order + CockpitCardId.entries).distinct()
        prefs.edit().putString(KEY_COCKPIT_ORDER, normalized.joinToString(",") { it.name }).commit()
        _cockpitCardOrder.value = normalized
    }

    override fun setCockpitCardHidden(card: CockpitCardId, hidden: Boolean) {
        if (card == CockpitCardId.HERO) return // Hero card is always visible
        val next = if (hidden) _hiddenCockpitCards.value + card else _hiddenCockpitCards.value - card
        prefs.edit().putString(KEY_COCKPIT_HIDDEN, next.joinToString(",") { it.name }).commit()
        _hiddenCockpitCards.value = next
    }

    override fun exportJson(passphrase: String?): String {
        val payload = BackupPayload(
            version = 2,
            pollingIntervalSeconds = _pollingIntervalSeconds.value,
            services = ServiceType.entries.map { getConfig(it) },
            extraInstances = _extraInstances.value
        )
        val plain = prettyJson.encodeToString(payload)
        return if (!passphrase.isNullOrBlank()) {
            BackupCrypto.encrypt(plain, passphrase)
        } else {
            plain
        }
    }

    override fun importJson(raw: String, passphrase: String?): Result<Int> = runCatching {
        val decoded = if (BackupCrypto.isEncrypted(raw)) {
            require(!passphrase.isNullOrBlank()) { "Passphrase required for encrypted backup" }
            BackupCrypto.decrypt(raw, passphrase)
        } else {
            raw
        }
        val payload = json.decodeFromString<BackupPayload>(decoded)
        payload.services.forEach { saveConfig(it) }
        payload.extraInstances.forEach { saveExtraInstance(it) }
        setPollingIntervalSeconds(payload.pollingIntervalSeconds)
        (payload.services + payload.extraInstances).count { it.baseUrl.isNotBlank() || it.remoteBaseUrl.isNotBlank() }
    }

    override fun getLastProfileId(type: ServiceType): Int? {
        val v = prefs.getInt("last_profile_${type.name.lowercase()}", -1)
        return if (v >= 0) v else null
    }

    override fun getLastRootFolder(type: ServiceType): String? =
        prefs.getString("last_folder_${type.name.lowercase()}", null)

    override fun saveLastAddSelection(type: ServiceType, profileId: Int, rootFolderPath: String) {
        prefs.edit()
            .putInt("last_profile_${type.name.lowercase()}", profileId)
            .putString("last_folder_${type.name.lowercase()}", rootFolderPath)
            .apply()
    }

    override fun clearAll() {
        prefs.edit().clear().commit()
        _configs.value = ServiceType.entries.associateWith { ServiceConfig(type = it) }
        _pollingIntervalSeconds.value = 5
        _autoCheckUpdates.value = true
        _appLockEnabled.value = false
        _localAlertsEnabled.value = false
        _accentTheme.value = AccentTheme.CYAN
        _libraryGridView.value = false
        _queueSwipeLeft.value = QueueSwipeAction.DELETE
        _queueSwipeRight.value = QueueSwipeAction.PAUSE_RESUME
        _freeSpacePauseGb.value = 0
        _freeSpaceUseAltSpeed.value = true
        _defaultJellyfinPackage.value = ""
        _lastManualImportFolder.value = ""
        _extraInstances.value = emptyList()
        _oledPureBlack.value = false
        _cockpitCardOrder.value = CockpitCardId.entries.toList()
        _hiddenCockpitCards.value = emptySet()
    }

    private fun loadExtraInstances(): List<ServiceConfig> {
        val raw = prefs.getString(KEY_EXTRA_INSTANCES, null) ?: return emptyList()
        if (raw.isBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<ServiceConfig>>(raw) }.getOrDefault(emptyList())
    }

    private fun loadCardOrder(): List<CockpitCardId> {
        val raw = prefs.getString(KEY_COCKPIT_ORDER, null)
        if (raw.isNullOrBlank()) return CockpitCardId.entries.toList()
        val parsed = raw.split(",").mapNotNull { runCatching { CockpitCardId.valueOf(it.trim()) }.getOrNull() }
        return (parsed + CockpitCardId.entries).distinct()
    }

    private fun loadHiddenCards(): Set<CockpitCardId> {
        val raw = prefs.getString(KEY_COCKPIT_HIDDEN, null)
        if (raw.isNullOrBlank()) return emptySet()
        return raw.split(",").mapNotNull { runCatching { CockpitCardId.valueOf(it.trim()) }.getOrNull() }
            .filterNot { it == CockpitCardId.HERO }
            .toSet()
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
        private const val KEY_EXTRA_INSTANCES = "extra_service_instances"
        private const val KEY_POLL_SECONDS = "poll_interval_seconds"
        private const val KEY_AUTO_CHECK_UPDATES = "auto_check_updates"
        private const val KEY_APP_LOCK = "app_lock_enabled"
        private const val KEY_LOCAL_ALERTS = "local_alerts_enabled"
        private const val KEY_ACCENT_THEME = "accent_theme"
        private const val KEY_OLED_PURE_BLACK = "oled_pure_black"
        private const val KEY_LIBRARY_GRID_VIEW = "library_grid_view"
        private const val KEY_SWIPE_LEFT = "queue_swipe_left"
        private const val KEY_SWIPE_RIGHT = "queue_swipe_right"
        private const val KEY_FREE_SPACE_GB = "free_space_pause_gb"
        private const val KEY_FREE_SPACE_ALT_SPEED = "free_space_use_alt_speed"
        private const val KEY_JELLYFIN_CLIENT_PKG = "default_jellyfin_package"
        private const val KEY_LAST_IMPORT_FOLDER = "last_manual_import_folder"
        private const val KEY_COCKPIT_ORDER = "cockpit_card_order"
        private const val KEY_COCKPIT_HIDDEN = "cockpit_card_hidden"

        private fun createEncryptedPrefsSafely(context: Context): SharedPreferences {
            return try {
                createEncryptedPrefs(context)
            } catch (_: Exception) {
                // Recover cleanly from AEADBadTagException / Keystore invalidation after OS restore.
                runCatching { context.deleteSharedPreferences(PREFS_FILE) }
                runCatching {
                    val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
                    ks.deleteEntry(MasterKey.DEFAULT_MASTER_KEY_ALIAS)
                }
                createEncryptedPrefs(context)
            }
        }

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
