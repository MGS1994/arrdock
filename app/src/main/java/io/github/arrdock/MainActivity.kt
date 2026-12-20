package io.github.arrdock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.arrdock.core.design.ObsidianTheme
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.ui.MainViewModel
import io.github.arrdock.ui.cockpit.CockpitScreen
import io.github.arrdock.ui.library.LibraryScreen
import io.github.arrdock.ui.queue.QueueScreen
import io.github.arrdock.ui.settings.SettingsScreen

private enum class ArrDockTab(val label: String, val icon: ImageVector) {
    COCKPIT("Cockpit", Icons.Rounded.Dashboard),
    QUEUE("Queue", Icons.Rounded.Download),
    LIBRARY("Library", Icons.Rounded.VideoLibrary),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ObsidianTheme {
                ArrDockRoot()
            }
        }
    }
}

@Composable
private fun ArrDockRoot(vm: MainViewModel = viewModel()) {
    var activeTab by remember { mutableStateOf(ArrDockTab.COCKPIT) }
    var focusService by remember { mutableStateOf<ServiceType?>(null) }

    val snapshot by vm.snapshot.collectAsState()
    val downHistory by vm.downHistory.collectAsState()
    val upHistory by vm.upHistory.collectAsState()
    val isManualRefreshing by vm.isManualRefreshing.collectAsState()
    val configs by vm.configs.collectAsState()
    val pollingSeconds by vm.pollingSeconds.collectAsState()

    val seriesList by vm.seriesList.collectAsState()
    val moviesList by vm.moviesList.collectAsState()
    val isLoadingLibrary by vm.isLoadingLibrary.collectAsState()
    val libraryStatus by vm.libraryStatus.collectAsState()
    val seasonEpisodes by vm.seasonEpisodes.collectAsState()
    val loadingSeasonKey by vm.loadingSeasonKey.collectAsState()
    val releases by vm.releases.collectAsState()
    val releasesTitle by vm.releasesTitle.collectAsState()
    val isLoadingReleases by vm.isLoadingReleases.collectAsState()

    val searchType by vm.searchType.collectAsState()
    val searchResults by vm.searchResults.collectAsState()
    val isSearching by vm.isSearching.collectAsState()
    val searchStatus by vm.searchStatus.collectAsState()
    val addProfiles by vm.addProfiles.collectAsState()
    val addFolders by vm.addFolders.collectAsState()
    val preferredProfileId by vm.preferredProfileId.collectAsState()
    val preferredFolder by vm.preferredFolder.collectAsState()
    val isLoadingAddOptions by vm.isLoadingAddOptions.collectAsState()

    val testResult by vm.testResult.collectAsState()
    val testInProgress by vm.testInProgress.collectAsState()
    val backupStatus by vm.backupStatus.collectAsState()

    val updateInfo by vm.updateInfo.collectAsState()
    val updateStatus by vm.updateStatus.collectAsState()
    val updateProgress by vm.updateProgress.collectAsState()

    Scaffold(
        containerColor = ObsidianTokens.Background,
        bottomBar = {
            NavigationBar(
                containerColor = ObsidianTokens.Surface,
                contentColor = ObsidianTokens.TextPrimary
            ) {
                ArrDockTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = {
                            if (tab != ArrDockTab.SETTINGS) focusService = null
                            activeTab = tab
                        },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = ObsidianTokens.Cyan,
                            selectedTextColor = ObsidianTokens.Cyan,
                            indicatorColor = ObsidianTokens.CyanDim,
                            unselectedIconColor = ObsidianTokens.TextMuted,
                            unselectedTextColor = ObsidianTokens.TextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        val mod = Modifier.padding(innerPadding)
        when (activeTab) {
            ArrDockTab.COCKPIT -> CockpitScreen(
                snapshot = snapshot,
                downHistory = downHistory,
                upHistory = upHistory,
                isManualRefreshing = isManualRefreshing,
                onRefresh = vm::refreshManual,
                onTogglePauseAll = vm::togglePauseAll,
                onToggleAltSpeed = vm::toggleAltSpeed,
                onToggleTorrentPause = vm::toggleTorrentPause,
                onRemoveQueueWarning = vm::removeQueueWarning,
                onOpenServiceSetup = { service ->
                    focusService = service
                    activeTab = ArrDockTab.SETTINGS
                },
                onOpenQueue = { activeTab = ArrDockTab.QUEUE },
                modifier = mod
            )
            ArrDockTab.QUEUE -> QueueScreen(
                torrents = snapshot.torrents,
                allPaused = snapshot.transfer.allPaused,
                isManualRefreshing = isManualRefreshing,
                onRefresh = vm::refreshManual,
                onTogglePauseAll = vm::togglePauseAll,
                onReannounceStalled = vm::reannounceStalled,
                onTogglePause = vm::toggleTorrentPause,
                onReannounce = vm::reannounceTorrent,
                onDelete = vm::deleteTorrent,
                modifier = mod
            )
            ArrDockTab.LIBRARY -> LibraryScreen(
                posterLoader = vm.posterLoader,
                sonarrConfig = configs[ServiceType.SONARR] ?: ServiceConfig(type = ServiceType.SONARR),
                radarrConfig = configs[ServiceType.RADARR] ?: ServiceConfig(type = ServiceType.RADARR),
                seriesList = seriesList,
                moviesList = moviesList,
                isLoadingLibrary = isLoadingLibrary,
                libraryStatus = libraryStatus,
                seasonEpisodes = seasonEpisodes,
                loadingSeasonKey = loadingSeasonKey,
                onRefreshLibrary = vm::loadLibrary,
                onToggleSeriesMonitored = vm::toggleSeriesMonitored,
                onSearchMissingSeries = vm::searchMissingSeries,
                onSearchSeason = vm::searchSeason,
                onLoadSeasonEpisodes = vm::loadSeasonEpisodes,
                onToggleEpisodeMonitored = vm::toggleEpisodeMonitored,
                onSearchEpisode = vm::searchEpisode,
                onManualSearchEpisode = vm::loadEpisodeReleases,
                onRefreshSeries = vm::refreshSeries,
                onDeleteSeries = vm::deleteSeries,
                onToggleMovieMonitored = vm::toggleMovieMonitored,
                onSearchMovie = vm::searchMovie,
                onManualSearchMovie = vm::loadMovieReleases,
                onRefreshMovie = vm::refreshMovie,
                onDeleteMovie = vm::deleteMovie,
                releasesTitle = releasesTitle,
                releases = releases,
                isLoadingReleases = isLoadingReleases,
                onGrabRelease = vm::grabRelease,
                onDismissReleases = vm::clearReleases,
                searchType = searchType,
                searchResults = searchResults,
                isSearching = isSearching,
                searchStatus = searchStatus,
                addProfiles = addProfiles,
                addFolders = addFolders,
                preferredProfileId = preferredProfileId,
                preferredFolder = preferredFolder,
                isLoadingAddOptions = isLoadingAddOptions,
                onSelectSearchType = vm::selectSearchType,
                onSearchMedia = vm::searchMedia,
                onRequestAddOptions = vm::loadAddOptions,
                onConfirmAdd = vm::confirmAdd,
                modifier = mod
            )
            ArrDockTab.SETTINGS -> SettingsScreen(
                configs = configs,
                health = snapshot.health,
                pollingSeconds = pollingSeconds,
                updateInfo = updateInfo,
                updateStatus = updateStatus,
                updateProgress = updateProgress,
                backupStatus = backupStatus,
                testResult = testResult,
                testInProgress = testInProgress,
                onSaveConfig = vm::saveConfig,
                onTestConfig = vm::testConfig,
                onClearTestResult = vm::clearTestResult,
                onSetPollingSeconds = vm::setPollingSeconds,
                onCheckUpdate = vm::checkForUpdate,
                onInstallUpdate = vm::installUpdate,
                onExportConfig = vm::exportConfigJson,
                onImportConfig = vm::importConfigJson,
                onClearPosterCache = vm::clearPosterCache,
                onWipeAllData = vm::wipeAllData,
                focusService = focusService,
                modifier = mod
            )
        }
    }
}
