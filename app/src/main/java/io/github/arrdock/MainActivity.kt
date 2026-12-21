package io.github.arrdock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import android.app.KeyguardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.arrdock.core.design.BentoProgressBar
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
    private var pendingMagnet by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val accentTheme by vm.accentTheme.collectAsState()
            ObsidianTheme(accent = accentTheme) {
                ArrDockRoot(
                    vm = vm,
                    incomingMagnet = pendingMagnet,
                    onConsumeMagnet = { pendingMagnet = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val candidate = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        }
        if (!candidate.isNullOrBlank() && candidate.contains("magnet:?", ignoreCase = true)) {
            val start = candidate.indexOf("magnet:?", ignoreCase = true)
            pendingMagnet = candidate.substring(start).lineSequence().first().trim()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArrDockRoot(
    vm: MainViewModel = viewModel(),
    incomingMagnet: String? = null,
    onConsumeMagnet: () -> Unit = {}
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(ArrDockTab.COCKPIT) }
    var focusService by remember { mutableStateOf<ServiceType?>(null) }

    val snapshot by vm.snapshot.collectAsState()
    val downHistory by vm.downHistory.collectAsState()
    val upHistory by vm.upHistory.collectAsState()
    val isManualRefreshing by vm.isManualRefreshing.collectAsState()
    val isQueueRefreshing by vm.isQueueRefreshing.collectAsState()
    val refreshConfirm by vm.refreshConfirm.collectAsState()
    val configs by vm.configs.collectAsState()
    val pollingSeconds by vm.pollingSeconds.collectAsState()
    val autoCheckUpdates by vm.autoCheckUpdates.collectAsState()
    val appLockEnabled by vm.appLockEnabled.collectAsState()
    val localAlertsEnabled by vm.localAlertsEnabled.collectAsState()
    val accentTheme by vm.accentTheme.collectAsState()
    val torrentDetails by vm.torrentDetails.collectAsState()
    val isLoadingTorrentDetails by vm.isLoadingTorrentDetails.collectAsState()

    var isUnlocked by remember { mutableStateOf(false) }
    val unlockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            isUnlocked = true
        }
    }

    LaunchedEffect(appLockEnabled) {
        if (!appLockEnabled) {
            isUnlocked = true
        } else if (!isUnlocked) {
            val km = context.getSystemService(KeyguardManager::class.java)
            @Suppress("DEPRECATION")
            val intent = km?.createConfirmDeviceCredentialIntent("Unlock ArrDock", "Verify identity to open your vault")
            if (intent != null) {
                unlockLauncher.launch(intent)
            } else {
                isUnlocked = true
            }
        }
    }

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
    val showUpdatePopup by vm.showUpdatePopup.collectAsState()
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
                refreshConfirm = refreshConfirm,
                onRefresh = vm::refreshManual,
                onTogglePauseAll = vm::togglePauseAll,
                onToggleAltSpeed = vm::toggleAltSpeed,
                onToggleTorrentPause = vm::toggleTorrentPause,
                onRemoveQueueWarning = vm::removeQueueWarning,
                onImportQueueWarning = vm::triggerImportRescan,
                onApproveRequest = vm::approveRequest,
                onDeclineRequest = vm::declineRequest,
                onSearchBazarrMissing = vm::searchBazarrMissing,
                onScanJellyfin = vm::scanJellyfinLibrary,
                onTestProwlarr = vm::testAllProwlarrIndexers,
                onOpenServiceSetup = { service ->
                    focusService = service
                    activeTab = ArrDockTab.SETTINGS
                },
                onOpenQueue = { activeTab = ArrDockTab.QUEUE },
                modifier = mod
            )
            ArrDockTab.QUEUE -> QueueScreen(
                torrents = snapshot.torrents,
                isConfigured = (configs[ServiceType.QBITTORRENT]?.isConfigured == true),
                allPaused = snapshot.transfer.allPaused,
                isManualRefreshing = isQueueRefreshing,
                torrentDetails = torrentDetails,
                isLoadingTorrentDetails = isLoadingTorrentDetails,
                onRefresh = vm::refreshQueueOnly,
                onConfigureQbit = {
                    focusService = ServiceType.QBITTORRENT
                    activeTab = ArrDockTab.SETTINGS
                },
                onTogglePauseAll = vm::togglePauseAll,
                onReannounceStalled = vm::reannounceStalled,
                onTogglePause = vm::toggleTorrentPause,
                onReannounce = vm::reannounceTorrent,
                onDelete = vm::deleteTorrent,
                onOpenTorrentDetails = vm::loadTorrentDetails,
                onDismissTorrentDetails = vm::clearTorrentDetails,
                onToggleSequential = vm::toggleTorrentSequential,
                onSetDlLimit = vm::setTorrentDlLimit,
                onSetUlLimit = vm::setTorrentUlLimit,
                onSetCategory = vm::setTorrentCategory,
                onSetLocation = vm::setTorrentLocation,
                onBatchPause = vm::batchSetPaused,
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
                onConfigureService = { svc ->
                    focusService = svc
                    activeTab = ArrDockTab.SETTINGS
                },
                onUpdateSeriesProfile = vm::updateSeriesProfile,
                onUpdateMovieProfile = vm::updateMovieProfile,
                onUpdateSeriesMonitorMode = vm::updateSeriesMonitorMode,
                modifier = mod
            )
            ArrDockTab.SETTINGS -> SettingsScreen(
                configs = configs,
                health = snapshot.health,
                pollingSeconds = pollingSeconds,
                autoCheckUpdates = autoCheckUpdates,
                appLockEnabled = appLockEnabled,
                localAlertsEnabled = localAlertsEnabled,
                accentTheme = accentTheme,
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
                onSetAutoCheckUpdates = vm::setAutoCheckUpdates,
                onSetAppLockEnabled = vm::setAppLockEnabled,
                onSetLocalAlertsEnabled = vm::setLocalAlertsEnabled,
                onSetAccentTheme = vm::setAccentTheme,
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

    // Incoming magnet link dialog
    if (!incomingMagnet.isNullOrBlank()) {
        var magnetCategory by remember(incomingMagnet) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onConsumeMagnet,
            containerColor = ObsidianTokens.CardSurfaceSolid,
            title = { Text("Add Magnet to qBittorrent", color = ObsidianTokens.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = incomingMagnet.take(120),
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianTokens.TextSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = magnetCategory,
                        onValueChange = { magnetCategory = it },
                        label = { Text("Category (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.addMagnetLink(incomingMagnet, magnetCategory.trim())
                    activeTab = ArrDockTab.QUEUE
                    onConsumeMagnet()
                }) {
                    Text("Add Torrent", color = ObsidianTokens.Cyan, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = onConsumeMagnet) {
                    Text("Cancel", color = ObsidianTokens.TextSecondary)
                }
            }
        )
    }

    // Sleek launch update bottom sheet
    val availableUpdate = updateInfo
    if (showUpdatePopup && availableUpdate != null && availableUpdate.isNewer) {
        ModalBottomSheet(
            onDismissRequest = vm::dismissUpdatePopup,
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "UPDATE AVAILABLE",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianTokens.Emerald
                )
                Text(
                    text = "ArrDock ${availableUpdate.tagName}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ObsidianTokens.TextPrimary
                )
                if (availableUpdate.releaseNotes.isNotBlank()) {
                    Text(
                        text = availableUpdate.releaseNotes.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextSecondary,
                        maxLines = 8,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (updateProgress != null) {
                    Spacer(Modifier.height(4.dp))
                    BentoProgressBar(progress = updateProgress ?: 0f, color = ObsidianTokens.Emerald)
                }
                if (!updateStatus.isNullOrBlank()) {
                    Text(updateStatus.orEmpty(), style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.Cyan)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = vm::dismissUpdatePopup) {
                        Text("Later", color = ObsidianTokens.TextSecondary)
                    }
                    FilledTonalButton(
                        onClick = {
                            if (BuildConfig.SELF_UPDATE_ENABLED && availableUpdate.apkDownloadUrl != null) {
                                vm.installUpdate(availableUpdate)
                            } else {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(availableUpdate.htmlUrl)))
                                vm.dismissUpdatePopup()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.EmeraldDim,
                            contentColor = ObsidianTokens.Emerald
                        )
                    ) {
                        Text(
                            text = if (BuildConfig.SELF_UPDATE_ENABLED && availableUpdate.apkDownloadUrl != null) {
                                "Update Now"
                            } else {
                                "Open Release"
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}
