package io.github.arrdock.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.arrdock.ArrDockApp
import io.github.arrdock.core.model.MediaSearchResult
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

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    // Search state
    private val _searchType = MutableStateFlow(ServiceType.RADARR)
    val searchType: StateFlow<ServiceType> = _searchType.asStateFlow()

    private val _searchResults = MutableStateFlow<List<MediaSearchResult>>(emptyList())
    val searchResults: StateFlow<List<MediaSearchResult>> = _searchResults.asStateFlow()

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching.asStateFlow()

    private val _searchStatus = MutableStateFlow<String?>(null)
    val searchStatus: StateFlow<String?> = _searchStatus.asStateFlow()

    // Update state
    private val _updateInfo = MutableStateFlow<UpdateInfo?>(null)
    val updateInfo: StateFlow<UpdateInfo?> = _updateInfo.asStateFlow()

    private val _updateStatus = MutableStateFlow<String?>(null)
    val updateStatus: StateFlow<String?> = _updateStatus.asStateFlow()

    private val _updateProgress = MutableStateFlow<Float?>(null)
    val updateProgress: StateFlow<Float?> = _updateProgress.asStateFlow()

    init {
        viewModelScope.launch {
            refresh()
            while (isActive) {
                val interval = pollingSeconds.value
                if (interval <= 0) {
                    delay(1000L)
                    continue
                }
                delay(interval * 1000L)
                if (configs.value.values.any { it.isConfigured }) {
                    refresh()
                }
            }
        }
    }

    fun refresh() {
        if (_isRefreshing.value) return
        viewModelScope.launch {
            _isRefreshing.value = true
            runCatching {
                _snapshot.value = container.cockpitAggregator.refresh()
            }
            _isRefreshing.value = false
        }
    }

    fun togglePauseAll() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            val shouldPause = !_snapshot.value.transfer.allPaused
            container.qbitRepository.setPaused(cfg, "all", shouldPause)
            refresh()
        }
    }

    fun toggleAltSpeed() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.toggleAltSpeed(cfg)
            refresh()
        }
    }

    fun toggleTorrentPause(item: TorrentItem) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.setPaused(cfg, item.hash, pause = !item.isPaused)
            refresh()
        }
    }

    fun reannounceTorrent(item: TorrentItem) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.reannounce(cfg, item.hash)
        }
    }

    fun deleteTorrent(item: TorrentItem, deleteFiles: Boolean) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.deleteTorrent(cfg, item.hash, deleteFiles)
            refresh()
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

    fun quickAdd(item: MediaSearchResult) {
        viewModelScope.launch {
            val repo = if (item.type == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(item.type)
            val profiles = repo.getQualityProfiles(cfg)
            val roots = repo.getRootFolders(cfg)
            val profile = profiles.firstOrNull()
            val root = roots.firstOrNull()
            if (profile == null || root == null) {
                _searchStatus.value = "Missing quality profile or root folder in ${item.type.label}."
                return@launch
            }
            when (val res = repo.addMedia(cfg, item, profile.id, root.path)) {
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

    fun saveConfig(config: ServiceConfig) {
        container.credentialStore.saveConfig(config)
        refresh()
    }

    fun setPollingSeconds(seconds: Int) {
        container.credentialStore.setPollingIntervalSeconds(seconds)
    }

    fun wipeAllData() {
        container.credentialStore.clearAll()
        _snapshot.value = CockpitSnapshot()
        _searchResults.value = emptyList()
        _searchStatus.value = null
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
}
