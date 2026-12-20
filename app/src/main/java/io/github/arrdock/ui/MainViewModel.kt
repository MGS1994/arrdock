package io.github.arrdock.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.arrdock.ArrDockApp
import io.github.arrdock.core.model.MediaSearchResult
import io.github.arrdock.core.model.QualityProfile
import io.github.arrdock.core.model.RootFolder
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.model.TorrentItem
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.update.UpdateInfo
import io.github.arrdock.data.aggregate.CockpitSnapshot
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ArrDockApp).container

    val configs: StateFlow<Map<ServiceType, ServiceConfig>> = container.credentialStore.configs
    val pollingSeconds: StateFlow<Int> = container.credentialStore.pollingIntervalSeconds

    private val _snapshot = MutableStateFlow(CockpitSnapshot())
    val snapshot: StateFlow<CockpitSnapshot> = _snapshot.asStateFlow()

    private val _downHistory = MutableStateFlow<List<Long>>(emptyList())
    val downHistory: StateFlow<List<Long>> = _downHistory.asStateFlow()

    private val _upHistory = MutableStateFlow<List<Long>>(emptyList())
    val upHistory: StateFlow<List<Long>> = _upHistory.asStateFlow()

    // Drives PullToRefreshBox ONLY on explicit user pull/tap (never on silent background polls).
    private val _isManualRefreshing = MutableStateFlow(false)
    val isManualRefreshing: StateFlow<Boolean> = _isManualRefreshing.asStateFlow()

    private var isSyncInFlight = false

    // Search & Add options state
    private val _searchType = MutableStateFlow(ServiceType.RADARR)
    val searchType: StateFlow<ServiceType> = _searchType.asStateFlow()

    private val _searchResults = MutableStateFlow<List<MediaSearchResult>>(emptyList())
    val searchResults: StateFlow<List<MediaSearchResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchStatus = MutableStateFlow<String?>(null)
    val searchStatus: StateFlow<String?> = _searchStatus.asStateFlow()

    private val _addProfiles = MutableStateFlow<List<QualityProfile>>(emptyList())
    val addProfiles: StateFlow<List<QualityProfile>> = _addProfiles.asStateFlow()

    private val _addFolders = MutableStateFlow<List<RootFolder>>(emptyList())
    val addFolders: StateFlow<List<RootFolder>> = _addFolders.asStateFlow()

    private val _preferredProfileId = MutableStateFlow<Int?>(null)
    val preferredProfileId: StateFlow<Int?> = _preferredProfileId.asStateFlow()

    private val _preferredFolder = MutableStateFlow<String?>(null)
    val preferredFolder: StateFlow<String?> = _preferredFolder.asStateFlow()

    private val _isLoadingAddOptions = MutableStateFlow(false)
    val isLoadingAddOptions: StateFlow<Boolean> = _isLoadingAddOptions.asStateFlow()

    // Service connection test state
    private val _testResult = MutableStateFlow<String?>(null)
    val testResult: StateFlow<String?> = _testResult.asStateFlow()

    private val _testInProgress = MutableStateFlow(false)
    val testInProgress: StateFlow<Boolean> = _testInProgress.asStateFlow()

    // Backup state
    private val _backupStatus = MutableStateFlow<String?>(null)
    val backupStatus: StateFlow<String?> = _backupStatus.asStateFlow()

    // Update state
    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()

    private val _updateStatus = MutableStateFlow<String?>(null)
    val updateStatus: StateFlow<String?> = _updateStatus.asStateFlow()

    private val _updateProgress = MutableStateFlow<Float?>(null)
    val updateProgress: StateFlow<Float?> = _updateProgress.asStateFlow()

    init {
        viewModelScope.launch {
            refresh(manual = false)
            while (isActive) {
                val interval = pollingSeconds.value
                if (interval <= 0) {
                    delay(1000L)
                    continue
                }
                delay(interval * 1000L)
                if (configs.value.values.any { it.isConfigured }) {
                    refresh(manual = false)
                }
            }
        }
    }

    fun refreshManual() = refresh(manual = true)

    fun refresh(manual: Boolean = false) {
        if (isSyncInFlight) return
        viewModelScope.launch {
            isSyncInFlight = true
            if (manual) _isManualRefreshing.value = true
            runCatching {
                val next = container.cockpitAggregator.refresh()
                _snapshot.value = next
                _downHistory.value = (_downHistory.value + next.transfer.dlSpeedBytesPerSec).takeLast(MAX_SPARKLINE_SAMPLES)
                _upHistory.value = (_upHistory.value + next.transfer.ulSpeedBytesPerSec).takeLast(MAX_SPARKLINE_SAMPLES)
            }
            if (manual) _isManualRefreshing.value = false
            isSyncInFlight = false
        }
    }

    fun togglePauseAll() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            val shouldPause = !_snapshot.value.transfer.allPaused
            container.qbitRepository.setPaused(cfg, "all", shouldPause)
            refresh(manual = false)
        }
    }

    fun toggleAltSpeed() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.toggleAltSpeed(cfg)
            refresh(manual = false)
        }
    }

    fun toggleTorrentPause(item: TorrentItem) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.setPaused(cfg, item.hash, pause = !item.isPaused)
            refresh(manual = false)
        }
    }

    fun reannounceTorrent(item: TorrentItem) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.reannounce(cfg, item.hash)
        }
    }

    fun reannounceStalled() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            val stalledHashes = _snapshot.value.torrents.filter { it.isStalled }.joinToString("|") { it.hash }
            if (stalledHashes.isNotBlank()) {
                container.qbitRepository.reannounce(cfg, stalledHashes)
                refresh(manual = false)
            }
        }
    }

    fun deleteTorrent(item: TorrentItem, deleteFiles: Boolean) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.deleteTorrent(cfg, item.hash, deleteFiles)
            refresh(manual = false)
        }
    }

    fun selectSearchType(type: ServiceType) {
        _searchType.value = type
        _searchResults.value = emptyList()
        _searchStatus.value = null
    }

    fun searchMedia(query: String) {
        viewModelScope.launch {
            val type = _searchType.value
            val repo = if (type == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(type)
            _isSearching.value = true
            _searchStatus.value = null
            when (val res = repo.search(cfg, query)) {
                is ApiResult.Success -> {
                    _searchResults.value = res.data
                    if (res.data.isEmpty()) _searchStatus.value = "No matches found."
                }
                is ApiResult.Error -> _searchStatus.value = res.message
            }
            _isSearching.value = false
        }
    }

    fun loadAddOptions(type: ServiceType) {
        viewModelScope.launch {
            _isLoadingAddOptions.value = true
            _preferredProfileId.value = container.credentialStore.getLastProfileId(type)
            _preferredFolder.value = container.credentialStore.getLastRootFolder(type)
            val repo = if (type == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(type)
            _addProfiles.value = repo.getQualityProfiles(cfg)
            _addFolders.value = repo.getRootFolders(cfg)
            _isLoadingAddOptions.value = false
        }
    }

    fun confirmAdd(item: MediaSearchResult, profileId: Int, rootFolderPath: String) {
        viewModelScope.launch {
            container.credentialStore.saveLastAddSelection(item.type, profileId, rootFolderPath)
            val repo = if (item.type == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(item.type)
            when (val res = repo.addMedia(cfg, item, profileId, rootFolderPath)) {
                is ApiResult.Success -> {
                    _searchStatus.value = "Added \"${item.title}\" and started search."
                    _searchResults.value = _searchResults.value.map {
                        if (it.externalId == item.externalId && it.type == item.type) it.copy(alreadyAdded = true) else it
                    }
                }
                is ApiResult.Error -> _searchStatus.value = res.message
            }
        }
    }

    fun testConfig(config: ServiceConfig) {
        viewModelScope.launch {
            _testInProgress.value = true
            _testResult.value = null
            val health = when (config.type) {
                ServiceType.SONARR -> container.sonarrRepository.ping(config)
                ServiceType.RADARR -> container.radarrRepository.ping(config)
                ServiceType.QBITTORRENT -> container.qbitRepository.ping(config)
                ServiceType.JELLYFIN -> container.jellyfinRepository.ping(config)
            }
            _testResult.value = if (health.online) {
                val ver = health.version?.takeIf { it.isNotBlank() }?.let { " • v$it" }.orEmpty()
                "Online • ${health.latencyMs ?: 0}ms$ver"
            } else {
                health.error ?: "Connection failed"
            }
            _testInProgress.value = false
        }
    }

    fun clearTestResult() {
        _testResult.value = null
    }

    fun saveConfig(config: ServiceConfig) {
        container.credentialStore.saveConfig(config)
        refresh(manual = false)
    }

    fun exportConfigJson(): String {
        _backupStatus.value = "Backup exported."
        return container.credentialStore.exportJson()
    }

    fun importConfigJson(raw: String) {
        container.credentialStore.importJson(raw)
            .onSuccess { count ->
                _backupStatus.value = "Imported $count configured service(s)."
                refresh(manual = false)
            }
            .onFailure {
                _backupStatus.value = "Import failed: ${it.message ?: "Invalid JSON"}"
            }
    }

    fun setPollingSeconds(seconds: Int) {
        container.credentialStore.setPollingIntervalSeconds(seconds)
    }

    fun wipeAllData() {
        container.credentialStore.clearAll()
        _snapshot.value = CockpitSnapshot()
        _downHistory.value = emptyList()
        _upHistory.value = emptyList()
        _searchResults.value = emptyList()
        _searchStatus.value = null
        _backupStatus.value = null
    }

    fun checkForUpdate() {
        viewModelScope.launch {
            _updateStatus.value = "Checking GitHub Releases…"
            _updateProgress.value = null
            when (val res = container.appUpdater.checkForUpdate()) {
                is ApiResult.Success -> {
                    _updateInfo.value = res.data
                    _updateStatus.value = if (res.data.isNewer) {
                        "Update available: ${res.data.tagName}"
                    } else {
                        "You are up to date (${res.data.tagName})."
                    }
                }
                is ApiResult.Error -> {
                    _updateStatus.value = res.message
                }
            }
        }
    }

    fun installUpdate(info: UpdateInfo) {
        val url = info.apkDownloadUrl ?: return
        viewModelScope.launch {
            _updateStatus.value = "Downloading ${info.tagName}…"
            _updateProgress.value = 0f
            val res = container.appUpdater.downloadAndInstallApk(
                context = getApplication(),
                downloadUrl = url,
                expectedFileName = info.apkFileName,
                checksumsUrl = info.checksumsUrl,
                onProgress = { _updateProgress.value = it }
            )
            when (res) {
                is ApiResult.Success -> {
                    _updateStatus.value = "Opening installer…"
                    _updateProgress.value = null
                }
                is ApiResult.Error -> {
                    _updateStatus.value = res.message
                    _updateProgress.value = null
                }
            }
        }
    }

    companion object {
        private const val MAX_SPARKLINE_SAMPLES = 30
    }
}
