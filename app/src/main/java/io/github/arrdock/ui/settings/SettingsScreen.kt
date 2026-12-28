package io.github.arrdock.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.ManageSearch
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.BuildConfig
import io.github.arrdock.core.design.BentoProgressBar
import io.github.arrdock.core.design.LocalOledPureBlack
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.design.StatusDot
import io.github.arrdock.core.media.JellyfinClientPickerSheet
import io.github.arrdock.core.media.JellyfinLauncher
import io.github.arrdock.core.model.AccentTheme
import io.github.arrdock.core.model.CockpitCardId
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.QueueSwipeAction
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.security.BackupFileHelper
import io.github.arrdock.core.security.SavedBackupFile
import io.github.arrdock.core.update.UpdateInfo

private enum class SettingsHubTab(val label: String) {
    STACK("Stack"),
    APP("App"),
    VAULT("Vault")
}

private enum class AppSubSheet {
    ACCENT, REFRESH, COCKPIT, SWIPES, FREE_SPACE, JELLYFIN_CLIENT
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    configs: Map<ServiceType, ServiceConfig>,
    extraInstances: List<ServiceConfig> = emptyList(),
    health: Map<ServiceType, ServiceHealth> = emptyMap(),
    pollingSeconds: Int,
    autoCheckUpdates: Boolean = true,
    appLockEnabled: Boolean = false,
    localAlertsEnabled: Boolean = false,
    accentTheme: AccentTheme = AccentTheme.CYAN,
    oledPureBlack: Boolean = false,
    queueSwipeLeft: QueueSwipeAction = QueueSwipeAction.DELETE,
    queueSwipeRight: QueueSwipeAction = QueueSwipeAction.PAUSE_RESUME,
    freeSpacePauseGb: Int = 0,
    freeSpaceUseAltSpeed: Boolean = true,
    defaultJellyfinPackage: String = JellyfinLauncher.PREF_ASK,
    jellyfinBaseUrl: String = "",
    cockpitCardOrder: List<CockpitCardId> = CockpitCardId.entries.toList(),
    hiddenCockpitCards: Set<CockpitCardId> = emptySet(),
    updateInfo: UpdateInfo?,
    updateStatus: String?,
    updateProgress: Float?,
    backupStatus: String?,
    testResult: String?,
    testInProgress: Boolean,
    onSaveConfig: (ServiceConfig) -> Unit,
    onSaveExtraInstance: (ServiceConfig) -> Unit = {},
    onRemoveExtraInstance: (ServiceType, String) -> Unit = { _, _ -> },
    onTestConfig: (ServiceConfig) -> Unit,
    onClearTestResult: () -> Unit,
    onSetPollingSeconds: (Int) -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit = {},
    onSetAppLockEnabled: (Boolean) -> Unit = {},
    onSetLocalAlertsEnabled: (Boolean) -> Unit = {},
    onSetAccentTheme: (AccentTheme) -> Unit = {},
    onSetOledPureBlack: (Boolean) -> Unit = {},
    onSetQueueSwipeLeft: (QueueSwipeAction) -> Unit = {},
    onSetQueueSwipeRight: (QueueSwipeAction) -> Unit = {},
    onSetFreeSpacePauseGb: (Int) -> Unit = {},
    onSetFreeSpaceUseAltSpeed: (Boolean) -> Unit = {},
    onSetDefaultJellyfinPackage: (String) -> Unit = {},
    onMoveCockpitCard: (CockpitCardId, Int) -> Unit = { _, _ -> },
    onToggleCockpitCardHidden: (CockpitCardId) -> Unit = {},
    onCheckUpdate: () -> Unit,
    onInstallUpdate: (UpdateInfo) -> Unit,
    onExportConfig: (String?) -> String,
    onExportConfigAsync: (String?, (Result<String>) -> Unit) -> Unit = { pass, cb ->
        cb(runCatching { onExportConfig(pass) })
    },
    onImportConfig: (String, String?) -> Unit,
    onSetBackupStatus: (String?) -> Unit = {},
    onSuppressNextLock: () -> Unit = {},
    onNotifyMessage: (String) -> Unit = {},
    onClearPosterCache: () -> Unit = {},
    onWipeAllData: () -> Unit,
    focusService: ServiceType? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val accent = MaterialTheme.colorScheme.primary

    var activeTabName by rememberSaveable { mutableStateOf(SettingsHubTab.STACK.name) }
    val activeTab = remember(activeTabName) {
        runCatching { SettingsHubTab.valueOf(activeTabName) }.getOrDefault(SettingsHubTab.STACK)
    }

    var searchExpanded by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    var editingService by remember(focusService) { mutableStateOf(focusService) }
    var editingExtraInstance by remember { mutableStateOf<ServiceConfig?>(null) }
    var openSheet by remember { mutableStateOf<AppSubSheet?>(null) }
    var showClipboardSheet by remember { mutableStateOf(false) }
    var showSavedBackupsSheet by remember { mutableStateOf(false) }
    var savedBackups by remember { mutableStateOf<List<SavedBackupFile>>(emptyList()) }
    var showPassphraseDialog by remember { mutableStateOf(false) }
    var confirmWipe by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf("") }

    val jellyfinClientLabel = remember(defaultJellyfinPackage) {
        JellyfinLauncher.resolveLabel(context, defaultJellyfinPackage)
    }

    fun writeBackupToUri(uri: Uri) {
        onExportConfigAsync(backupPassphrase.ifBlank { null }) { result ->
            result.onSuccess { jsonText ->
                runCatching {
                    val out = context.contentResolver.openOutputStream(uri)
                        ?: error("Could not open selected file for writing.")
                    out.use { it.write(jsonText.toByteArray(Charsets.UTF_8)) }
                }.onSuccess {
                    val msg = if (backupPassphrase.isNotBlank()) "Encrypted backup saved." else "Backup saved."
                    onSetBackupStatus(msg)
                    onNotifyMessage(msg)
                }.onFailure { err ->
                    val msg = "Export failed: ${err.message ?: err.javaClass.simpleName}"
                    onSetBackupStatus(msg)
                    onNotifyMessage(msg)
                }
            }.onFailure { err ->
                val msg = "Export failed: ${err.message ?: err.javaClass.simpleName}"
                onSetBackupStatus(msg)
                onNotifyMessage(msg)
            }
        }
    }

    fun readBackupFromUri(uri: Uri) {
        runCatching {
            val input = context.contentResolver.openInputStream(uri)
                ?: error("Could not open selected file.")
            input.use { it.bufferedReader(Charsets.UTF_8).readText() }
        }.onSuccess { raw ->
            onImportConfig(raw, backupPassphrase.ifBlank { null })
        }.onFailure { err ->
            val msg = "Import failed: ${err.message ?: err.javaClass.simpleName}"
            onSetBackupStatus(msg)
            onNotifyMessage(msg)
        }
    }

    // Safe SAF Document Pickers with MIME fallback + MediaStore.Downloads / GetContent fallback
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) writeBackupToUri(uri)
    }

    val exportAnyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) writeBackupToUri(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) readBackupFromUri(uri)
    }

    val importContentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) readBackupFromUri(uri)
    }

    fun saveDirectToDownloads(fileName: String, fallbackReason: String? = null) {
        onExportConfigAsync(backupPassphrase.ifBlank { null }) { result ->
            result.onSuccess { jsonText ->
                BackupFileHelper.saveToDownloads(context, jsonText, fileName)
                    .onSuccess { savedPath ->
                        val prefix = if (backupPassphrase.isNotBlank()) "Encrypted backup saved to " else "Backup saved to "
                        val msg = "$prefix$savedPath"
                        onSetBackupStatus(msg)
                        onNotifyMessage(msg)
                    }
                    .onFailure { err ->
                        val reason = listOfNotNull(fallbackReason, err.message ?: err.javaClass.simpleName).joinToString(" • ")
                        val msg = "Export failed: $reason"
                        onSetBackupStatus(msg)
                        onNotifyMessage(msg)
                    }
            }.onFailure { err ->
                val msg = "Export failed: ${err.message ?: err.javaClass.simpleName}"
                onSetBackupStatus(msg)
                onNotifyMessage(msg)
            }
        }
    }

    fun launchSafeExport() {
        val fileName = BackupFileHelper.suggestedFileName()
        onSuppressNextLock()
        val firstErr = runCatching {
            exportLauncher.launch(fileName)
            null
        }.exceptionOrNull() ?: return
        val secondErr = runCatching {
            exportAnyLauncher.launch(fileName)
            null
        }.exceptionOrNull() ?: return
        // SAF document creator unavailable or blocked on this ROM -> save real .json directly to Downloads/ArrDock/
        saveDirectToDownloads(
            fileName = fileName,
            fallbackReason = secondErr.message ?: firstErr.message ?: secondErr.javaClass.simpleName
        )
    }

    fun launchSafeImport() {
        onSuppressNextLock()
        val firstErr = runCatching {
            importLauncher.launch(arrayOf("application/json", "text/*"))
            null
        }.exceptionOrNull() ?: return
        val secondErr = runCatching {
            importLauncher.launch(arrayOf("*/*"))
            null
        }.exceptionOrNull() ?: return
        val thirdErr = runCatching {
            importContentLauncher.launch("*/*")
            null
        }.exceptionOrNull() ?: return
        // All system pickers failed -> open Saved Backups list from Downloads/ArrDock/ and show real reason
        val found = BackupFileHelper.listSavedBackups(context)
        savedBackups = found
        val realErr = thirdErr.message ?: secondErr.message ?: firstErr.message ?: thirdErr.javaClass.simpleName
        val msg = if (found.isNotEmpty()) {
            "File picker unavailable ($realErr) — select a saved backup from Downloads/ArrDock/."
        } else {
            "Import failed: $realErr (no backups found in Downloads/ArrDock/)"
        }
        onSetBackupStatus(msg)
        onNotifyMessage(msg)
        if (found.isNotEmpty()) {
            showSavedBackupsSheet = true
        }
    }

    val visibleCockpitCount = remember(cockpitCardOrder, hiddenCockpitCards) {
        cockpitCardOrder.count { it == CockpitCardId.HERO || it !in hiddenCockpitCards }
    }
    val q = searchQuery.trim().lowercase()
    fun matchesSearch(vararg terms: String): Boolean =
        q.isBlank() || terms.any { it.lowercase().contains(q) }

    Column(modifier = modifier.fillMaxSize()) {
        // Fixed Header + Sticky Segmented Pill Switcher (Concept B)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ObsidianTokens.ScreenPadding)
                .padding(top = 12.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = ObsidianTokens.TextPrimary
                )
                Surface(
                    onClick = {
                        searchExpanded = !searchExpanded
                        if (!searchExpanded) searchQuery = ""
                    },
                    shape = CircleShape,
                    color = if (searchExpanded) accent.copy(alpha = 0.16f) else ObsidianTokens.CardSurfaceSolid,
                    border = BorderStroke(
                        1.dp,
                        if (searchExpanded) accent.copy(alpha = 0.45f) else ObsidianTokens.CardBorder
                    ),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (searchExpanded) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Search settings",
                            tint = if (searchExpanded) accent else ObsidianTokens.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = searchExpanded) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search services, Jellyfin, backup…", fontSize = 13.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Sticky 3-Tab Segmented Switcher: Stack | App | Vault
            if (q.isBlank()) {
                SegmentedHubBar(
                    activeTab = activeTab,
                    accent = accent,
                    onSelectTab = { activeTabName = it.name }
                )
            }
        }

        Crossfade(
            targetState = if (q.isNotBlank()) "SEARCH" else activeTab.name,
            animationSpec = tween(durationMillis = 180),
            label = "settings_hub_crossfade",
            modifier = Modifier.weight(1f)
        ) { tabKey ->
            val showStack = tabKey == "SEARCH" || tabKey == SettingsHubTab.STACK.name
            val showApp = tabKey == "SEARCH" || tabKey == SettingsHubTab.APP.name
            val showVault = tabKey == "SEARCH" || tabKey == SettingsHubTab.VAULT.name
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = ObsidianTokens.ScreenPadding,
                    end = ObsidianTokens.ScreenPadding,
                    bottom = 24.dp,
                    top = 4.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── STACK TAB ──
                if (showStack) {
                    val configured = ServiceType.entries.filter { type ->
                        val cfg = configs[type] ?: ServiceConfig(type = type)
                        cfg.baseUrl.isNotBlank() || cfg.remoteBaseUrl.isNotBlank()
                    }.filter { matchesSearch(it.label, serviceSubtitle(it)) }

                    val unconfigured = ServiceType.entries.filter { type ->
                        val cfg = configs[type] ?: ServiceConfig(type = type)
                        cfg.baseUrl.isBlank() && cfg.remoteBaseUrl.isBlank()
                    }.filter { matchesSearch(it.label, serviceSubtitle(it)) }

                    if (configured.isNotEmpty()) {
                        item(key = "stack_configured") {
                            SettingsGroupCard {
                                configured.forEachIndexed { idx, type ->
                                    val cfg = configs[type] ?: ServiceConfig(type = type)
                                    val svcHealth = health[type]
                                    val svcColor = serviceAccent(type)
                                    val hostDisplay = formatHostOnly(cfg.baseUrl.ifBlank { cfg.remoteBaseUrl })
                                    val errText = if (svcHealth?.online != true) svcHealth?.error else null

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onClearTestResult()
                                                editingService = type
                                            }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        ServiceIconTile(icon = serviceIcon(type), tint = svcColor)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = type.label,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ObsidianTokens.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = errText ?: hostDisplay,
                                                fontSize = 11.5.sp,
                                                color = if (errText != null) ObsidianTokens.Rose else ObsidianTokens.TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        // Right status pill (matches Concept B mockup: latency pill, or Jellyfin client badge)
                                        val isJellyfinWithPlayer = type == ServiceType.JELLYFIN && defaultJellyfinPackage != JellyfinLauncher.PREF_ASK
                                        when {
                                            isJellyfinWithPlayer -> StatusPillBadge(
                                                text = jellyfinClientLabel,
                                                color = ObsidianTokens.Violet,
                                                showDot = true
                                            )
                                            svcHealth?.loading == true -> StatusPillBadge(
                                                text = "Sync…",
                                                color = ObsidianTokens.TextMuted,
                                                showDot = true
                                            )
                                            svcHealth?.online == true -> StatusPillBadge(
                                                text = svcHealth.latencyMs?.let { "${it}ms" } ?: "Online",
                                                color = ObsidianTokens.Emerald,
                                                showDot = true
                                            )
                                            svcHealth?.error != null -> StatusPillBadge(
                                                text = "Err",
                                                color = ObsidianTokens.Rose,
                                                showDot = true
                                            )
                                            else -> StatusPillBadge(
                                                text = "Saved",
                                                color = ObsidianTokens.TextSecondary,
                                                showDot = false
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = ObsidianTokens.TextMuted,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    if (idx < configured.lastIndex) SettingsDivider()
                                }
                            }
                        }
                    }

                    if (unconfigured.isNotEmpty()) {
                        item(key = "stack_unconfigured") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingsSectionLabel("UNCONFIGURED")
                                SettingsGroupCard {
                                    unconfigured.forEachIndexed { idx, type ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onClearTestResult()
                                                    editingService = type
                                                }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ServiceIconTile(
                                                icon = serviceIcon(type),
                                                tint = ObsidianTokens.TextMuted,
                                                dimmed = true
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = type.label,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ObsidianTokens.TextPrimary,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = serviceSubtitle(type),
                                                    fontSize = 11.5.sp,
                                                    color = ObsidianTokens.TextMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                onClick = {
                                                    onClearTestResult()
                                                    editingService = type
                                                },
                                                shape = RoundedCornerShape(20.dp),
                                                color = accent.copy(alpha = 0.14f),
                                                border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Add,
                                                        contentDescription = null,
                                                        tint = accent,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "Connect",
                                                        fontSize = 11.5.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = accent
                                                    )
                                                }
                                            }
                                        }
                                        if (idx < unconfigured.lastIndex) SettingsDivider()
                                    }
                                }
                            }
                        }
                    }

                    if (matchesSearch("instance", "multi", "anime", "4k", "sonarr", "radarr")) {
                        item(key = "stack_extra_instances") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingsSectionLabel("EXTRA INSTANCES")
                                SettingsGroupCard {
                                    extraInstances.forEachIndexed { idx, inst ->
                                        val svcColor = serviceAccent(inst.type)
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onClearTestResult()
                                                    editingExtraInstance = inst
                                                }
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ServiceIconTile(icon = serviceIcon(inst.type), tint = svcColor)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = inst.effectiveLabel,
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ObsidianTokens.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = formatHostOnly(inst.baseUrl.ifBlank { inst.remoteBaseUrl }).ifBlank { inst.type.label },
                                                    fontSize = 11.5.sp,
                                                    color = ObsidianTokens.TextMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            StatusPillBadge(text = inst.type.label, color = svcColor, showDot = false)
                                            Icon(
                                                imageVector = Icons.Rounded.ChevronRight,
                                                contentDescription = null,
                                                tint = ObsidianTokens.TextMuted,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        SettingsDivider()
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = {
                                                onClearTestResult()
                                                editingExtraInstance = ServiceConfig(
                                                    type = ServiceType.SONARR,
                                                    instanceId = "sonarr_${System.currentTimeMillis() % 100000}",
                                                    displayName = "Sonarr Anime"
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = ObsidianTokens.CyanDim,
                                                contentColor = ObsidianTokens.Cyan
                                            )
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Sonarr", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        FilledTonalButton(
                                            onClick = {
                                                onClearTestResult()
                                                editingExtraInstance = ServiceConfig(
                                                    type = ServiceType.RADARR,
                                                    instanceId = "radarr_${System.currentTimeMillis() % 100000}",
                                                    displayName = "Radarr 4K"
                                                )
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = ObsidianTokens.AmberDim,
                                                contentColor = ObsidianTokens.Amber
                                            )
                                        ) {
                                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Radarr", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // ── APP TAB ──
                if (showApp) {
                    val hasDisplay = matchesSearch("accent", "theme", "color", "oled", "black", "refresh", "interval", "poll", "cockpit", "cards", "layout")
                    if (hasDisplay) {
                        item(key = "app_display") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingsSectionLabel("DISPLAY & LAYOUT")
                                SettingsGroupCard {
                                    var needDiv = false
                                    if (matchesSearch("accent", "theme", "color")) {
                                        SettingsNavRow(
                                            icon = Icons.Rounded.Palette,
                                            tint = Color(accentTheme.colorHex),
                                            title = "Accent Color",
                                            subtitle = "Highlights, active tabs & indicators",
                                            badgeText = accentTheme.label,
                                            badgeColor = Color(accentTheme.colorHex),
                                            onClick = { openSheet = AppSubSheet.ACCENT }
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("oled", "zen", "black", "theme", "dark")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsToggleRow(
                                            icon = Icons.Rounded.DarkMode,
                                            tint = ObsidianTokens.TextSecondary,
                                            title = "Zen / OLED Pure Black",
                                            subtitle = "Use #000000 instead of obsidian #05070C",
                                            checked = oledPureBlack,
                                            onCheckedChange = onSetOledPureBlack
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("refresh", "interval", "poll")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsNavRow(
                                            icon = Icons.Rounded.Speed,
                                            tint = ObsidianTokens.Cyan,
                                            title = "Refresh Interval",
                                            subtitle = "Live telemetry sync cadence",
                                            badgeText = if (pollingSeconds == 0) "Manual" else "${pollingSeconds}s",
                                            badgeColor = ObsidianTokens.Cyan,
                                            onClick = { openSheet = AppSubSheet.REFRESH }
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("cockpit", "cards", "reorder", "layout")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsNavRow(
                                            icon = Icons.Rounded.DashboardCustomize,
                                            tint = ObsidianTokens.Violet,
                                            title = "Customize Cockpit",
                                            subtitle = "Reorder or hide dashboard cards",
                                            badgeText = "$visibleCockpitCount visible",
                                            badgeColor = ObsidianTokens.Violet,
                                            onClick = { openSheet = AppSubSheet.COCKPIT }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val hasMedia = matchesSearch("jellyfin", "player", "client", "notjustfin", "afinity", "queue", "swipe", "disk", "free space", "guard", "throttle")
                    if (hasMedia) {
                        item(key = "app_media") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingsSectionLabel("MEDIA & QUEUE")
                                SettingsGroupCard {
                                    var needDiv = false
                                    if (matchesSearch("jellyfin", "player", "client", "notjustfin", "afinity", "link")) {
                                        SettingsNavRow(
                                            icon = Icons.Rounded.PlayCircle,
                                            tint = ObsidianTokens.Violet,
                                            title = "Jellyfin Player",
                                            subtitle = "Default app for movie & show links",
                                            badgeText = jellyfinClientLabel,
                                            badgeColor = ObsidianTokens.Violet,
                                            onClick = { openSheet = AppSubSheet.JELLYFIN_CLIENT }
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("queue", "swipe", "torrent")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsNavRow(
                                            icon = Icons.Rounded.Swipe,
                                            tint = ObsidianTokens.Cyan,
                                            title = "Queue Swipe Actions",
                                            subtitle = "→ ${queueSwipeRight.label}  •  ← ${queueSwipeLeft.label}",
                                            onClick = { openSheet = AppSubSheet.SWIPES }
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("disk", "free space", "guard", "throttle", "pause")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsNavRow(
                                            icon = Icons.Rounded.Storage,
                                            tint = ObsidianTokens.Amber,
                                            title = "Free-Space Guard",
                                            subtitle = if (freeSpacePauseGb == 0) {
                                                "Auto-throttle when disk runs low"
                                            } else {
                                                if (freeSpaceUseAltSpeed) "Triggers Alt-Speed" else "Pauses all torrents"
                                            },
                                            badgeText = if (freeSpacePauseGb == 0) "Off" else "$freeSpacePauseGb GB",
                                            badgeColor = if (freeSpacePauseGb == 0) ObsidianTokens.TextMuted else ObsidianTokens.Amber,
                                            onClick = { openSheet = AppSubSheet.FREE_SPACE }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (matchesSearch("alert", "notification", "notify", "disk", "offline")) {
                        item(key = "app_alerts") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingsSectionLabel("NOTIFICATIONS")
                                SettingsGroupCard {
                                    SettingsToggleRow(
                                        icon = Icons.Rounded.Notifications,
                                        tint = ObsidianTokens.Emerald,
                                        title = "Local Stack Alerts",
                                        subtitle = "Notify on low disk, stalls & offline services",
                                        checked = localAlertsEnabled,
                                        onCheckedChange = onSetLocalAlertsEnabled
                                    )
                                }
                            }
                        }
                    }
                }

                // ── VAULT TAB ──
                if (showVault) {
                    val hasBackup = matchesSearch("backup", "export", "import", "json", "copy", "paste", "key", "passphrase", "cache", "poster")
                    if (hasBackup) {
                        item(key = "vault_backup") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingsSectionLabel("BACKUP & STORAGE")
                                SettingsGroupCard {
                                    var needDiv = false
                                    if (matchesSearch("export", "backup", "json")) {
                                        SettingsNavRow(
                                            icon = Icons.Rounded.FileUpload,
                                            tint = ObsidianTokens.Cyan,
                                            title = "Export Backup",
                                            subtitle = "Save local JSON file to device",
                                            onClick = { launchSafeExport() }
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("import", "backup", "restore", "json")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsNavRow(
                                            icon = Icons.Rounded.FileDownload,
                                            tint = ObsidianTokens.Emerald,
                                            title = "Import Backup",
                                            subtitle = "Restore services from JSON file",
                                            onClick = { launchSafeImport() }
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("saved", "downloads", "restore", "backup", "json", "folder")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsNavRow(
                                            icon = Icons.Rounded.FolderOpen,
                                            tint = ObsidianTokens.Violet,
                                            title = "Saved Backups",
                                            subtitle = "Restore from Downloads/ArrDock/",
                                            onClick = {
                                                savedBackups = BackupFileHelper.listSavedBackups(context)
                                                showSavedBackupsSheet = true
                                            }
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("copy", "paste", "clipboard", "backup", "json")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsNavRow(
                                            icon = Icons.Rounded.ContentCopy,
                                            tint = ObsidianTokens.TextSecondary,
                                            title = "Copy / Paste JSON",
                                            subtitle = "Works without a system file picker",
                                            onClick = { showClipboardSheet = true }
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("key", "passphrase", "encrypt", "backup")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsNavRow(
                                            icon = Icons.Rounded.Key,
                                            tint = if (backupPassphrase.isNotBlank()) ObsidianTokens.Emerald else ObsidianTokens.Amber,
                                            title = "Backup Passphrase",
                                            subtitle = "Optional AES-256-GCM encryption",
                                            badgeText = if (backupPassphrase.isNotBlank()) "Locked" else "Off",
                                            badgeColor = if (backupPassphrase.isNotBlank()) ObsidianTokens.Emerald else ObsidianTokens.TextMuted,
                                            onClick = { showPassphraseDialog = true }
                                        )
                                        needDiv = true
                                    }
                                    if (matchesSearch("poster", "cache", "clear", "storage")) {
                                        if (needDiv) SettingsDivider()
                                        SettingsNavRow(
                                            icon = Icons.Rounded.DeleteSweep,
                                            tint = ObsidianTokens.TextSecondary,
                                            title = "Clear Poster Cache",
                                            subtitle = "Re-fetch artwork on next Library view",
                                            onClick = onClearPosterCache
                                        )
                                    }
                                }
                                if (!backupStatus.isNullOrBlank()) {
                                    val isError = backupStatus.contains("failed", ignoreCase = true) ||
                                        backupStatus.contains("no file picker", ignoreCase = true)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isError) ObsidianTokens.RoseDim else ObsidianTokens.EmeraldDim,
                                        border = BorderStroke(
                                            1.dp,
                                            (if (isError) ObsidianTokens.Rose else ObsidianTokens.Emerald).copy(alpha = 0.35f)
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = backupStatus,
                                            fontSize = 11.5.sp,
                                            color = if (isError) ObsidianTokens.Rose else ObsidianTokens.Emerald,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (matchesSearch("security", "lock", "biometric", "fingerprint", "pin")) {
                        item(key = "vault_security") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingsSectionLabel("SECURITY")
                                SettingsGroupCard {
                                    SettingsToggleRow(
                                        icon = Icons.Rounded.Fingerprint,
                                        tint = ObsidianTokens.Cyan,
                                        title = "Biometric / Device Lock",
                                        subtitle = "Require fingerprint, face, or PIN on open",
                                        checked = appLockEnabled,
                                        onCheckedChange = onSetAppLockEnabled
                                    )
                                }
                            }
                        }
                    }

                    if (matchesSearch("update", "version", "github", "fdroid", "about", "license", "privacy")) {
                        item(key = "vault_updates") {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                SettingsSectionLabel("UPDATES & ABOUT")
                                SettingsGroupCard {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            ServiceIconTile(icon = Icons.Rounded.SystemUpdate, tint = ObsidianTokens.Emerald)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "ArrDock v${BuildConfig.VERSION_NAME}",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ObsidianTokens.TextPrimary
                                                )
                                                Text(
                                                    text = if (BuildConfig.SELF_UPDATE_ENABLED) "GitHub Releases build" else "F-Droid build",
                                                    fontSize = 11.5.sp,
                                                    color = ObsidianTokens.TextMuted
                                                )
                                            }
                                            StatusPillBadge(
                                                text = if (BuildConfig.SELF_UPDATE_ENABLED) "GitHub" else "F-Droid",
                                                color = ObsidianTokens.Emerald,
                                                showDot = false
                                            )
                                        }
                                        if (!updateStatus.isNullOrBlank()) {
                                            Text(updateStatus, fontSize = 11.5.sp, color = ObsidianTokens.Cyan)
                                        }
                                        if (updateInfo != null && updateInfo.isNewer && updateInfo.releaseNotes.isNotBlank()) {
                                            Text(
                                                text = updateInfo.releaseNotes.trim(),
                                                fontSize = 11.sp,
                                                color = ObsidianTokens.TextSecondary,
                                                maxLines = 5,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (updateProgress != null) {
                                            BentoProgressBar(progress = updateProgress, color = ObsidianTokens.Emerald)
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            FilledTonalButton(
                                                onClick = onCheckUpdate,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = ButtonDefaults.filledTonalButtonColors(
                                                    containerColor = ObsidianTokens.EmeraldDim,
                                                    contentColor = ObsidianTokens.Emerald
                                                )
                                            ) {
                                                Text("Check updates", fontSize = 12.sp)
                                            }
                                            if (updateInfo != null && updateInfo.isNewer) {
                                                FilledTonalButton(
                                                    onClick = {
                                                        if (BuildConfig.SELF_UPDATE_ENABLED && updateInfo.apkDownloadUrl != null) {
                                                            onInstallUpdate(updateInfo)
                                                        } else {
                                                            runCatching {
                                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateInfo.htmlUrl)))
                                                            }
                                                        }
                                                    },
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = ButtonDefaults.filledTonalButtonColors(
                                                        containerColor = ObsidianTokens.CyanDim,
                                                        contentColor = ObsidianTokens.Cyan
                                                    )
                                                ) {
                                                    Text(
                                                        if (BuildConfig.SELF_UPDATE_ENABLED && updateInfo.apkDownloadUrl != null) {
                                                            "Install ${updateInfo.tagName}"
                                                        } else {
                                                            "Open Release"
                                                        },
                                                        fontSize = 12.sp
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    SettingsDivider()
                                    SettingsToggleRow(
                                        icon = Icons.Rounded.Download,
                                        tint = ObsidianTokens.TextSecondary,
                                        title = "Check updates on launch",
                                        subtitle = "Optional release check when app opens",
                                        checked = autoCheckUpdates,
                                        onCheckedChange = onSetAutoCheckUpdates
                                    )
                                    SettingsDivider()
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        ServiceIconTile(icon = Icons.Rounded.Info, tint = ObsidianTokens.TextMuted, dimmed = true)
                                        Text(
                                            text = "MIT License • Local EncryptedSharedPreferences • Zero telemetry or cloud sync.",
                                            fontSize = 11.5.sp,
                                            color = ObsidianTokens.TextSecondary,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (matchesSearch("wipe", "delete", "reset", "credentials", "danger")) {
                        item(key = "vault_danger") {
                            Surface(
                                onClick = { confirmWipe = true },
                                shape = RoundedCornerShape(18.dp),
                                color = ObsidianTokens.RoseDim.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, ObsidianTokens.Rose.copy(alpha = 0.35f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    ServiceIconTile(icon = Icons.Rounded.DeleteForever, tint = ObsidianTokens.Rose)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Wipe All Local Credentials",
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ObsidianTokens.Rose
                                        )
                                        Text(
                                            text = "Remove saved URLs, API keys & vault prefs",
                                            fontSize = 11.5.sp,
                                            color = ObsidianTokens.TextSecondary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = ObsidianTokens.Rose.copy(alpha = 0.7f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ── FOCUSED BOTTOM SHEETS ──
    editingService?.let { type ->
        val existing = configs[type] ?: ServiceConfig(type = type)
        ServiceConfigSheet(
            initial = existing,
            testResult = testResult,
            testInProgress = testInProgress,
            onTest = onTestConfig,
            onDismiss = {
                onClearTestResult()
                editingService = null
            },
            onSave = {
                onClearTestResult()
                onSaveConfig(it)
                editingService = null
            }
        )
    }

    editingExtraInstance?.let { inst ->
        val isExisting = extraInstances.any { it.type == inst.type && it.instanceId == inst.instanceId }
        ServiceConfigSheet(
            initial = inst,
            isExtraInstance = true,
            testResult = testResult,
            testInProgress = testInProgress,
            onTest = onTestConfig,
            onDelete = if (isExisting) {
                {
                    onClearTestResult()
                    onRemoveExtraInstance(inst.type, inst.instanceId)
                    editingExtraInstance = null
                }
            } else null,
            onDismiss = {
                onClearTestResult()
                editingExtraInstance = null
            },
            onSave = {
                onClearTestResult()
                onSaveExtraInstance(it)
                editingExtraInstance = null
            }
        )
    }

    when (openSheet) {
        AppSubSheet.ACCENT -> ModalBottomSheet(
            onDismissRequest = { openSheet = null },
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("APPEARANCE", style = MaterialTheme.typography.labelSmall, color = accent)
                Text("Accent Color", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                AccentTheme.entries.forEach { theme ->
                    val swatch = Color(theme.colorHex)
                    val selected = accentTheme == theme
                    Surface(
                        onClick = {
                            onSetAccentTheme(theme)
                            openSheet = null
                        },
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) swatch.copy(alpha = 0.14f) else ObsidianTokens.Surface,
                        border = BorderStroke(1.dp, if (selected) swatch.copy(alpha = 0.45f) else ObsidianTokens.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                            )
                            Text(
                                text = theme.label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = ObsidianTokens.TextPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = swatch, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }

        AppSubSheet.REFRESH -> ModalBottomSheet(
            onDismissRequest = { openSheet = null },
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("TELEMETRY", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Text("Refresh Interval", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(0 to "Manual only", 3 to "3 seconds", 5 to "5 seconds", 10 to "10 seconds").forEach { (sec, label) ->
                        FilterChip(
                            selected = pollingSeconds == sec,
                            onClick = {
                                onSetPollingSeconds(sec)
                                openSheet = null
                            },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.CyanDim,
                                selectedLabelColor = ObsidianTokens.Cyan,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        AppSubSheet.COCKPIT -> ModalBottomSheet(
            onDismissRequest = { openSheet = null },
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("LAYOUT", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Violet)
                Text("Customize Cockpit", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                Spacer(Modifier.height(4.dp))
                val cards = cockpitCardOrder.filterNot { it == CockpitCardId.HERO }
                cards.forEachIndexed { idx, card ->
                    val visible = card !in hiddenCockpitCards
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = ObsidianTokens.Surface,
                        border = BorderStroke(1.dp, ObsidianTokens.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = card.label,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = if (visible) ObsidianTokens.TextPrimary else ObsidianTokens.TextMuted,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { onMoveCockpitCard(card, -1) },
                                enabled = idx > 0
                            ) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = "Move up",
                                    tint = if (idx > 0) ObsidianTokens.Cyan else ObsidianTokens.TextMuted.copy(alpha = 0.4f)
                                )
                            }
                            IconButton(
                                onClick = { onMoveCockpitCard(card, 1) },
                                enabled = idx < cards.lastIndex
                            ) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Move down",
                                    tint = if (idx < cards.lastIndex) ObsidianTokens.Cyan else ObsidianTokens.TextMuted.copy(alpha = 0.4f)
                                )
                            }
                            Switch(checked = visible, onCheckedChange = { onToggleCockpitCardHidden(card) })
                        }
                    }
                }
            }
        }

        AppSubSheet.SWIPES -> ModalBottomSheet(
            onDismissRequest = { openSheet = null },
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("QUEUE GESTURES", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Text("Queue Swipe Actions", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                Text("Swipe Right →", style = MaterialTheme.typography.labelMedium, color = ObsidianTokens.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QueueSwipeAction.entries.forEach { action ->
                        FilterChip(
                            selected = queueSwipeRight == action,
                            onClick = { onSetQueueSwipeRight(action) },
                            label = { Text(action.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.CyanDim,
                                selectedLabelColor = ObsidianTokens.Cyan,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
                Text("← Swipe Left", style = MaterialTheme.typography.labelMedium, color = ObsidianTokens.TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QueueSwipeAction.entries.forEach { action ->
                        FilterChip(
                            selected = queueSwipeLeft == action,
                            onClick = { onSetQueueSwipeLeft(action) },
                            label = { Text(action.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.RoseDim,
                                selectedLabelColor = ObsidianTokens.Rose,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        AppSubSheet.FREE_SPACE -> ModalBottomSheet(
            onDismissRequest = { openSheet = null },
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("AUTOMATION", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Amber)
                Text("Free-Space Guard", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                Text(
                    "Auto-throttle or pause qBittorrent when any disk drops below the threshold (checked via WorkManager every 15 min).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 5, 10, 25, 50, 100).forEach { gb ->
                        FilterChip(
                            selected = freeSpacePauseGb == gb,
                            onClick = { onSetFreeSpacePauseGb(gb) },
                            label = { Text(if (gb == 0) "Off" else "$gb GB", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.AmberDim,
                                selectedLabelColor = ObsidianTokens.Amber,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
                if (freeSpacePauseGb > 0) {
                    Text("Action when triggered", style = MaterialTheme.typography.labelMedium, color = ObsidianTokens.TextSecondary)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = freeSpaceUseAltSpeed,
                            onClick = { onSetFreeSpaceUseAltSpeed(true) },
                            label = { Text("Enable Alt-Speed", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.AmberDim,
                                selectedLabelColor = ObsidianTokens.Amber,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                        FilterChip(
                            selected = !freeSpaceUseAltSpeed,
                            onClick = { onSetFreeSpaceUseAltSpeed(false) },
                            label = { Text("Pause All", fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.RoseDim,
                                selectedLabelColor = ObsidianTokens.Rose,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        AppSubSheet.JELLYFIN_CLIENT -> JellyfinClientPickerSheet(
            title = "Default Jellyfin Player",
            subtitle = "Choose which app opens Jellyfin movie and show links.",
            currentDefault = defaultJellyfinPackage,
            sampleUrl = jellyfinBaseUrl.takeIf { it.isNotBlank() },
            showAskOption = true,
            defaultRemember = true,
            onSelect = { pkg, _ ->
                onSetDefaultJellyfinPackage(pkg)
                openSheet = null
            },
            onDismiss = { openSheet = null }
        )

        null -> Unit
    }

    if (showSavedBackupsSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSavedBackupsSheet = false },
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("DOWNLOADS / ARRDOCK", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Violet)
                Text("Saved Backups", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                if (savedBackups.isEmpty()) {
                    Text(
                        "No .json backup files found in Downloads/ArrDock/ yet. Tap below to save a file-based backup directly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextSecondary
                    )
                    FilledTonalButton(
                        onClick = {
                            saveDirectToDownloads(BackupFileHelper.suggestedFileName())
                            showSavedBackupsSheet = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.CyanDim,
                            contentColor = ObsidianTokens.Cyan
                        )
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save Backup to Downloads/ArrDock/", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        savedBackups.forEach { item ->
                            Surface(
                                onClick = {
                                    BackupFileHelper.readBackup(context, item)
                                        .onSuccess { raw ->
                                            onImportConfig(raw, backupPassphrase.ifBlank { null })
                                            showSavedBackupsSheet = false
                                        }
                                        .onFailure { err ->
                                            val msg = "Import failed: ${err.message ?: err.javaClass.simpleName}"
                                            onSetBackupStatus(msg)
                                            onNotifyMessage(msg)
                                        }
                                },
                                shape = RoundedCornerShape(12.dp),
                                color = ObsidianTokens.Surface,
                                border = BorderStroke(1.dp, ObsidianTokens.CardBorder),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FileDownload,
                                        contentDescription = null,
                                        tint = ObsidianTokens.Emerald,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ObsidianTokens.TextPrimary,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${Formatters.bytes(item.sizeBytes)} • Tap to restore",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.TextMuted
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Rounded.ChevronRight,
                                        contentDescription = null,
                                        tint = ObsidianTokens.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            saveDirectToDownloads(BackupFileHelper.suggestedFileName())
                            showSavedBackupsSheet = false
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.CyanDim,
                            contentColor = ObsidianTokens.Cyan
                        )
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save New Backup Here", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showClipboardSheet) {
        var pasteText by remember { mutableStateOf("") }
        ModalBottomSheet(
            onDismissRequest = { showClipboardSheet = false },
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("FALLBACK BACKUP", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Text("Copy / Paste JSON", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                Text(
                    "Use this anytime your device's file picker isn't available or crashes. Uses the optional Backup Passphrase if set.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
                FilledTonalButton(
                    onClick = {
                        onExportConfigAsync(backupPassphrase.ifBlank { null }) { res ->
                            res.onSuccess { jsonText ->
                                clipboard.setText(AnnotatedString(jsonText))
                                val msg = if (backupPassphrase.isNotBlank()) "Encrypted backup copied to clipboard." else "Backup JSON copied to clipboard."
                                onSetBackupStatus(msg)
                                onNotifyMessage(msg)
                            }.onFailure { err ->
                                onNotifyMessage("Copy failed: ${err.message ?: "Error"}")
                            }
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = ObsidianTokens.CyanDim,
                        contentColor = ObsidianTokens.Cyan
                    )
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy Backup JSON to Clipboard", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = ObsidianTokens.CardBorder.copy(alpha = 0.6f))
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = { pasteText = it },
                    label = { Text("Paste Backup JSON") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            val clip = clipboard.getText()?.text.orEmpty()
                            if (clip.isNotBlank()) pasteText = clip
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.Surface,
                            contentColor = ObsidianTokens.TextSecondary
                        )
                    ) {
                        Text("Paste Clipboard", fontSize = 12.sp)
                    }
                    FilledTonalButton(
                        onClick = {
                            onImportConfig(pasteText.trim(), backupPassphrase.ifBlank { null })
                            showClipboardSheet = false
                        },
                        enabled = pasteText.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.EmeraldDim,
                            contentColor = ObsidianTokens.Emerald
                        )
                    ) {
                        Text("Restore Backup", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    if (showPassphraseDialog) {
        AlertDialog(
            onDismissRequest = { showPassphraseDialog = false },
            containerColor = ObsidianTokens.CardSurfaceSolid,
            title = { Text("Backup Passphrase", color = ObsidianTokens.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Optional AES-256-GCM passphrase used when exporting or importing backups. Leave empty for plain JSON.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextSecondary
                    )
                    OutlinedTextField(
                        value = backupPassphrase,
                        onValueChange = { backupPassphrase = it },
                        label = { Text("Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPassphraseDialog = false }) {
                    Text("Done", color = ObsidianTokens.Cyan, fontWeight = FontWeight.SemiBold)
                }
            }
        )
    }

    if (confirmWipe) {
        AlertDialog(
            onDismissRequest = { confirmWipe = false },
            containerColor = ObsidianTokens.CardSurfaceSolid,
            title = { Text("Wipe local vault?", color = ObsidianTokens.TextPrimary) },
            text = {
                Text(
                    "All saved URLs, API keys, and passwords will be permanently deleted from this device.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onWipeAllData()
                    confirmWipe = false
                }) {
                    Text("Wipe", color = ObsidianTokens.Rose)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmWipe = false }) {
                    Text("Cancel", color = ObsidianTokens.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SegmentedHubBar(
    activeTab: SettingsHubTab,
    accent: Color,
    onSelectTab: (SettingsHubTab) -> Unit
) {
    val isPureBlack = LocalOledPureBlack.current
    val trackColor = if (isPureBlack) Color(0xFF0A0D14) else ObsidianTokens.Surface
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = trackColor,
        border = BorderStroke(1.dp, ObsidianTokens.CardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SettingsHubTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val pillShape = RoundedCornerShape(14.dp)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(pillShape)
                        .then(
                            if (selected) {
                                Modifier
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                ObsidianTokens.CardSurfaceElevated,
                                                ObsidianTokens.CardSurfaceSolid
                                            )
                                        )
                                    )
                                    .border(BorderStroke(1.dp, ObsidianTokens.CardBorderHighlight), pillShape)
                            } else {
                                Modifier
                            }
                        )
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (selected) {
                            StatusDot(color = accent, size = 6.dp, glow = true)
                        }
                        Text(
                            text = tab.label,
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (selected) ObsidianTokens.TextPrimary else ObsidianTokens.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = ObsidianTokens.TextMuted,
        modifier = Modifier.padding(start = 6.dp)
    )
}

@Composable
private fun SettingsGroupCard(
    content: @Composable ColumnScope.() -> Unit
) {
    val isPureBlack = LocalOledPureBlack.current
    val shape = RoundedCornerShape(20.dp)
    val bgBrush = Brush.verticalGradient(
        colors = listOf(
            if (isPureBlack) Color(0xFF0A0D13) else ObsidianTokens.CardSurfaceElevated.copy(alpha = 0.90f),
            if (isPureBlack) Color(0xFF05070A) else ObsidianTokens.CardSurface
        )
    )
    val borderBrush = Brush.verticalGradient(
        colors = listOf(ObsidianTokens.TopEdgeSheen, ObsidianTokens.CardBorder, ObsidianTokens.CardBorder.copy(alpha = 0.65f))
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(1.dp, borderBrush), shape),
        content = content
    )
}

@Composable
private fun SettingsDivider() {
    HorizontalDivider(
        color = ObsidianTokens.CardBorder.copy(alpha = 0.65f),
        thickness = 0.75.dp,
        modifier = Modifier.padding(start = 64.dp, end = 14.dp)
    )
}

@Composable
private fun ServiceIconTile(
    icon: ImageVector,
    tint: Color,
    dimmed: Boolean = false
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (dimmed) ObsidianTokens.CardSurfaceSolid else tint.copy(alpha = 0.14f))
            .border(
                BorderStroke(1.dp, if (dimmed) ObsidianTokens.CardBorder else tint.copy(alpha = 0.28f)),
                RoundedCornerShape(11.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun StatusPillBadge(
    text: String,
    color: Color,
    showDot: Boolean
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (showDot) StatusDot(color = color, size = 5.dp, glow = true)
            Text(
                text = text,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsNavRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    badgeColor: Color = ObsidianTokens.Cyan,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ServiceIconTile(icon = icon, tint = tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = ObsidianTokens.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = ObsidianTokens.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (!badgeText.isNullOrBlank()) {
            StatusPillBadge(text = badgeText, color = badgeColor, showDot = false)
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = ObsidianTokens.TextMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    tint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ServiceIconTile(icon = icon, tint = tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = ObsidianTokens.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                fontSize = 11.5.sp,
                color = ObsidianTokens.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ServiceConfigSheet(
    initial: ServiceConfig,
    isExtraInstance: Boolean = false,
    testResult: String?,
    testInProgress: Boolean,
    onTest: (ServiceConfig) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (ServiceConfig) -> Unit
) {
    var displayName by remember { mutableStateOf(initial.displayName) }
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var remoteBaseUrl by remember { mutableStateOf(initial.remoteBaseUrl) }
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var username by remember { mutableStateOf(initial.username) }
    var password by remember { mutableStateOf(initial.password) }
    var allowSelfSigned by remember { mutableStateOf(initial.allowSelfSignedTls) }

    fun currentDraft() = initial.copy(
        displayName = displayName.trim(),
        baseUrl = baseUrl.trim(),
        remoteBaseUrl = remoteBaseUrl.trim(),
        apiKey = apiKey.trim(),
        username = username.trim(),
        password = password,
        allowSelfSignedTls = allowSelfSigned,
        enabled = true
    )

    val svcColor = serviceAccent(initial.type)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ObsidianTokens.CardSurfaceSolid
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ServiceIconTile(icon = serviceIcon(initial.type), tint = svcColor)
                Column {
                    Text(
                        if (isExtraInstance) "EXTRA INSTANCE" else "CONFIGURE SERVICE",
                        style = MaterialTheme.typography.labelSmall,
                        color = svcColor
                    )
                    Text(
                        if (isExtraInstance && displayName.isNotBlank()) displayName else initial.type.label,
                        style = MaterialTheme.typography.headlineSmall,
                        color = ObsidianTokens.TextPrimary
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            if (isExtraInstance) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name (e.g. Sonarr Anime, Radarr 4K)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Local URL (e.g. http://192.168.1.10:${initial.type.defaultPort})") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = remoteBaseUrl,
                onValueChange = { remoteBaseUrl = it },
                label = { Text("Remote / Fallback URL (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (initial.type == ServiceType.QBITTORRENT || initial.type == ServiceType.TRANSMISSION) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text("Username") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Allow self-signed TLS (LAN)",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
                Switch(checked = allowSelfSigned, onCheckedChange = { allowSelfSigned = it })
            }
            if (!testResult.isNullOrBlank()) {
                val isOk = testResult.startsWith("Online")
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isOk) ObsidianTokens.EmeraldDim else ObsidianTokens.RoseDim,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = testResult,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOk) ObsidianTokens.Emerald else ObsidianTokens.Rose,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = { onTest(currentDraft()) },
                    enabled = !testInProgress && baseUrl.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = ObsidianTokens.EmeraldDim,
                        contentColor = ObsidianTokens.Emerald
                    )
                ) {
                    Text(if (testInProgress) "Testing…" else "Test", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                FilledTonalButton(
                    onClick = { onSave(currentDraft()) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = ObsidianTokens.CyanDim,
                        contentColor = ObsidianTokens.Cyan
                    )
                ) {
                    Text("Save", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            if (onDelete != null) {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Remove Instance", color = ObsidianTokens.Rose, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun serviceIcon(type: ServiceType): ImageVector = when (type) {
    ServiceType.SONARR -> Icons.Rounded.Tv
    ServiceType.RADARR -> Icons.Rounded.Movie
    ServiceType.QBITTORRENT -> Icons.Rounded.Download
    ServiceType.JELLYFIN -> Icons.Rounded.PlayCircle
    ServiceType.PROWLARR -> Icons.Rounded.ManageSearch
    ServiceType.JELLYSEERR -> Icons.Rounded.AutoAwesome
    ServiceType.BAZARR -> Icons.Rounded.Subtitles
    ServiceType.SABNZBD -> Icons.Rounded.Download
    ServiceType.TRANSMISSION -> Icons.Rounded.Download
    ServiceType.ROMARR -> Icons.Rounded.Storage
    ServiceType.LIDARR -> Icons.Rounded.PlayCircle
    ServiceType.READARR -> Icons.Rounded.Info
}

private fun serviceAccent(type: ServiceType): Color = when (type) {
    ServiceType.SONARR -> ObsidianTokens.Cyan
    ServiceType.RADARR -> ObsidianTokens.Amber
    ServiceType.QBITTORRENT -> ObsidianTokens.CyanBright
    ServiceType.JELLYFIN -> ObsidianTokens.Violet
    ServiceType.PROWLARR -> ObsidianTokens.Emerald
    ServiceType.JELLYSEERR -> ObsidianTokens.Violet
    ServiceType.BAZARR -> ObsidianTokens.Amber
    ServiceType.SABNZBD -> ObsidianTokens.Amber
    ServiceType.TRANSMISSION -> ObsidianTokens.Rose
    ServiceType.ROMARR -> ObsidianTokens.Emerald
    ServiceType.LIDARR -> ObsidianTokens.Emerald
    ServiceType.READARR -> ObsidianTokens.Cyan
}

private fun serviceSubtitle(type: ServiceType): String = when (type) {
    ServiceType.SONARR -> "TV series automation"
    ServiceType.RADARR -> "Movie automation"
    ServiceType.QBITTORRENT -> "Download client"
    ServiceType.JELLYFIN -> "Media server & streaming"
    ServiceType.PROWLARR -> "Indexer manager"
    ServiceType.JELLYSEERR -> "Request manager (Jellyseerr / Overseerr)"
    ServiceType.BAZARR -> "Subtitle manager"
    ServiceType.SABNZBD -> "Usenet download client"
    ServiceType.TRANSMISSION -> "BitTorrent download client"
    ServiceType.ROMARR -> "Retro game manager (Beta)"
    ServiceType.LIDARR -> "Music automation"
    ServiceType.READARR -> "Book automation"
}

private fun formatHostOnly(raw: String): String =
    raw.trim()
        .removePrefix("http://")
        .removePrefix("https://")
        .trimEnd('/')
