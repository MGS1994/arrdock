package io.github.arrdock

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.arrdock.core.design.BentoCard
import io.github.arrdock.core.design.BentoProgressBar
import io.github.arrdock.core.design.ObsidianTheme
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.media.JellyfinClientPickerSheet
import io.github.arrdock.core.media.JellyfinLauncher
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.ui.MainViewModel
import io.github.arrdock.ui.cockpit.CockpitScreen
import io.github.arrdock.ui.cockpit.CommandPaletteSheet
import io.github.arrdock.ui.library.LibraryScreen
import io.github.arrdock.ui.queue.QueueScreen
import io.github.arrdock.ui.settings.SettingsScreen

private enum class ArrDockTab(val label: String, val icon: ImageVector) {
    COCKPIT("Cockpit", Icons.Rounded.Dashboard),
    QUEUE("Queue", Icons.Rounded.Download),
    LIBRARY("Library", Icons.Rounded.VideoLibrary),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : FragmentActivity() {
    private var pendingMagnet by mutableStateOf<String?>(null)
    private var pendingTorrentFile by mutableStateOf<Pair<String, ByteArray>?>(null)
    private var pendingShortcutAction by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIncomingIntent(intent)
        enableEdgeToEdge()
        setContent {
            val vm: MainViewModel = viewModel()
            val accentTheme by vm.accentTheme.collectAsStateWithLifecycle()
            val oledPureBlack by vm.oledPureBlack.collectAsStateWithLifecycle()
            ObsidianTheme(accent = accentTheme, pureBlack = oledPureBlack) {
                ArrDockRoot(
                    activity = this,
                    vm = vm,
                    incomingMagnet = pendingMagnet,
                    onConsumeMagnet = { pendingMagnet = null },
                    incomingTorrentFile = pendingTorrentFile,
                    onConsumeTorrentFile = { pendingTorrentFile = null },
                    incomingShortcut = pendingShortcutAction,
                    onConsumeShortcut = { pendingShortcutAction = null }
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
        val action = intent.action
        if (action in setOf(
                "io.github.arrdock.ACTION_SHORTCUT_QUEUE",
                "io.github.arrdock.ACTION_SHORTCUT_ADD",
                "io.github.arrdock.ACTION_SHORTCUT_WANTED",
                "io.github.arrdock.ACTION_SHORTCUT_ALTSPEED"
            )
        ) {
            pendingShortcutAction = action
            return
        }

        // Handle .torrent files via VIEW / SEND
        val mime = intent.type.orEmpty()
        if (mime.equals("application/x-bittorrent", ignoreCase = true)) {
            val uri: Uri? = if (action == Intent.ACTION_SEND) {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            } else {
                intent.data
            }
            if (uri != null) {
                runCatching {
                    val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    if (bytes != null && bytes.isNotEmpty() && bytes.size <= 10 * 1024 * 1024) {
                        val name = uri.lastPathSegment?.substringAfterLast('/')?.ifBlank { "shared.torrent" } ?: "shared.torrent"
                        pendingTorrentFile = name to bytes
                    }
                }
                return
            }
        }

        val candidate = when (action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)
            else -> null
        }
        if (!candidate.isNullOrBlank() && candidate.contains("magnet:?", ignoreCase = true)) {
            val start = candidate.indexOf("magnet:?", ignoreCase = true)
            pendingMagnet = candidate.substring(start).lineSequence().first().trim()
        }
    }

    fun promptBiometricUnlock(onSuccess: () -> Unit, onError: (String) -> Unit) {
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        val canAuth = BiometricManager.from(this).canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            // No device lock enrolled — do not trap user out of their own app.
            onSuccess()
            return
        }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Unlock ArrDock")
            .setSubtitle("Verify identity to access your self-hosted stack")
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(info)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArrDockRoot(
    activity: MainActivity,
    vm: MainViewModel = viewModel(),
    incomingMagnet: String? = null,
    onConsumeMagnet: () -> Unit = {},
    incomingTorrentFile: Pair<String, ByteArray>? = null,
    onConsumeTorrentFile: () -> Unit = {},
    incomingShortcut: String? = null,
    onConsumeShortcut: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var activeTabName by rememberSaveable { mutableStateOf(ArrDockTab.COCKPIT.name) }
    var librarySubTabRequest by rememberSaveable { mutableStateOf<String?>(null) }
    val activeTab = remember(activeTabName) {
        runCatching { ArrDockTab.valueOf(activeTabName) }.getOrDefault(ArrDockTab.COCKPIT)
    }

    LaunchedEffect(incomingShortcut) {
        when (incomingShortcut) {
            "io.github.arrdock.ACTION_SHORTCUT_QUEUE" -> {
                activeTabName = ArrDockTab.QUEUE.name
                onConsumeShortcut()
            }
            "io.github.arrdock.ACTION_SHORTCUT_ADD" -> {
                librarySubTabRequest = "ADD"
                activeTabName = ArrDockTab.LIBRARY.name
                onConsumeShortcut()
            }
            "io.github.arrdock.ACTION_SHORTCUT_WANTED" -> {
                librarySubTabRequest = "WANTED"
                activeTabName = ArrDockTab.LIBRARY.name
                onConsumeShortcut()
            }
            "io.github.arrdock.ACTION_SHORTCUT_ALTSPEED" -> {
                vm.toggleAltSpeed()
                activeTabName = ArrDockTab.COCKPIT.name
                onConsumeShortcut()
            }
        }
    }
    var focusServiceName by rememberSaveable { mutableStateOf<String?>(null) }
    val focusService = remember(focusServiceName) {
        focusServiceName?.let { runCatching { ServiceType.valueOf(it) }.getOrNull() }
    }

    val appLockEnabled by vm.appLockEnabled.collectAsStateWithLifecycle()
    var isUnlocked by remember { mutableStateOf(!appLockEnabled) }
    var isForeground by remember { mutableStateOf(true) }
    var suppressNextLock by remember { mutableStateOf(false) }
    var lockError by remember { mutableStateOf<String?>(null) }

    // Pause polling on ON_STOP and re-lock when App Lock is enabled.
    DisposableEffect(lifecycleOwner, appLockEnabled) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    isForeground = true
                    suppressNextLock = false
                    if (!appLockEnabled) isUnlocked = true
                    vm.setAppLifecycleActive(foreground = true, unlocked = isUnlocked)
                }
                Lifecycle.Event.ON_STOP -> {
                    isForeground = false
                    if (appLockEnabled && !suppressNextLock) isUnlocked = false
                    vm.setAppLifecycleActive(foreground = false, unlocked = isUnlocked)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(appLockEnabled, isUnlocked, isForeground) {
        vm.setAppLifecycleActive(foreground = isForeground, unlocked = isUnlocked || !appLockEnabled)
        if (appLockEnabled && !isUnlocked && isForeground) {
            lockError = null
            activity.promptBiometricUnlock(
                onSuccess = {
                    isUnlocked = true
                    lockError = null
                },
                onError = { msg -> lockError = msg }
            )
        }
    }

    // Strict security gate: NEVER render live cockpit/vault UI while locked.
    if (appLockEnabled && !isUnlocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianTokens.Background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            BentoCard(accentGlow = ObsidianTokens.Cyan, contentPadding = 24.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = ObsidianTokens.Cyan,
                        modifier = Modifier.size(36.dp)
                    )
                    Text("ArrDock Locked", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = lockError ?: "Verify your identity to view your stack.",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (lockError != null) ObsidianTokens.Rose else ObsidianTokens.TextSecondary
                    )
                    FilledTonalButton(
                        onClick = {
                            lockError = null
                            activity.promptBiometricUnlock(
                                onSuccess = { isUnlocked = true },
                                onError = { msg -> lockError = msg }
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.CyanDim,
                            contentColor = ObsidianTokens.Cyan
                        )
                    ) {
                        Text("Unlock", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        return
    }

    val snapshot by vm.snapshot.collectAsStateWithLifecycle()
    val downHistory by vm.downHistory.collectAsStateWithLifecycle()
    val upHistory by vm.upHistory.collectAsStateWithLifecycle()
    val isManualRefreshing by vm.isManualRefreshing.collectAsStateWithLifecycle()
    val isQueueRefreshing by vm.isQueueRefreshing.collectAsStateWithLifecycle()
    val refreshConfirm by vm.refreshConfirm.collectAsStateWithLifecycle()
    val errorMessage by vm.errorMessage.collectAsStateWithLifecycle()
    val configs by vm.configs.collectAsStateWithLifecycle()
    val extraInstances by vm.extraInstances.collectAsStateWithLifecycle()
    val lastManualImportFolder by vm.lastManualImportFolder.collectAsStateWithLifecycle()
    var showManualImportFromCockpit by remember { mutableStateOf(false) }
    val pollingSeconds by vm.pollingSeconds.collectAsStateWithLifecycle()
    val autoCheckUpdates by vm.autoCheckUpdates.collectAsStateWithLifecycle()
    val localAlertsEnabled by vm.localAlertsEnabled.collectAsStateWithLifecycle()
    val accentTheme by vm.accentTheme.collectAsStateWithLifecycle()
    val oledPureBlack by vm.oledPureBlack.collectAsStateWithLifecycle()
    val prowlarrResults by vm.prowlarrResults.collectAsStateWithLifecycle()
    val isSearchingProwlarr by vm.isSearchingProwlarr.collectAsStateWithLifecycle()
    var showCommandPalette by remember { mutableStateOf(false) }
    val torrentDetails by vm.torrentDetails.collectAsStateWithLifecycle()
    val isLoadingTorrentDetails by vm.isLoadingTorrentDetails.collectAsStateWithLifecycle()

    val seriesList by vm.seriesList.collectAsStateWithLifecycle()
    val moviesList by vm.moviesList.collectAsStateWithLifecycle()
    val sonarrTags by vm.sonarrTags.collectAsStateWithLifecycle()
    val radarrTags by vm.radarrTags.collectAsStateWithLifecycle()
    val globalLimits by vm.globalLimits.collectAsStateWithLifecycle()
    val wantedMissing by vm.wantedMissing.collectAsStateWithLifecycle()
    val wantedCutoff by vm.wantedCutoff.collectAsStateWithLifecycle()
    val isLoadingWanted by vm.isLoadingWanted.collectAsStateWithLifecycle()
    val libraryGridView by vm.libraryGridView.collectAsStateWithLifecycle()
    val queueSwipeLeft by vm.queueSwipeLeft.collectAsStateWithLifecycle()
    val queueSwipeRight by vm.queueSwipeRight.collectAsStateWithLifecycle()
    val freeSpacePauseGb by vm.freeSpacePauseGb.collectAsStateWithLifecycle()
    val freeSpaceUseAltSpeed by vm.freeSpaceUseAltSpeed.collectAsStateWithLifecycle()
    val defaultJellyfinPackage by vm.defaultJellyfinPackage.collectAsStateWithLifecycle()
    val pendingJellyfinUrl by vm.pendingJellyfinUrl.collectAsStateWithLifecycle()
    var showJellyfinPickerForUrl by remember { mutableStateOf<String?>(null) }
    val cockpitCardOrder by vm.cockpitCardOrder.collectAsStateWithLifecycle()
    val hiddenCockpitCards by vm.hiddenCockpitCards.collectAsStateWithLifecycle()
    val monthCalendar by vm.monthCalendar.collectAsStateWithLifecycle()
    val manualImports by vm.manualImports.collectAsStateWithLifecycle()
    val isLoadingManualImports by vm.isLoadingManualImports.collectAsStateWithLifecycle()
    val fsListing by vm.fsListing.collectAsStateWithLifecycle()
    val isLoadingFs by vm.isLoadingFs.collectAsStateWithLifecycle()
    val fsError by vm.fsError.collectAsStateWithLifecycle()
    val activities by vm.activities.collectAsStateWithLifecycle()
    val isLoadingLibrary by vm.isLoadingLibrary.collectAsStateWithLifecycle()
    val libraryStatus by vm.libraryStatus.collectAsStateWithLifecycle()
    val seasonEpisodes by vm.seasonEpisodes.collectAsStateWithLifecycle()
    val loadingSeasonKey by vm.loadingSeasonKey.collectAsStateWithLifecycle()
    val releases by vm.releases.collectAsStateWithLifecycle()
    val releasesTitle by vm.releasesTitle.collectAsStateWithLifecycle()
    val isLoadingReleases by vm.isLoadingReleases.collectAsStateWithLifecycle()

    val searchType by vm.searchType.collectAsStateWithLifecycle()
    val searchResults by vm.searchResults.collectAsStateWithLifecycle()
    val isSearching by vm.isSearching.collectAsStateWithLifecycle()
    val searchStatus by vm.searchStatus.collectAsStateWithLifecycle()
    val addProfiles by vm.addProfiles.collectAsStateWithLifecycle()
    val addFolders by vm.addFolders.collectAsStateWithLifecycle()
    val preferredProfileId by vm.preferredProfileId.collectAsStateWithLifecycle()
    val preferredFolder by vm.preferredFolder.collectAsStateWithLifecycle()
    val isLoadingAddOptions by vm.isLoadingAddOptions.collectAsStateWithLifecycle()

    val testResult by vm.testResult.collectAsStateWithLifecycle()
    val testInProgress by vm.testInProgress.collectAsStateWithLifecycle()
    val backupStatus by vm.backupStatus.collectAsStateWithLifecycle()

    val updateInfo by vm.updateInfo.collectAsStateWithLifecycle()
    val showUpdatePopup by vm.showUpdatePopup.collectAsStateWithLifecycle()
    val updateStatus by vm.updateStatus.collectAsStateWithLifecycle()
    val updateProgress by vm.updateProgress.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(errorMessage) {
        val msg = errorMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.clearErrorMessage()
        }
    }

    LaunchedEffect(pendingJellyfinUrl, defaultJellyfinPackage) {
        val targetUrl = pendingJellyfinUrl ?: return@LaunchedEffect
        if (defaultJellyfinPackage == JellyfinLauncher.PREF_ASK) {
            showJellyfinPickerForUrl = targetUrl
            vm.consumePendingJellyfinUrl()
        } else {
            suppressNextLock = true
            JellyfinLauncher.open(context, targetUrl, defaultJellyfinPackage)
                .onSuccess { notice ->
                    if (!notice.isNullOrBlank()) vm.notifyMessage(notice)
                }
                .onFailure {
                    // Saved app missing or failed -> re-open picker so user isn't stuck
                    suppressNextLock = false
                    showJellyfinPickerForUrl = targetUrl
                    vm.notifyMessage("Couldn't open saved Jellyfin client — pick another app.")
                }
            vm.consumePendingJellyfinUrl()
        }
    }

    val jellyfinBaseUrl = remember(configs) {
        configs[ServiceType.JELLYFIN]?.normalizedBaseUrl().orEmpty()
    }
    val ambientAccent = MaterialTheme.colorScheme.primary
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
    val canvasColor = if (oledPureBlack) Color.Black else ObsidianTokens.Background

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(canvasColor)
            .background(
                Brush.radialGradient(
                    colors = listOf(ambientAccent.copy(alpha = if (oledPureBlack) 0.06f else 0.10f), Color.Transparent),
                    center = Offset(260f, 120f),
                    radius = 900f
                )
            )
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                FloatingObsidianNavRail(
                    activeTab = activeTab,
                    onSelectTab = { tab ->
                        if (tab != ArrDockTab.SETTINGS) focusServiceName = null
                        activeTabName = tab.name
                    }
                )
            }
            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = Color.Transparent,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        androidx.compose.material3.Snackbar(
                            snackbarData = data,
                            containerColor = ObsidianTokens.CardSurfaceSolid,
                            contentColor = ObsidianTokens.TextPrimary,
                            actionColor = ambientAccent,
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                },
                bottomBar = {
                    if (!isWideScreen) {
                        FloatingObsidianNavBar(
                            activeTab = activeTab,
                            onSelectTab = { tab ->
                                if (tab != ArrDockTab.SETTINGS) focusServiceName = null
                                activeTabName = tab.name
                            }
                        )
                    }
                }
            ) { innerPadding ->
                val mod = Modifier.padding(innerPadding)
                Crossfade(
                    targetState = activeTab,
                    animationSpec = tween(durationMillis = 200),
                    label = "tab_crossfade"
                ) { currentTab ->
                when (currentTab) {
                    ArrDockTab.COCKPIT -> CockpitScreen(
                        snapshot = snapshot,
                        downHistory = downHistory,
                        upHistory = upHistory,
                        isManualRefreshing = isManualRefreshing,
                        refreshConfirm = refreshConfirm,
                        jellyfinBaseUrl = jellyfinBaseUrl,
                        posterLoader = vm.posterLoader,
                        seriesList = seriesList,
                        moviesList = moviesList,
                        sonarrApiKey = configs[ServiceType.SONARR]?.apiKey,
                        sonarrAllowSelfSigned = configs[ServiceType.SONARR]?.allowSelfSignedTls == true,
                        radarrApiKey = configs[ServiceType.RADARR]?.apiKey,
                        radarrAllowSelfSigned = configs[ServiceType.RADARR]?.allowSelfSignedTls == true,
                        onOpenJellyfin = vm::requestOpenJellyfin,
                        onOpenLibrary = { activeTabName = ArrDockTab.LIBRARY.name },
                        cardOrder = cockpitCardOrder,
                        hiddenCards = hiddenCockpitCards,
                        monthCalendar = monthCalendar,
                        onLoadMonthCalendar = vm::loadMonthCalendar,
                        onRefresh = vm::refreshManual,
                        onTogglePauseAll = vm::togglePauseAll,
                        onToggleAltSpeed = vm::toggleAltSpeed,
                        onToggleTorrentPause = vm::toggleTorrentPause,
                        onRemoveQueueWarning = vm::removeQueueWarning,
                        onImportQueueWarning = vm::triggerImportRescan,
                        onManualImportQueueWarning = { warn ->
                            vm.loadManualImportsForWarning(warn)
                            showManualImportFromCockpit = true
                        },
                        onApproveRequest = vm::approveRequest,
                        onDeclineRequest = vm::declineRequest,
                        onSearchBazarrMissing = vm::searchBazarrMissing,
                        onScanJellyfin = vm::scanJellyfinLibrary,
                        onControlJellyfinSession = vm::controlJellyfinSession,
                        onSendJellyfinMessage = vm::sendJellyfinMessage,
                        onTestProwlarr = vm::testAllProwlarrIndexers,
                        onOpenServiceSetup = { service ->
                            focusServiceName = service.name
                            activeTabName = ArrDockTab.SETTINGS.name
                        },
                        onOpenQueue = { activeTabName = ArrDockTab.QUEUE.name },
                        onOpenCommandPalette = { showCommandPalette = true },
                        modifier = mod
                    )
                ArrDockTab.QUEUE -> QueueScreen(
                    torrents = snapshot.torrents,
                    isConfigured = (configs[ServiceType.QBITTORRENT]?.isConfigured == true),
                    allPaused = snapshot.transfer.allPaused,
                    isManualRefreshing = isQueueRefreshing,
                    torrentDetails = torrentDetails,
                    isLoadingTorrentDetails = isLoadingTorrentDetails,
                    swipeLeftAction = queueSwipeLeft,
                    swipeRightAction = queueSwipeRight,
                    globalLimits = globalLimits,
                    onLoadGlobalLimits = vm::loadGlobalLimits,
                    onSetGlobalDlLimit = vm::setGlobalDlLimit,
                    onSetGlobalUlLimit = vm::setGlobalUlLimit,
                    onRefresh = vm::refreshQueueOnly,
                    onConfigureQbit = {
                        focusServiceName = ServiceType.QBITTORRENT.name
                        activeTabName = ArrDockTab.SETTINGS.name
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
                    jellyfinBaseUrl = jellyfinBaseUrl,
                    onOpenJellyfin = vm::requestOpenJellyfin,
                    seriesList = seriesList,
                    moviesList = moviesList,
                sonarrTags = sonarrTags,
                radarrTags = radarrTags,
                onBulkEditSeries = { ids, monitored -> vm.bulkEditSeries(ids, monitored = monitored) },
                onBulkEditMovies = { ids, monitored -> vm.bulkEditMovies(ids, monitored = monitored) },
                liveQueue = snapshot.liveQueue,
                wantedMissing = wantedMissing,
                wantedCutoff = wantedCutoff,
                isLoadingWanted = isLoadingWanted,
                onRefreshWanted = vm::loadWanted,
                onBatchSearchWanted = vm::batchSearchWanted,
                isGridView = libraryGridView,
                onToggleGridView = { vm.setLibraryGridView(!libraryGridView) },
                activities = activities,
                onDismissActivity = vm::dismissActivity,
                manualImports = manualImports,
                isLoadingManualImports = isLoadingManualImports,
                onScanManualImports = vm::loadManualImports,
                onExecuteManualImport = vm::executeManualImport,
                onClearManualImports = vm::clearManualImports,
                fsListing = fsListing,
                isLoadingFs = isLoadingFs,
                fsError = fsError,
                onBrowseFs = vm::browseFilesystem,
                onClearFs = vm::clearFsBrowser,
                initialSubTab = librarySubTabRequest,
                onConsumeSubTab = { librarySubTabRequest = null },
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
                onManualSearchSeason = vm::loadSeasonReleases,
                onUpdateSeriesDetails = vm::updateSeriesDetails,
                onRefreshSeries = vm::refreshSeries,
                onDeleteSeries = vm::deleteSeries,
                onToggleMovieMonitored = vm::toggleMovieMonitored,
                onSearchMovie = vm::searchMovie,
                onManualSearchMovie = vm::loadMovieReleases,
                onRefreshMovie = vm::refreshMovie,
                onDeleteMovie = vm::deleteMovie,
                onRssSync = vm::triggerRssSync,
                onRenameSeries = vm::triggerRenameSeries,
                onRenameMovie = vm::triggerRenameMovie,
                onRescanSeries = vm::triggerRescanSeries,
                onRescanMovie = vm::triggerRescanMovie,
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
                    focusServiceName = svc.name
                    activeTabName = ArrDockTab.SETTINGS.name
                },
                onUpdateSeriesProfile = vm::updateSeriesProfile,
                onUpdateMovieProfile = vm::updateMovieProfile,
                onUpdateSeriesMonitorMode = vm::updateSeriesMonitorMode,
                modifier = mod
            )
            ArrDockTab.SETTINGS -> SettingsScreen(
                configs = configs,
                extraInstances = extraInstances,
                health = snapshot.health,
                pollingSeconds = pollingSeconds,
                autoCheckUpdates = autoCheckUpdates,
                appLockEnabled = appLockEnabled,
                localAlertsEnabled = localAlertsEnabled,
                accentTheme = accentTheme,
                oledPureBlack = oledPureBlack,
                queueSwipeLeft = queueSwipeLeft,
                queueSwipeRight = queueSwipeRight,
                freeSpacePauseGb = freeSpacePauseGb,
                freeSpaceUseAltSpeed = freeSpaceUseAltSpeed,
                defaultJellyfinPackage = defaultJellyfinPackage,
                jellyfinBaseUrl = jellyfinBaseUrl,
                cockpitCardOrder = cockpitCardOrder,
                hiddenCockpitCards = hiddenCockpitCards,
                updateInfo = updateInfo,
                updateStatus = updateStatus,
                updateProgress = updateProgress,
                backupStatus = backupStatus,
                testResult = testResult,
                testInProgress = testInProgress,
                onSaveConfig = vm::saveConfig,
                onSaveExtraInstance = vm::saveExtraInstance,
                onRemoveExtraInstance = vm::removeExtraInstance,
                onTestConfig = vm::testConfig,
                onClearTestResult = vm::clearTestResult,
                onSetPollingSeconds = vm::setPollingSeconds,
                onSetAutoCheckUpdates = vm::setAutoCheckUpdates,
                onSetAppLockEnabled = { enabled ->
                    vm.setAppLockEnabled(enabled)
                    isUnlocked = true
                },
                onSetLocalAlertsEnabled = vm::setLocalAlertsEnabled,
                onSetAccentTheme = vm::setAccentTheme,
                onSetOledPureBlack = vm::setOledPureBlack,
                onSetQueueSwipeLeft = vm::setQueueSwipeLeft,
                onSetQueueSwipeRight = vm::setQueueSwipeRight,
                onSetFreeSpacePauseGb = vm::setFreeSpacePauseGb,
                onSetFreeSpaceUseAltSpeed = vm::setFreeSpaceUseAltSpeed,
                onSetDefaultJellyfinPackage = vm::setDefaultJellyfinPackage,
                onMoveCockpitCard = vm::moveCockpitCard,
                onToggleCockpitCardHidden = vm::toggleCockpitCardHidden,
                onCheckUpdate = vm::checkForUpdate,
                onInstallUpdate = vm::installUpdate,
                onExportConfig = vm::exportConfigJson,
                onExportConfigAsync = vm::exportConfigJsonAsync,
                onImportConfig = vm::importConfigJson,
                onSetBackupStatus = vm::setBackupStatus,
                onSuppressNextLock = { suppressNextLock = true },
                onNotifyMessage = vm::notifyMessage,
                onClearPosterCache = vm::clearPosterCache,
                onWipeAllData = vm::wipeAllData,
                focusService = focusService,
                modifier = mod
            )
            }
            }
        }
        }
    }

    showJellyfinPickerForUrl?.let { targetUrl ->
        JellyfinClientPickerSheet(
            title = "Open Jellyfin with…",
            subtitle = "Pick a native Jellyfin app (Official Jellyfin, Afinity, NotJustFin) or your browser.",
            currentDefault = defaultJellyfinPackage,
            sampleUrl = targetUrl,
            showAskOption = false,
            defaultRemember = true,
            onSelect = { pkg, rememberDefault ->
                if (rememberDefault) {
                    vm.setDefaultJellyfinPackage(pkg)
                }
                suppressNextLock = true
                JellyfinLauncher.open(context, targetUrl, pkg)
                    .onSuccess { notice ->
                        if (!notice.isNullOrBlank()) vm.notifyMessage(notice)
                    }
                    .onFailure { err ->
                        suppressNextLock = false
                        vm.notifyMessage(err.message ?: "Failed to open Jellyfin client")
                    }
                showJellyfinPickerForUrl = null
            },
            onDismiss = { showJellyfinPickerForUrl = null }
        )
    }

    if (showManualImportFromCockpit) {
        io.github.arrdock.ui.library.ManualImportSheet(
            candidates = manualImports,
            isLoading = isLoadingManualImports,
            seriesList = seriesList,
            moviesList = moviesList,
            seasonEpisodes = seasonEpisodes,
            loadingSeasonKey = loadingSeasonKey,
            onLoadSeasonEpisodes = vm::loadSeasonEpisodes,
            defaultSonarrFolder = lastManualImportFolder.ifBlank { seriesList.firstOrNull()?.rootFolderPath.orEmpty() },
            defaultRadarrFolder = lastManualImportFolder.ifBlank { moviesList.firstOrNull()?.rootFolderPath.orEmpty() },
            fsListing = fsListing,
            isLoadingFs = isLoadingFs,
            fsError = fsError,
            onBrowseFs = vm::browseFilesystem,
            onClearFs = vm::clearFsBrowser,
            onScan = vm::loadManualImports,
            onImport = vm::executeManualImport,
            onDismiss = {
                showManualImportFromCockpit = false
                vm.clearManualImports()
            }
        )
    }

    if (showCommandPalette) {
        CommandPaletteSheet(
            seriesList = seriesList,
            moviesList = moviesList,
            torrents = snapshot.torrents,
            calendar = monthCalendar.ifEmpty { snapshot.calendar },
            prowlarrConfigured = configs[ServiceType.PROWLARR]?.isConfigured == true,
            prowlarrResults = prowlarrResults,
            isSearchingProwlarr = isSearchingProwlarr,
            onSearchProwlarr = vm::searchProwlarr,
            onSendProwlarrToQbit = vm::sendProwlarrToQbit,
            onJumpToLibrary = { subTab ->
                librarySubTabRequest = subTab
                activeTabName = ArrDockTab.LIBRARY.name
            },
            onJumpToQueue = { activeTabName = ArrDockTab.QUEUE.name },
            onDismiss = {
                showCommandPalette = false
                vm.clearProwlarrSearch()
            }
        )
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
                    activeTabName = ArrDockTab.QUEUE.name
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

    // Incoming .torrent file dialog
    if (incomingTorrentFile != null) {
        val (fileName, fileBytes) = incomingTorrentFile
        var torrentCategory by remember(fileName) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = onConsumeTorrentFile,
            containerColor = ObsidianTokens.CardSurfaceSolid,
            title = { Text("Upload .torrent to qBittorrent", color = ObsidianTokens.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "$fileName (${io.github.arrdock.core.model.Formatters.bytes(fileBytes.size.toLong())})",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianTokens.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    OutlinedTextField(
                        value = torrentCategory,
                        onValueChange = { torrentCategory = it },
                        label = { Text("Category (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.addTorrentFile(fileName, fileBytes, torrentCategory.trim())
                    activeTabName = ArrDockTab.QUEUE.name
                    onConsumeTorrentFile()
                }) {
                    Text("Upload", color = ObsidianTokens.Emerald, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = onConsumeTorrentFile) {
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

@Composable
private fun FloatingObsidianNavBar(
    activeTab: ArrDockTab,
    onSelectTab: (ArrDockTab) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 26.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = Color(0xCC181C24),
            border = BorderStroke(0.8.dp, Color(0x1EFFFFFF)),
            shadowElevation = 16.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 5.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ArrDockTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) ObsidianTokens.ActivePillSurface else Color.Transparent,
                        animationSpec = tween(durationMillis = 200),
                        label = "nav_bg"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (selected) ObsidianTokens.ActivePillContent else ObsidianTokens.TextSecondary,
                        animationSpec = tween(durationMillis = 200),
                        label = "nav_fg"
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(26.dp))
                            .background(bgColor)
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = fgColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = if (tab == ArrDockTab.COCKPIT) "Home" else tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = fgColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingObsidianNavRail(
    activeTab: ArrDockTab,
    onSelectTab: (ArrDockTab) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxHeight(),
            shape = RoundedCornerShape(24.dp),
            color = ObsidianTokens.CardSurfaceSolid.copy(alpha = 0.94f),
            border = BorderStroke(
                width = 1.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(ObsidianTokens.TopEdgeSheen, ObsidianTokens.CardBorder)
                )
            ),
            shadowElevation = 10.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ArrDockTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    val bgColor by animateColorAsState(
                        targetValue = if (selected) accent.copy(alpha = 0.16f) else Color.Transparent,
                        animationSpec = tween(durationMillis = 200),
                        label = "rail_bg"
                    )
                    val fgColor by animateColorAsState(
                        targetValue = if (selected) accent else ObsidianTokens.TextMuted,
                        animationSpec = tween(durationMillis = 200),
                        label = "rail_fg"
                    )
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(bgColor)
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = fgColor,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = tab.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = fgColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}


