package io.github.arrdock.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.arrdock.ArrDockApp
import io.github.arrdock.core.cache.ColdStartCache
import io.github.arrdock.core.media.PosterLoader
import io.github.arrdock.core.model.AccentTheme
import io.github.arrdock.core.model.ActivityStatus
import io.github.arrdock.core.model.ArrQueueWarning
import io.github.arrdock.core.model.BackgroundActivity
import io.github.arrdock.core.model.JellyseerrRequest
import io.github.arrdock.core.model.LibraryMovie
import io.github.arrdock.core.model.LibrarySeries
import io.github.arrdock.core.model.MediaSearchResult
import io.github.arrdock.core.model.QualityProfile
import io.github.arrdock.core.model.QueueSwipeAction
import io.github.arrdock.core.model.ReleaseCandidate
import io.github.arrdock.core.model.RootFolder
import io.github.arrdock.core.model.SeriesEpisode
import io.github.arrdock.core.model.SeriesMonitorMode
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.model.TorrentDetails
import io.github.arrdock.core.model.TorrentItem
import io.github.arrdock.core.network.ApiResult
import io.github.arrdock.core.network.NetworkFactory
import io.github.arrdock.core.notify.AlertsNotifier
import io.github.arrdock.core.update.UpdateInfo
import io.github.arrdock.data.aggregate.CockpitSnapshot
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as ArrDockApp).container

    val configs: StateFlow<Map<ServiceType, ServiceConfig>> = container.credentialStore.configs
    val extraInstances: StateFlow<List<ServiceConfig>> = container.credentialStore.extraInstances
    val pollingSeconds: StateFlow<Int> = container.credentialStore.pollingIntervalSeconds
    val autoCheckUpdates: StateFlow<Boolean> = container.credentialStore.autoCheckUpdates
    val appLockEnabled: StateFlow<Boolean> = container.credentialStore.appLockEnabled
    val localAlertsEnabled: StateFlow<Boolean> = container.credentialStore.localAlertsEnabled
    val accentTheme: StateFlow<AccentTheme> = container.credentialStore.accentTheme
    val oledPureBlack: StateFlow<Boolean> = container.credentialStore.oledPureBlack
    val libraryGridView: StateFlow<Boolean> = container.credentialStore.libraryGridView
    val queueSwipeLeft: StateFlow<QueueSwipeAction> = container.credentialStore.queueSwipeLeft
    val queueSwipeRight: StateFlow<QueueSwipeAction> = container.credentialStore.queueSwipeRight
    val freeSpacePauseGb: StateFlow<Int> = container.credentialStore.freeSpacePauseGb
    val freeSpaceUseAltSpeed: StateFlow<Boolean> = container.credentialStore.freeSpaceUseAltSpeed
    val defaultJellyfinPackage: StateFlow<String> = container.credentialStore.defaultJellyfinPackage
    val lastManualImportFolder: StateFlow<String> = container.credentialStore.lastManualImportFolder
    val cockpitCardOrder: StateFlow<List<io.github.arrdock.core.model.CockpitCardId>> = container.credentialStore.cockpitCardOrder
    val hiddenCockpitCards: StateFlow<Set<io.github.arrdock.core.model.CockpitCardId>> = container.credentialStore.hiddenCockpitCards
    val posterLoader: PosterLoader = container.posterLoader

    private val _pendingJellyfinUrl = MutableStateFlow<String?>(null)
    val pendingJellyfinUrl: StateFlow<String?> = _pendingJellyfinUrl.asStateFlow()

    private val _prowlarrResults = MutableStateFlow<List<io.github.arrdock.core.model.ProwlarrSearchResult>>(emptyList())
    val prowlarrResults: StateFlow<List<io.github.arrdock.core.model.ProwlarrSearchResult>> = _prowlarrResults.asStateFlow()

    private val _isSearchingProwlarr = MutableStateFlow(false)
    val isSearchingProwlarr: StateFlow<Boolean> = _isSearchingProwlarr.asStateFlow()

    private val _sonarrTags = MutableStateFlow<List<io.github.arrdock.core.model.ArrTag>>(emptyList())
    val sonarrTags: StateFlow<List<io.github.arrdock.core.model.ArrTag>> = _sonarrTags.asStateFlow()

    private val _radarrTags = MutableStateFlow<List<io.github.arrdock.core.model.ArrTag>>(emptyList())
    val radarrTags: StateFlow<List<io.github.arrdock.core.model.ArrTag>> = _radarrTags.asStateFlow()

    private val _manualImports = MutableStateFlow<List<io.github.arrdock.core.model.ManualImportCandidate>>(emptyList())
    val manualImports: StateFlow<List<io.github.arrdock.core.model.ManualImportCandidate>> = _manualImports.asStateFlow()

    private val _isLoadingManualImports = MutableStateFlow(false)
    val isLoadingManualImports: StateFlow<Boolean> = _isLoadingManualImports.asStateFlow()

    private val _fsListing = MutableStateFlow(io.github.arrdock.core.model.FilesystemListing())
    val fsListing: StateFlow<io.github.arrdock.core.model.FilesystemListing> = _fsListing.asStateFlow()

    private val _isLoadingFs = MutableStateFlow(false)
    val isLoadingFs: StateFlow<Boolean> = _isLoadingFs.asStateFlow()

    private val _fsError = MutableStateFlow<String?>(null)
    val fsError: StateFlow<String?> = _fsError.asStateFlow()

    private val _globalLimits = MutableStateFlow(io.github.arrdock.core.model.GlobalSpeedLimits())
    val globalLimits: StateFlow<io.github.arrdock.core.model.GlobalSpeedLimits> = _globalLimits.asStateFlow()

    private val _monthCalendar = MutableStateFlow<List<io.github.arrdock.core.model.CalendarEntry>>(emptyList())
    val monthCalendar: StateFlow<List<io.github.arrdock.core.model.CalendarEntry>> = _monthCalendar.asStateFlow()

    // Live background activity tracker (Search, Rename, Rescan, Refresh, RSS Sync)
    private val activityIdGen = AtomicLong(1L)
    private val _activities = MutableStateFlow<List<BackgroundActivity>>(emptyList())
    val activities: StateFlow<List<BackgroundActivity>> = _activities.asStateFlow()

    // Torrent details state
    private val _torrentDetails = MutableStateFlow<TorrentDetails?>(null)
    val torrentDetails: StateFlow<TorrentDetails?> = _torrentDetails.asStateFlow()

    private val _isLoadingTorrentDetails = MutableStateFlow(false)
    val isLoadingTorrentDetails: StateFlow<Boolean> = _isLoadingTorrentDetails.asStateFlow()

    // Library state (cached in memory for instant browsing)
    private val _seriesList = MutableStateFlow<List<LibrarySeries>>(emptyList())
    val seriesList: StateFlow<List<LibrarySeries>> = _seriesList.asStateFlow()

    private val _moviesList = MutableStateFlow<List<LibraryMovie>>(emptyList())
    val moviesList: StateFlow<List<LibraryMovie>> = _moviesList.asStateFlow()

    private val _wantedMissing = MutableStateFlow<List<io.github.arrdock.core.model.WantedItem>>(emptyList())
    val wantedMissing: StateFlow<List<io.github.arrdock.core.model.WantedItem>> = _wantedMissing.asStateFlow()

    private val _wantedCutoff = MutableStateFlow<List<io.github.arrdock.core.model.WantedItem>>(emptyList())
    val wantedCutoff: StateFlow<List<io.github.arrdock.core.model.WantedItem>> = _wantedCutoff.asStateFlow()

    private val _isLoadingWanted = MutableStateFlow(false)
    val isLoadingWanted: StateFlow<Boolean> = _isLoadingWanted.asStateFlow()

    private val _isLoadingLibrary = MutableStateFlow(false)
    val isLoadingLibrary: StateFlow<Boolean> = _isLoadingLibrary.asStateFlow()

    private val _libraryStatus = MutableStateFlow<String?>(null)
    val libraryStatus: StateFlow<String?> = _libraryStatus.asStateFlow()

    // Keyed by "seriesId:seasonNumber"
    private val _seasonEpisodes = MutableStateFlow<Map<String, List<SeriesEpisode>>>(emptyMap())
    val seasonEpisodes: StateFlow<Map<String, List<SeriesEpisode>>> = _seasonEpisodes.asStateFlow()

    private val _loadingSeasonKey = MutableStateFlow<String?>(null)
    val loadingSeasonKey: StateFlow<String?> = _loadingSeasonKey.asStateFlow()

    // Interactive release search / manual grab state
    private val _releases = MutableStateFlow<List<ReleaseCandidate>>(emptyList())
    val releases: StateFlow<List<ReleaseCandidate>> = _releases.asStateFlow()

    private val _isLoadingReleases = MutableStateFlow(false)
    val isLoadingReleases: StateFlow<Boolean> = _isLoadingReleases.asStateFlow()

    private val _releasesTitle = MutableStateFlow<String?>(null)
    val releasesTitle: StateFlow<String?> = _releasesTitle.asStateFlow()

    private var releasesSource: ServiceType = ServiceType.SONARR

    // Initialize immediately from non-secret local UI cache with configured services marked loading=true.
    private val _snapshot = MutableStateFlow(
        ColdStartCache.load(application, container.credentialStore.configs.value)
    )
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

    private val _showUpdatePopup = MutableStateFlow(false)
    val showUpdatePopup: StateFlow<Boolean> = _showUpdatePopup.asStateFlow()

    private val _updateStatus = MutableStateFlow<String?>(null)
    val updateStatus: StateFlow<String?> = _updateStatus.asStateFlow()

    private val _updateProgress = MutableStateFlow<Float?>(null)
    val updateProgress: StateFlow<Float?> = _updateProgress.asStateFlow()

    private val _refreshConfirm = MutableStateFlow<String?>(null)
    val refreshConfirm: StateFlow<String?> = _refreshConfirm.asStateFlow()

    private val _isQueueRefreshing = MutableStateFlow(false)
    val isQueueRefreshing: StateFlow<Boolean> = _isQueueRefreshing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var isAppInForeground = true
    private var isUnlockedGate = true
    private val refreshGeneration = AtomicLong(0L)

    init {
        viewModelScope.launch {
            if (autoCheckUpdates.value) {
                checkForUpdateSilentlyOnLaunch()
            }
        }
        viewModelScope.launch {
            while (isActive) {
                val interval = pollingSeconds.value
                if (interval <= 0 || !isAppInForeground || !isUnlockedGate) {
                    delay(1000L)
                    continue
                }
                if (configs.value.values.any { it.isConfigured }) {
                    refresh(manual = false)
                }
                delay(interval * 1000L)
            }
        }
    }

    fun setAppLifecycleActive(foreground: Boolean, unlocked: Boolean) {
        val wasActive = isAppInForeground && isUnlockedGate
        isAppInForeground = foreground
        isUnlockedGate = unlocked
        if (foreground && unlocked && !wasActive && configs.value.values.any { it.isConfigured }) {
            refresh(manual = false)
        }
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    fun refreshManual() = refresh(manual = true)

    fun refresh(manual: Boolean = false) {
        if (!manual && isSyncInFlight) return
        val gen = refreshGeneration.incrementAndGet()
        viewModelScope.launch {
            if (manual) _isManualRefreshing.value = true
            isSyncInFlight = true
            try {
                val next = container.cockpitAggregator.refreshProgressive(_snapshot.value) { partial ->
                    if (gen >= refreshGeneration.get()) {
                        _snapshot.value = partial
                    }
                }
                // Ignore stale responses if a newer refresh was triggered while this was in flight.
                if (gen >= refreshGeneration.get()) {
                    _snapshot.value = next
                    ColdStartCache.save(getApplication(), next)
                    _downHistory.value = (_downHistory.value + next.transfer.dlSpeedBytesPerSec).takeLast(MAX_SPARKLINE_SAMPLES)
                    _upHistory.value = (_upHistory.value + next.transfer.ulSpeedBytesPerSec).takeLast(MAX_SPARKLINE_SAMPLES)
                    if (localAlertsEnabled.value) {
                        AlertsNotifier.evaluateAndNotify(getApplication(), next)
                    }
                    if (manual) {
                        _refreshConfirm.value = "Updated"
                        launch {
                            delay(1800L)
                            _refreshConfirm.value = null
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                if (manual) _errorMessage.value = e.message ?: "Refresh failed"
            } finally {
                if (manual) _isManualRefreshing.value = false
                if (gen >= refreshGeneration.get()) isSyncInFlight = false
            }
        }
    }

    fun refreshQueueOnly() {
        viewModelScope.launch {
            _isQueueRefreshing.value = true
            try {
                val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
                val torrents = container.qbitRepository.getTorrents(cfg)
                val transfer = container.qbitRepository.getTransferSummary(cfg, torrents)
                _snapshot.value = _snapshot.value.copy(
                    torrents = torrents,
                    transfer = transfer
                )
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "Queue refresh failed"
            } finally {
                _isQueueRefreshing.value = false
            }
        }
    }

    fun togglePauseAll() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            val shouldPause = !_snapshot.value.transfer.allPaused
            when (val res = container.qbitRepository.setPaused(cfg, "all", shouldPause)) {
                is ApiResult.Success -> refresh(manual = false)
                is ApiResult.Error -> _errorMessage.value = res.message
            }
        }
    }

    fun toggleAltSpeed() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            when (val res = container.qbitRepository.toggleAltSpeed(cfg)) {
                is ApiResult.Success -> refresh(manual = false)
                is ApiResult.Error -> _errorMessage.value = res.message
            }
        }
    }

    fun removeQueueWarning(warn: ArrQueueWarning) {
        if (warn.id <= 0) return
        viewModelScope.launch {
            val repo = if (warn.source == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(warn.source)
            when (val res = repo.deleteQueueItem(cfg, warn.id, removeFromClient = true, blocklist = true)) {
                is ApiResult.Success -> refresh(manual = false)
                is ApiResult.Error -> _errorMessage.value = res.message
            }
        }
    }

    fun loadEpisodeReleases(episode: SeriesEpisode) {
        releasesSource = ServiceType.SONARR
        _releasesTitle.value = "S${episode.seasonNumber}E${episode.episodeNumber} • ${episode.title}"
        _releases.value = emptyList()
        viewModelScope.launch {
            _isLoadingReleases.value = true
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            when (val res = container.sonarrRepository.getReleases(cfg, episodeId = episode.id)) {
                is ApiResult.Success -> _releases.value = res.data
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
            _isLoadingReleases.value = false
        }
    }

    fun loadSeasonReleases(series: LibrarySeries, seasonNumber: Int) {
        releasesSource = ServiceType.SONARR
        _releasesTitle.value = "${series.title} • Season $seasonNumber"
        _releases.value = emptyList()
        viewModelScope.launch {
            _isLoadingReleases.value = true
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            when (val res = container.sonarrRepository.getReleases(cfg, seriesId = series.id, seasonNumber = seasonNumber)) {
                is ApiResult.Success -> _releases.value = res.data
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
            _isLoadingReleases.value = false
        }
    }

    fun updateSeriesDetails(
        series: LibrarySeries,
        monitored: Boolean,
        seasonFolder: Boolean,
        qualityProfileId: Int,
        seriesType: String,
        path: String,
        moveFiles: Boolean
    ) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            when (val res = container.sonarrRepository.updateSeries(
                config = cfg,
                seriesId = series.id,
                monitored = monitored,
                seasonFolder = seasonFolder,
                qualityProfileId = qualityProfileId,
                seriesType = seriesType,
                path = path,
                moveFiles = moveFiles
            )) {
                is ApiResult.Success -> {
                    _libraryStatus.value = "Updated ${series.title}" + if (moveFiles) " (moving files)" else ""
                    _seasonEpisodes.value = _seasonEpisodes.value.filterKeys { !it.startsWith("${series.id}:") }
                    loadLibrary()
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
    }

    fun loadMovieReleases(movie: LibraryMovie) {
        releasesSource = ServiceType.RADARR
        _releasesTitle.value = movie.title
        _releases.value = emptyList()
        viewModelScope.launch {
            _isLoadingReleases.value = true
            val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
            when (val res = container.radarrRepository.getReleases(cfg, movieId = movie.id)) {
                is ApiResult.Success -> _releases.value = res.data
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
            _isLoadingReleases.value = false
        }
    }

    fun grabRelease(candidate: ReleaseCandidate) {
        viewModelScope.launch {
            val repo = if (releasesSource == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(releasesSource)
            when (val res = repo.grabRelease(cfg, candidate)) {
                is ApiResult.Success -> {
                    _libraryStatus.value = "Grabbed: ${candidate.quality} (${candidate.indexer})"
                    clearReleases()
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
    }

    fun clearReleases() {
        _releasesTitle.value = null
        _releases.value = emptyList()
    }

    fun toggleTorrentPause(item: TorrentItem) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            when (val res = container.qbitRepository.setPaused(cfg, item.hash, pause = !item.isPaused)) {
                is ApiResult.Success -> refreshQueueOnly()
                is ApiResult.Error -> _errorMessage.value = res.message
            }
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
        // Optimistic UI removal so deleting feels instant (0ms).
        val previous = _snapshot.value.torrents
        _snapshot.value = _snapshot.value.copy(
            torrents = previous.filterNot { it.hash == item.hash }
        )
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            val res = container.qbitRepository.deleteTorrent(cfg, item.hash, deleteFiles)
            if (res is ApiResult.Error) {
                // Restore item if server rejected deletion
                _snapshot.value = _snapshot.value.copy(torrents = previous)
            } else {
                delay(600L)
                refreshQueueOnly()
            }
        }
    }

    fun selectSearchType(type: ServiceType) {
        _searchType.value = type
        _searchResults.value = emptyList()
        _searchStatus.value = null
    }

    fun loadLibrary() {
        viewModelScope.launch {
            _isLoadingLibrary.value = true
            _libraryStatus.value = null
            val sonarrCfg = container.credentialStore.getConfig(ServiceType.SONARR)
            val radarrCfg = container.credentialStore.getConfig(ServiceType.RADARR)
            if (sonarrCfg.isConfigured) {
                when (val res = container.sonarrRepository.getSeries(sonarrCfg)) {
                    is ApiResult.Success -> _seriesList.value = res.data
                    is ApiResult.Error -> _libraryStatus.value = res.message
                }
                _sonarrTags.value = container.sonarrRepository.getTags(sonarrCfg)
            }
            if (radarrCfg.isConfigured) {
                when (val res = container.radarrRepository.getMovies(radarrCfg)) {
                    is ApiResult.Success -> _moviesList.value = res.data
                    is ApiResult.Error -> _libraryStatus.value = _libraryStatus.value ?: res.message
                }
                _radarrTags.value = container.radarrRepository.getTags(radarrCfg)
            }
            _isLoadingLibrary.value = false
        }
    }

    fun clearLibraryStatus() {
        _libraryStatus.value = null
    }

    fun loadSeasonEpisodes(seriesId: Int, seasonNumber: Int) {
        val key = "$seriesId:$seasonNumber"
        viewModelScope.launch {
            _loadingSeasonKey.value = key
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            when (val res = container.sonarrRepository.getEpisodes(cfg, seriesId, seasonNumber)) {
                is ApiResult.Success -> {
                    _seasonEpisodes.value = _seasonEpisodes.value.toMutableMap().apply { put(key, res.data) }
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
            if (_loadingSeasonKey.value == key) _loadingSeasonKey.value = null
        }
    }

    fun toggleEpisodeMonitored(seriesId: Int, episode: SeriesEpisode) {
        val key = "$seriesId:${episode.seasonNumber}"
        val target = !episode.monitored
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            when (val res = container.sonarrRepository.toggleEpisodeMonitored(cfg, episode.id, target)) {
                is ApiResult.Success -> {
                    _seasonEpisodes.value = _seasonEpisodes.value.toMutableMap().apply {
                        val list = get(key).orEmpty()
                        put(key, list.map { if (it.id == episode.id) it.copy(monitored = target) else it })
                    }
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
    }

    fun searchEpisode(episode: SeriesEpisode) {
        val epLabel = "S${episode.seasonNumber}E${episode.episodeNumber}"
        runWithActivity("Searching $epLabel", episode.title, ServiceType.SONARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            container.sonarrRepository.triggerEpisodeSearch(cfg, episode.id)
        }
    }

    fun toggleSeriesMonitored(series: LibrarySeries) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            val target = !series.monitored
            when (val res = container.sonarrRepository.toggleSeriesMonitored(cfg, series.id, target)) {
                is ApiResult.Success -> {
                    _seriesList.value = _seriesList.value.map {
                        if (it.id == series.id) it.copy(monitored = target) else it
                    }
                    _libraryStatus.value = "${series.title}: ${if (target) "Monitored" else "Unmonitored"}"
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
    }

    fun searchMissingSeries(series: LibrarySeries) {
        runWithActivity("Searching Missing", series.title, ServiceType.SONARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            container.sonarrRepository.triggerSeriesSearchMissing(cfg, series.id)
        }
    }

    fun searchSeason(series: LibrarySeries, seasonNumber: Int) {
        runWithActivity("Searching Season $seasonNumber", series.title, ServiceType.SONARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            container.sonarrRepository.triggerSeasonSearch(cfg, series.id, seasonNumber)
        }
    }

    fun refreshSeries(series: LibrarySeries) {
        _seasonEpisodes.value = _seasonEpisodes.value.filterKeys { !it.startsWith("${series.id}:") }
        runWithActivity("Refreshing Series", series.title, ServiceType.SONARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            container.sonarrRepository.triggerSeriesRefresh(cfg, series.id)
        }
    }

    fun deleteSeries(series: LibrarySeries, deleteFiles: Boolean, addExclusion: Boolean) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            when (val res = container.sonarrRepository.deleteSeries(cfg, series.id, deleteFiles, addExclusion)) {
                is ApiResult.Success -> {
                    _seriesList.value = _seriesList.value.filterNot { it.id == series.id }
                    _libraryStatus.value = if (deleteFiles) "Deleted ${series.title} and files." else "Removed ${series.title}."
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
    }

    fun toggleMovieMonitored(movie: LibraryMovie) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
            val target = !movie.monitored
            when (val res = container.radarrRepository.toggleMovieMonitored(cfg, movie.id, target)) {
                is ApiResult.Success -> {
                    _moviesList.value = _moviesList.value.map {
                        if (it.id == movie.id) it.copy(monitored = target) else it
                    }
                    _libraryStatus.value = "${movie.title}: ${if (target) "Monitored" else "Unmonitored"}"
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
    }

    fun searchMovie(movie: LibraryMovie) {
        runWithActivity("Searching Movie", movie.title, ServiceType.RADARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
            container.radarrRepository.triggerMovieSearch(cfg, movie.id)
        }
    }

    fun refreshMovie(movie: LibraryMovie) {
        runWithActivity("Refreshing Movie", movie.title, ServiceType.RADARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
            container.radarrRepository.triggerMovieRefresh(cfg, movie.id)
        }
    }

    fun deleteMovie(movie: LibraryMovie, deleteFiles: Boolean, addExclusion: Boolean) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
            when (val res = container.radarrRepository.deleteMovie(cfg, movie.id, deleteFiles, addExclusion)) {
                is ApiResult.Success -> {
                    _moviesList.value = _moviesList.value.filterNot { it.id == movie.id }
                    _libraryStatus.value = if (deleteFiles) "Deleted ${movie.title} and files." else "Removed ${movie.title}."
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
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

    fun confirmAdd(
        item: MediaSearchResult,
        profileId: Int,
        rootFolderPath: String,
        monitorMode: SeriesMonitorMode = SeriesMonitorMode.ALL,
        searchOnAdd: Boolean = true
    ) {
        viewModelScope.launch {
            container.credentialStore.saveLastAddSelection(item.type, profileId, rootFolderPath)
            val repo = if (item.type == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(item.type)
            when (val res = repo.addMedia(cfg, item, profileId, rootFolderPath, monitorMode, searchOnAdd)) {
                is ApiResult.Success -> {
                    _searchStatus.value = "Added \"${item.title}\" (${monitorMode.label})."
                    _searchResults.value = _searchResults.value.map {
                        if (it.externalId == item.externalId && it.type == item.type) it.copy(alreadyAdded = true) else it
                    }
                }
                is ApiResult.Error -> _searchStatus.value = res.message
            }
        }
    }

    fun updateSeriesProfile(series: LibrarySeries, profileId: Int) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            when (val res = container.sonarrRepository.updateQualityProfile(cfg, series.id, profileId)) {
                is ApiResult.Success -> {
                    _seriesList.value = _seriesList.value.map {
                        if (it.id == series.id) it.copy(qualityProfileId = profileId) else it
                    }
                    _libraryStatus.value = "Updated quality profile for ${series.title}."
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
    }

    fun updateMovieProfile(movie: LibraryMovie, profileId: Int) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
            when (val res = container.radarrRepository.updateQualityProfile(cfg, movie.id, profileId)) {
                is ApiResult.Success -> {
                    _moviesList.value = _moviesList.value.map {
                        if (it.id == movie.id) it.copy(qualityProfileId = profileId) else it
                    }
                    _libraryStatus.value = "Updated quality profile for ${movie.title}."
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
    }

    fun loadTorrentDetails(item: TorrentItem) {
        _torrentDetails.value = null
        viewModelScope.launch {
            _isLoadingTorrentDetails.value = true
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            when (val res = container.qbitRepository.getTorrentDetails(cfg, item.hash)) {
                is ApiResult.Success -> _torrentDetails.value = res.data
                is ApiResult.Error -> Unit
            }
            _isLoadingTorrentDetails.value = false
        }
    }

    fun clearTorrentDetails() {
        _torrentDetails.value = null
    }

    fun toggleTorrentSequential(hash: String) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.toggleSequentialDownload(cfg, hash)
            _torrentDetails.value = _torrentDetails.value?.let {
                if (it.hash == hash) it.copy(sequentialDownload = !it.sequentialDownload) else it
            }
        }
    }

    fun setTorrentDlLimit(hash: String, limitBytesPerSec: Long) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.setTorrentDlLimit(cfg, hash, limitBytesPerSec)
            _torrentDetails.value = _torrentDetails.value?.let {
                if (it.hash == hash) it.copy(dlLimitBytesPerSec = limitBytesPerSec) else it
            }
        }
    }

    fun scanJellyfinLibrary() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.JELLYFIN)
            when (container.jellyfinRepository.scanLibrary(cfg)) {
                is ApiResult.Success -> _refreshConfirm.value = "Scan started"
                is ApiResult.Error -> _refreshConfirm.value = "Scan failed"
            }
            launch {
                delay(2000L)
                _refreshConfirm.value = null
            }
        }
    }

    fun testAllProwlarrIndexers() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.PROWLARR)
            when (container.prowlarrRepository.testAllIndexers(cfg)) {
                is ApiResult.Success -> _refreshConfirm.value = "Indexers OK"
                is ApiResult.Error -> _refreshConfirm.value = "Indexer error"
            }
            refresh(manual = false)
            launch {
                delay(2000L)
                _refreshConfirm.value = null
            }
        }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        container.credentialStore.setAppLockEnabled(enabled)
    }

    fun setLocalAlertsEnabled(enabled: Boolean) {
        container.credentialStore.setLocalAlertsEnabled(enabled)
        io.github.arrdock.core.notify.AlertsScheduler.sync(
            getApplication(),
            enabled || container.credentialStore.freeSpacePauseGb.value > 0
        )
    }

    fun setAccentTheme(theme: AccentTheme) {
        container.credentialStore.setAccentTheme(theme)
    }

    fun triggerImportRescan(source: ServiceType) {
        viewModelScope.launch {
            val repo = if (source == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(source)
            repo.triggerRescanDownloads(cfg)
            _refreshConfirm.value = "Import scan queued"
            refresh(manual = false)
            delay(2000L)
            _refreshConfirm.value = null
        }
    }

    fun approveRequest(req: JellyseerrRequest) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.JELLYSEERR)
            container.jellyseerrRepository.approveRequest(cfg, req.id)
            _snapshot.value = _snapshot.value.copy(
                pendingRequests = _snapshot.value.pendingRequests.filterNot { it.id == req.id }
            )
            refresh(manual = false)
        }
    }

    fun declineRequest(req: JellyseerrRequest) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.JELLYSEERR)
            container.jellyseerrRepository.declineRequest(cfg, req.id)
            _snapshot.value = _snapshot.value.copy(
                pendingRequests = _snapshot.value.pendingRequests.filterNot { it.id == req.id }
            )
            refresh(manual = false)
        }
    }

    fun searchBazarrMissing() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.BAZARR)
            when (container.bazarrRepository.searchMissingSubtitles(cfg)) {
                is ApiResult.Success -> _refreshConfirm.value = "Subtitle search started"
                is ApiResult.Error -> _refreshConfirm.value = "Bazarr error"
            }
            delay(2000L)
            _refreshConfirm.value = null
        }
    }

    fun updateSeriesMonitorMode(series: LibrarySeries, mode: SeriesMonitorMode) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            when (val res = container.sonarrRepository.updateSeriesMonitorMode(cfg, series.id, mode)) {
                is ApiResult.Success -> {
                    _seriesList.value = _seriesList.value.map {
                        if (it.id == series.id) it.copy(monitored = mode != SeriesMonitorMode.NONE) else it
                    }
                    _libraryStatus.value = "${series.title}: ${mode.label}"
                }
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
        }
    }

    fun addMagnetLink(magnetUrl: String, category: String) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            when (container.qbitRepository.addMagnet(cfg, magnetUrl, category)) {
                is ApiResult.Success -> {
                    _refreshConfirm.value = "Magnet added"
                    delay(400L)
                    refreshQueueOnly()
                }
                is ApiResult.Error -> _refreshConfirm.value = "Magnet failed"
            }
            delay(2000L)
            _refreshConfirm.value = null
        }
    }

    fun setTorrentUlLimit(hash: String, limitBytesPerSec: Long) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.setTorrentUlLimit(cfg, hash, limitBytesPerSec)
            _torrentDetails.value = _torrentDetails.value?.let {
                if (it.hash == hash) it.copy(ulLimitBytesPerSec = limitBytesPerSec) else it
            }
        }
    }

    fun setTorrentCategory(hashes: String, category: String) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.setCategory(cfg, hashes, category)
            refreshQueueOnly()
        }
    }

    fun setTorrentLocation(hashes: String, location: String) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.setLocation(cfg, hashes, location)
            refreshQueueOnly()
        }
    }

    fun batchSetPaused(hashes: Set<String>, pause: Boolean) {
        if (hashes.isEmpty()) return
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.setPaused(cfg, hashes.joinToString("|"), pause)
            refreshQueueOnly()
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
                ServiceType.PROWLARR -> container.prowlarrRepository.ping(config)
                ServiceType.JELLYSEERR -> container.jellyseerrRepository.ping(config)
                ServiceType.BAZARR -> container.bazarrRepository.ping(config)
                ServiceType.SABNZBD -> container.sabnzbdRepository.ping(config)
                ServiceType.TRANSMISSION -> container.transmissionRepository.ping(config)
                ServiceType.ROMARR -> container.romarrRepository.ping(config)
                ServiceType.LIDARR -> container.lidarrRepository.ping(config)
                ServiceType.READARR -> container.readarrRepository.ping(config)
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
        NetworkFactory.clearWorkingUrl(config.type.name)
        container.credentialStore.saveConfig(config)
        refresh(manual = false)
    }

    fun saveExtraInstance(config: ServiceConfig) {
        NetworkFactory.clearWorkingUrl("${config.type.name}:${config.instanceId}")
        container.credentialStore.saveExtraInstance(config)
        refresh(manual = false)
    }

    fun removeExtraInstance(type: ServiceType, instanceId: String) {
        NetworkFactory.clearWorkingUrl("${type.name}:$instanceId")
        container.credentialStore.removeExtraInstance(type, instanceId)
        refresh(manual = false)
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        container.credentialStore.setAutoCheckUpdates(enabled)
    }

    fun dismissUpdatePopup() {
        _showUpdatePopup.value = false
    }

    private suspend fun checkForUpdateSilentlyOnLaunch() {
        when (val res = container.appUpdater.checkForUpdate()) {
            is ApiResult.Success -> {
                _updateInfo.value = res.data
                if (res.data.isNewer) {
                    _showUpdatePopup.value = true
                }
            }
            is ApiResult.Error -> Unit // Never disturb the user on launch if offline
        }
    }

    fun setDefaultJellyfinPackage(packageName: String) {
        container.credentialStore.setDefaultJellyfinPackage(packageName)
    }

    fun requestOpenJellyfin(itemId: String? = null, title: String? = null, isMovie: Boolean? = null) {
        val jfConfig = configs.value[ServiceType.JELLYFIN] ?: return
        val baseUrl = jfConfig.normalizedBaseUrl()
        if (baseUrl.isBlank()) {
            _errorMessage.value = "Jellyfin is not configured."
            return
        }
        if (!itemId.isNullOrBlank()) {
            _pendingJellyfinUrl.value = io.github.arrdock.core.media.JellyfinLauncher.buildTargetUrl(baseUrl, itemId = itemId)
            return
        }
        if (title.isNullOrBlank()) {
            _pendingJellyfinUrl.value = io.github.arrdock.core.media.JellyfinLauncher.buildTargetUrl(baseUrl)
            return
        }
        viewModelScope.launch {
            val resolvedId = kotlinx.coroutines.withTimeoutOrNull(1800L) {
                runCatching { container.jellyfinRepository.resolveItemId(jfConfig, title, isMovie) }.getOrNull()
            }
            _pendingJellyfinUrl.value = io.github.arrdock.core.media.JellyfinLauncher.buildTargetUrl(
                baseUrl = baseUrl,
                itemId = resolvedId,
                searchQuery = if (resolvedId.isNullOrBlank()) title else null
            )
        }
    }

    fun consumePendingJellyfinUrl() {
        _pendingJellyfinUrl.value = null
    }

    fun notifyMessage(message: String) {
        _errorMessage.value = message
    }

    fun setBackupStatus(message: String?) {
        _backupStatus.value = message
    }

    fun exportConfigJson(passphrase: String? = null): String {
        _backupStatus.value = if (!passphrase.isNullOrBlank()) "Encrypted backup exported." else "Backup exported."
        return container.credentialStore.exportJson(passphrase)
    }

    fun exportConfigJsonAsync(passphrase: String? = null, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                runCatching { container.credentialStore.exportJson(passphrase) }
            }
            res.onFailure {
                _backupStatus.value = "Export failed: ${it.message ?: "Serialization error"}"
            }
            onResult(res)
        }
    }

    fun importConfigJson(raw: String, passphrase: String? = null) {
        viewModelScope.launch {
            val res = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                container.credentialStore.importJson(raw, passphrase)
            }
            res.onSuccess { count ->
                _backupStatus.value = "Imported $count configured service(s)."
                refresh(manual = false)
            }.onFailure {
                _backupStatus.value = "Import failed: ${it.message ?: "Invalid JSON or passphrase"}"
            }
        }
    }

    fun setPollingSeconds(seconds: Int) {
        container.credentialStore.setPollingIntervalSeconds(seconds)
    }

    fun clearPosterCache() {
        container.posterLoader.clearCache()
        _backupStatus.value = "Poster cache cleared."
    }

    fun wipeAllData() {
        container.credentialStore.clearAll()
        ColdStartCache.clear(getApplication())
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

    fun setLibraryGridView(enabled: Boolean) {
        container.credentialStore.setLibraryGridView(enabled)
    }

    fun loadWanted() {
        viewModelScope.launch {
            _isLoadingWanted.value = true
            try {
                val sonarrCfg = container.credentialStore.getConfig(ServiceType.SONARR)
                val radarrCfg = container.credentialStore.getConfig(ServiceType.RADARR)
                val missing = buildList {
                    if (sonarrCfg.isConfigured) addAll(container.sonarrRepository.getWantedMissing(sonarrCfg, 30))
                    if (radarrCfg.isConfigured) addAll(container.radarrRepository.getWantedMissing(radarrCfg, 30))
                }.sortedByDescending { it.airDate }
                val cutoff = buildList {
                    if (sonarrCfg.isConfigured) addAll(container.sonarrRepository.getWantedCutoff(sonarrCfg, 30))
                    if (radarrCfg.isConfigured) addAll(container.radarrRepository.getWantedCutoff(radarrCfg, 30))
                }.sortedByDescending { it.airDate }
                _wantedMissing.value = missing
                _wantedCutoff.value = cutoff
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                _libraryStatus.value = e.message ?: "Failed to load Wanted"
            } finally {
                _isLoadingWanted.value = false
            }
        }
    }

    fun batchSearchWanted(items: List<io.github.arrdock.core.model.WantedItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val epIds = items.filter { it.source == ServiceType.SONARR }.map { it.id }
            val movieIds = items.filter { it.source == ServiceType.RADARR }.map { it.id }
            var okCount = 0
            if (epIds.isNotEmpty()) {
                val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
                if (container.sonarrRepository.triggerBatchEpisodeSearch(cfg, epIds) is ApiResult.Success) {
                    okCount += epIds.size
                }
            }
            if (movieIds.isNotEmpty()) {
                val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
                if (container.radarrRepository.triggerBatchMovieSearch(cfg, movieIds) is ApiResult.Success) {
                    okCount += movieIds.size
                }
            }
            _libraryStatus.value = if (okCount > 0) "Searching $okCount selected item(s)." else "Search failed."
        }
    }

    fun addTorrentFile(fileName: String, bytes: ByteArray, category: String) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            when (val res = container.qbitRepository.addTorrentFile(cfg, fileName, bytes, category)) {
                is ApiResult.Success -> {
                    _refreshConfirm.value = "Torrent added"
                    delay(400L)
                    refreshQueueOnly()
                }
                is ApiResult.Error -> _errorMessage.value = res.message
            }
            delay(2000L)
            _refreshConfirm.value = null
        }
    }

    fun setQueueSwipeLeft(action: QueueSwipeAction) {
        container.credentialStore.setQueueSwipeLeft(action)
    }

    fun setQueueSwipeRight(action: QueueSwipeAction) {
        container.credentialStore.setQueueSwipeRight(action)
    }

    fun dismissActivity(id: Long) {
        _activities.value = _activities.value.filterNot { it.id == id }
    }

    private fun runWithActivity(
        label: String,
        detail: String,
        service: ServiceType,
        block: suspend () -> ApiResult<Unit>
    ) = runWithTrackedCommand(label, detail, service) {
        when (val res = block()) {
            is ApiResult.Success -> ApiResult.Success(null)
            is ApiResult.Error -> res
        }
    }

    private fun runWithTrackedCommand(
        label: String,
        detail: String,
        service: ServiceType,
        block: suspend () -> ApiResult<Int?>
    ) {
        val id = activityIdGen.getAndIncrement()
        val running = BackgroundActivity(
            id = id,
            label = label,
            detail = "$detail • Sending…",
            status = ActivityStatus.RUNNING,
            service = service
        )
        _activities.value = (listOf(running) + _activities.value).take(4)
        viewModelScope.launch {
            val res = block()
            when (res) {
                is ApiResult.Error -> {
                    _activities.value = _activities.value.map {
                        if (it.id == id) it.copy(status = ActivityStatus.ERROR, detail = res.message) else it
                    }
                    _libraryStatus.value = res.message
                }
                is ApiResult.Success -> {
                    val cmdId = res.data
                    var finalStatus = ActivityStatus.DONE
                    var finalDetail = "$detail • Sent to ${service.label}"
                    if (cmdId != null && (service == ServiceType.SONARR || service == ServiceType.RADARR)) {
                        val repo = if (service == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
                        val cfg = container.credentialStore.getConfig(service)
                        var resolved = false
                        var attempt = 0
                        while (attempt < 30 && !resolved) {
                            attempt++
                            delay(1500L)
                            when (val poll = repo.getCommandStatus(cfg, cmdId)) {
                                is ApiResult.Success -> {
                                    val st = poll.data
                                    if (st.isCompleted) {
                                        finalStatus = ActivityStatus.DONE
                                        finalDetail = "$detail • Completed"
                                        resolved = true
                                    } else if (st.isFailed) {
                                        finalStatus = ActivityStatus.ERROR
                                        finalDetail = st.message ?: "$detail • ${st.status.replaceFirstChar { c -> c.uppercase() }}"
                                        resolved = true
                                    } else {
                                        val phase = st.status.replaceFirstChar { c -> c.uppercase() }
                                        _activities.value = _activities.value.map {
                                            if (it.id == id) it.copy(detail = "$detail • $phase…") else it
                                        }
                                    }
                                }
                                is ApiResult.Error -> {
                                    // Keep polling quietly on transient hiccups
                                }
                            }
                        }
                        if (!resolved) {
                            finalStatus = ActivityStatus.DONE
                            finalDetail = "$detail • Running on ${service.label}"
                        }
                    }
                    _activities.value = _activities.value.map {
                        if (it.id == id) it.copy(status = finalStatus, detail = finalDetail) else it
                    }
                    _libraryStatus.value = if (finalStatus == ActivityStatus.DONE) "$label: $detail" else finalDetail
                }
            }
            delay(4500L)
            _activities.value = _activities.value.filterNot { it.id == id }
        }
    }

    fun triggerRssSync(source: ServiceType) {
        runWithTrackedCommand("RSS Sync", source.label, source) {
            val repo = if (source == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(source)
            repo.triggerRssSyncTracked(cfg)
        }
    }

    fun triggerRenameSeries(series: LibrarySeries) {
        runWithTrackedCommand("Renaming Files", series.title, ServiceType.SONARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            container.sonarrRepository.triggerRenameSeriesTracked(cfg, series.id)
        }
    }

    fun triggerRenameMovie(movie: LibraryMovie) {
        runWithTrackedCommand("Renaming Files", movie.title, ServiceType.RADARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
            container.radarrRepository.triggerRenameMovieTracked(cfg, movie.id)
        }
    }

    fun triggerRescanSeries(series: LibrarySeries) {
        _seasonEpisodes.value = _seasonEpisodes.value.filterKeys { !it.startsWith("${series.id}:") }
        runWithTrackedCommand("Scanning Files", series.title, ServiceType.SONARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            container.sonarrRepository.triggerRescanSeriesTracked(cfg, series.id)
        }
    }

    fun triggerRescanMovie(movie: LibraryMovie) {
        runWithTrackedCommand("Scanning Files", movie.title, ServiceType.RADARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
            container.radarrRepository.triggerRescanMovieTracked(cfg, movie.id)
        }
    }

    fun controlJellyfinSession(sessionId: String, stop: Boolean) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.JELLYFIN)
            when (val res = container.jellyfinRepository.controlPlayback(cfg, sessionId, stop)) {
                is ApiResult.Success -> {
                    _refreshConfirm.value = if (stop) "Stream stopped" else "Playback toggled"
                    refresh(manual = false)
                }
                is ApiResult.Error -> _errorMessage.value = res.message
            }
            delay(1800L)
            _refreshConfirm.value = null
        }
    }

    fun sendJellyfinMessage(sessionId: String, text: String) {
        if (text.isBlank()) return
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.JELLYFIN)
            when (val res = container.jellyfinRepository.sendMessage(cfg, sessionId, text.trim())) {
                is ApiResult.Success -> _refreshConfirm.value = "Message sent"
                is ApiResult.Error -> _errorMessage.value = res.message
            }
            delay(1800L)
            _refreshConfirm.value = null
        }
    }

    fun setFreeSpacePauseGb(gb: Int) {
        container.credentialStore.setFreeSpacePauseGb(gb)
        io.github.arrdock.core.notify.AlertsScheduler.sync(
            getApplication(),
            container.credentialStore.localAlertsEnabled.value || gb > 0
        )
    }

    fun setFreeSpaceUseAltSpeed(useAltSpeed: Boolean) {
        container.credentialStore.setFreeSpaceUseAltSpeed(useAltSpeed)
    }

    fun moveCockpitCard(card: io.github.arrdock.core.model.CockpitCardId, delta: Int) {
        val current = cockpitCardOrder.value.toMutableList()
        val idx = current.indexOf(card)
        val target = (idx + delta).coerceIn(0, current.lastIndex)
        if (idx >= 0 && idx != target) {
            current.removeAt(idx)
            current.add(target, card)
            container.credentialStore.setCockpitCardOrder(current)
        }
    }

    fun toggleCockpitCardHidden(card: io.github.arrdock.core.model.CockpitCardId) {
        val isHidden = card in hiddenCockpitCards.value
        container.credentialStore.setCockpitCardHidden(card, !isHidden)
    }

    fun bulkEditSeries(ids: Set<Int>, monitored: Boolean? = null, qualityProfileId: Int? = null) {
        if (ids.isEmpty()) return
        runWithActivity("Bulk Updating ${ids.size} Series", "Applying changes…", ServiceType.SONARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.SONARR)
            val res = container.sonarrRepository.bulkEditItems(cfg, ids.toList(), monitored, qualityProfileId)
            if (res is ApiResult.Success) {
                _seriesList.value = _seriesList.value.map { s ->
                    if (s.id in ids) s.copy(
                        monitored = monitored ?: s.monitored,
                        qualityProfileId = qualityProfileId ?: s.qualityProfileId
                    ) else s
                }
            }
            res
        }
    }

    fun bulkEditMovies(ids: Set<Int>, monitored: Boolean? = null, qualityProfileId: Int? = null) {
        if (ids.isEmpty()) return
        runWithActivity("Bulk Updating ${ids.size} Movies", "Applying changes…", ServiceType.RADARR) {
            val cfg = container.credentialStore.getConfig(ServiceType.RADARR)
            val res = container.radarrRepository.bulkEditItems(cfg, ids.toList(), monitored, qualityProfileId)
            if (res is ApiResult.Success) {
                _moviesList.value = _moviesList.value.map { m ->
                    if (m.id in ids) m.copy(
                        monitored = monitored ?: m.monitored,
                        qualityProfileId = qualityProfileId ?: m.qualityProfileId
                    ) else m
                }
            }
            res
        }
    }

    fun loadManualImports(source: ServiceType, folder: String) {
        if (folder.isBlank()) return
        container.credentialStore.setLastManualImportFolder(folder)
        viewModelScope.launch {
            _isLoadingManualImports.value = true
            val repo = if (source == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(source)
            when (val res = repo.getManualImports(cfg, folder)) {
                is ApiResult.Success -> _manualImports.value = res.data
                is ApiResult.Error -> _libraryStatus.value = res.message
            }
            _isLoadingManualImports.value = false
        }
    }

    fun loadManualImportsForWarning(warning: ArrQueueWarning) {
        viewModelScope.launch {
            _isLoadingManualImports.value = true
            val repo = if (warning.source == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(warning.source)
            val res = when {
                !warning.downloadId.isNullOrBlank() -> repo.getManualImportsByDownloadId(cfg, warning.downloadId)
                !warning.outputPath.isNullOrBlank() -> repo.getManualImports(cfg, warning.outputPath)
                else -> {
                    val saved = container.credentialStore.lastManualImportFolder.value
                    if (saved.isNotBlank()) repo.getManualImports(cfg, saved)
                    else ApiResult.Error("No download path found — enter a folder and tap Scan.")
                }
            }
            when (res) {
                is ApiResult.Success -> _manualImports.value = res.data
                is ApiResult.Error -> _errorMessage.value = res.message
            }
            _isLoadingManualImports.value = false
        }
    }

    fun executeManualImport(candidate: io.github.arrdock.core.model.ManualImportCandidate, importMode: String = "move") {
        runWithActivity("Manual Import", candidate.name, candidate.source) {
            val repo = if (candidate.source == ServiceType.SONARR) container.sonarrRepository else container.radarrRepository
            val cfg = container.credentialStore.getConfig(candidate.source)
            val res = repo.executeManualImport(cfg, candidate, importMode)
            if (res is ApiResult.Success) {
                _manualImports.value = _manualImports.value.filterNot { it.path == candidate.path }
            }
            res
        }
    }

    fun clearManualImports() {
        _manualImports.value = emptyList()
    }

    fun browseFilesystem(source: ServiceType, path: String) {
        viewModelScope.launch {
            _isLoadingFs.value = true
            _fsError.value = null
            val repo = if (source == ServiceType.RADARR) container.radarrRepository else container.sonarrRepository
            val cfg = container.credentialStore.getConfig(source)
            when (val res = repo.browseFilesystem(cfg, path)) {
                is ApiResult.Success -> _fsListing.value = res.data
                is ApiResult.Error -> _fsError.value = res.message
            }
            _isLoadingFs.value = false
        }
    }

    fun clearFsBrowser() {
        _fsListing.value = io.github.arrdock.core.model.FilesystemListing()
        _fsError.value = null
        _isLoadingFs.value = false
    }

    fun loadGlobalLimits() {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            _globalLimits.value = container.qbitRepository.getGlobalLimits(cfg)
        }
    }

    fun setGlobalDlLimit(bytesPerSec: Long) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.setGlobalDownloadLimit(cfg, bytesPerSec)
            _globalLimits.value = _globalLimits.value.copy(dlLimitBytesPerSec = bytesPerSec)
        }
    }

    fun setGlobalUlLimit(bytesPerSec: Long) {
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            container.qbitRepository.setGlobalUploadLimit(cfg, bytesPerSec)
            _globalLimits.value = _globalLimits.value.copy(ulLimitBytesPerSec = bytesPerSec)
        }
    }

    fun loadMonthCalendar() {
        viewModelScope.launch {
            val sCfg = container.credentialStore.getConfig(ServiceType.SONARR)
            val rCfg = container.credentialStore.getConfig(ServiceType.RADARR)
            val items = buildList {
                if (sCfg.isConfigured) addAll(container.sonarrRepository.getUpcomingCalendar(sCfg, 35))
                if (rCfg.isConfigured) addAll(container.radarrRepository.getUpcomingCalendar(rCfg, 35))
            }.sortedBy { it.date }
            _monthCalendar.value = items
        }
    }

    fun setOledPureBlack(enabled: Boolean) {
        container.credentialStore.setOledPureBlack(enabled)
    }

    fun searchProwlarr(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) {
            _prowlarrResults.value = emptyList()
            return
        }
        viewModelScope.launch {
            _isSearchingProwlarr.value = true
            val cfg = container.credentialStore.getConfig(ServiceType.PROWLARR)
            when (val res = container.prowlarrRepository.searchIndexers(cfg, trimmed)) {
                is ApiResult.Success -> _prowlarrResults.value = res.data
                is ApiResult.Error -> _errorMessage.value = res.message
            }
            _isSearchingProwlarr.value = false
        }
    }

    fun clearProwlarrSearch() {
        _prowlarrResults.value = emptyList()
        _isSearchingProwlarr.value = false
    }

    fun sendProwlarrToQbit(item: io.github.arrdock.core.model.ProwlarrSearchResult) {
        val url = item.downloadUrl?.takeIf { it.isNotBlank() } ?: run {
            _errorMessage.value = "No download URL for ${item.title}"
            return
        }
        viewModelScope.launch {
            val cfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            when (val res = container.qbitRepository.addMagnet(cfg, url)) {
                is ApiResult.Success -> _refreshConfirm.value = "Queued"
                is ApiResult.Error -> _errorMessage.value = res.message
            }
        }
    }

    companion object {
        private const val MAX_SPARKLINE_SAMPLES = 720 // 1 hour at 5s polling
    }
}
