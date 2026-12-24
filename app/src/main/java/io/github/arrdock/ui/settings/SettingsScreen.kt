package io.github.arrdock.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.BuildConfig
import io.github.arrdock.core.design.BentoCard
import io.github.arrdock.core.design.BentoProgressBar
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.model.AccentTheme
import io.github.arrdock.core.model.CockpitCardId
import io.github.arrdock.core.model.QueueSwipeAction
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.update.UpdateInfo

@Composable
fun SettingsScreen(
    configs: Map<ServiceType, ServiceConfig>,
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
    cockpitCardOrder: List<CockpitCardId> = CockpitCardId.entries.toList(),
    hiddenCockpitCards: Set<CockpitCardId> = emptySet(),
    updateInfo: UpdateInfo?,
    updateStatus: String?,
    updateProgress: Float?,
    backupStatus: String?,
    testResult: String?,
    testInProgress: Boolean,
    onSaveConfig: (ServiceConfig) -> Unit,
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
    onMoveCockpitCard: (CockpitCardId, Int) -> Unit = { _, _ -> },
    onToggleCockpitCardHidden: (CockpitCardId) -> Unit = {},
    onCheckUpdate: () -> Unit,
    onInstallUpdate: (UpdateInfo) -> Unit,
    onExportConfig: (String?) -> String,
    onImportConfig: (String, String?) -> Unit,
    onClearPosterCache: () -> Unit = {},
    onWipeAllData: () -> Unit,
    focusService: ServiceType? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingService by remember(focusService) { mutableStateOf(focusService) }
    var confirmWipe by remember { mutableStateOf(false) }
    var backupPassphrase by remember { mutableStateOf("") }
    var showPassphraseDialog by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(onExportConfig(backupPassphrase.ifBlank { null }).toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    onImportConfig(input.bufferedReader().readText(), backupPassphrase.ifBlank { null })
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(ObsidianTokens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(ObsidianTokens.GridGap)
    ) {
        item {
            Text("Settings & Vault", style = MaterialTheme.typography.headlineSmall)
            Text(
                text = "Local-only EncryptedSharedPreferences • Zero telemetry",
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianTokens.TextMuted
            )
        }

        // Service Connections
        item {
            BentoCard {
                Text("SERVICES", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Spacer(Modifier.height(10.dp))
                ServiceType.entries.forEachIndexed { idx, type ->
                    val cfg = configs[type] ?: ServiceConfig(type = type)
                    val svcHealth = health[type]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.titleSmall,
                                color = ObsidianTokens.TextPrimary
                            )
                            Text(
                                text = if (cfg.baseUrl.isNotBlank()) cfg.baseUrl else "Not configured",
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    !cfg.isConfigured -> ObsidianTokens.TextMuted
                                    svcHealth?.online == true -> ObsidianTokens.Emerald
                                    svcHealth?.error != null -> ObsidianTokens.Rose
                                    else -> ObsidianTokens.TextSecondary
                                }
                            )
                            if (cfg.isConfigured && svcHealth?.online != true && !svcHealth?.error.isNullOrBlank()) {
                                Text(
                                    text = svcHealth?.error.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianTokens.Rose
                                )
                            }
                        }
                        FilledTonalButton(
                            onClick = {
                                onClearTestResult()
                                editingService = type
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = ObsidianTokens.CyanDim,
                                contentColor = ObsidianTokens.Cyan
                            )
                        ) {
                            Text(if (cfg.baseUrl.isNotBlank()) "Edit" else "Setup", fontSize = 12.sp)
                        }
                    }
                    if (idx < ServiceType.entries.lastIndex) Spacer(Modifier.height(10.dp))
                }
            }
        }

        // Polling Interval
        item {
            BentoCard {
                Text("REFRESH INTERVAL", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(0 to "Manual", 3 to "3s", 5 to "5s", 10 to "10s").forEach { (sec, label) ->
                        FilterChip(
                            selected = pollingSeconds == sec,
                            onClick = { onSetPollingSeconds(sec) },
                            label = { Text(label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.CyanDim,
                                selectedLabelColor = ObsidianTokens.Cyan,
                                containerColor = ObsidianTokens.CardSurfaceSolid,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        // Accent Theme & Local Alerts
        item {
            BentoCard {
                Text("APPEARANCE & ALERTS", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AccentTheme.entries.forEach { theme ->
                        val color = androidx.compose.ui.graphics.Color(theme.colorHex)
                        FilterChip(
                            selected = accentTheme == theme,
                            onClick = { onSetAccentTheme(theme) },
                            label = { Text(theme.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = color.copy(alpha = 0.2f),
                                selectedLabelColor = color,
                                containerColor = ObsidianTokens.CardSurfaceSolid,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Zen / OLED Pure Black", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary)
                        Text("Switch canvas from obsidian #05070C to true #000000", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                    }
                    Switch(checked = oledPureBlack, onCheckedChange = onSetOledPureBlack)
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Local Stack Alerts", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary)
                        Text("Notify on low disk, stalled downloads & offline services", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                    }
                    Switch(checked = localAlertsEnabled, onCheckedChange = onSetLocalAlertsEnabled)
                }
            }
        }

        // Queue Swipe Actions
        item {
            BentoCard {
                Text("QUEUE SWIPE ACTIONS", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Spacer(Modifier.height(8.dp))
                Text("Swipe Right →", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextSecondary)
                Spacer(Modifier.height(4.dp))
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(QueueSwipeAction.entries.size) { idx ->
                        val action = QueueSwipeAction.entries[idx]
                        FilterChip(
                            selected = queueSwipeRight == action,
                            onClick = { onSetQueueSwipeRight(action) },
                            label = { Text(action.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.CyanDim,
                                selectedLabelColor = ObsidianTokens.Cyan,
                                containerColor = ObsidianTokens.CardSurfaceSolid,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("← Swipe Left", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextSecondary)
                Spacer(Modifier.height(4.dp))
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(QueueSwipeAction.entries.size) { idx ->
                        val action = QueueSwipeAction.entries[idx]
                        FilterChip(
                            selected = queueSwipeLeft == action,
                            onClick = { onSetQueueSwipeLeft(action) },
                            label = { Text(action.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.RoseDim,
                                selectedLabelColor = ObsidianTokens.Rose,
                                containerColor = ObsidianTokens.CardSurfaceSolid,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
            }
        }

        // Free-Space Auto-Pause / Alt-Speed Guard
        item {
            BentoCard {
                Text("FREE-SPACE GUARD", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Amber)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Auto-throttle or pause qBittorrent when any disk drops below threshold (checked via WorkManager every 15 min).",
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianTokens.TextMuted
                )
                Spacer(Modifier.height(6.dp))
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val options = listOf(0, 5, 10, 25, 50, 100)
                    items(options.size) { idx ->
                        val gb = options[idx]
                        FilterChip(
                            selected = freeSpacePauseGb == gb,
                            onClick = { onSetFreeSpacePauseGb(gb) },
                            label = { Text(if (gb == 0) "Off" else "$gb GB", fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.AmberDim,
                                selectedLabelColor = ObsidianTokens.Amber,
                                containerColor = ObsidianTokens.CardSurfaceSolid,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
                if (freeSpacePauseGb > 0) {
                    Spacer(Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = freeSpaceUseAltSpeed,
                            onClick = { onSetFreeSpaceUseAltSpeed(true) },
                            label = { Text("Enable Alt-Speed", fontSize = 10.sp) }
                        )
                        FilterChip(
                            selected = !freeSpaceUseAltSpeed,
                            onClick = { onSetFreeSpaceUseAltSpeed(false) },
                            label = { Text("Pause All", fontSize = 10.sp) }
                        )
                    }
                }
            }
        }

        // Customize Cockpit Cards (reorder & show/hide)
        item {
            BentoCard {
                Text("CUSTOMIZE COCKPIT", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Spacer(Modifier.height(6.dp))
                cockpitCardOrder.filterNot { it == CockpitCardId.HERO }.forEachIndexed { idx, card ->
                    val visible = card !in hiddenCockpitCards
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = card.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (visible) ObsidianTokens.TextPrimary else ObsidianTokens.TextMuted,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { onMoveCockpitCard(card, -1) }) {
                                Text("↑", fontSize = 12.sp, color = ObsidianTokens.Cyan)
                            }
                            TextButton(onClick = { onMoveCockpitCard(card, 1) }) {
                                Text("↓", fontSize = 12.sp, color = ObsidianTokens.Cyan)
                            }
                            Switch(checked = visible, onCheckedChange = { onToggleCockpitCardHidden(card) })
                        }
                    }
                }
            }
        }

        // Local Backup & Restore (JSON)
        item {
            BentoCard {
                Text("LOCAL BACKUP", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Export or import your service configuration locally (no cloud sync).",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
                if (!backupStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(backupStatus, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.Emerald)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { exportLauncher.launch("arrdock-backup.json") },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.CyanDim,
                            contentColor = ObsidianTokens.Cyan
                        )
                    ) {
                        Text("Export", fontSize = 12.sp)
                    }
                    FilledTonalButton(
                        onClick = { importLauncher.launch(arrayOf("application/json", "text/*")) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.CardSurfaceSolid,
                            contentColor = ObsidianTokens.TextPrimary
                        )
                    ) {
                        Text("Import", fontSize = 12.sp)
                    }
                    FilledTonalButton(
                        onClick = { showPassphraseDialog = true },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (backupPassphrase.isNotBlank()) ObsidianTokens.EmeraldDim else ObsidianTokens.CardSurfaceSolid,
                            contentColor = if (backupPassphrase.isNotBlank()) ObsidianTokens.Emerald else ObsidianTokens.TextSecondary
                        )
                    ) {
                        Text(if (backupPassphrase.isNotBlank()) "Locked" else "Key", fontSize = 12.sp)
                    }
                    FilledTonalButton(
                        onClick = onClearPosterCache,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.CardSurfaceSolid,
                            contentColor = ObsidianTokens.TextSecondary
                        )
                    ) {
                        Text("Posters", fontSize = 12.sp)
                    }
                }
            }
        }

        // Opt-in In-App Updates (GitHub Releases)
        item {
            BentoCard {
                Text("UPDATES", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Emerald)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "ArrDock v${BuildConfig.VERSION_NAME} (${if (BuildConfig.SELF_UPDATE_ENABLED) "GitHub" else "F-Droid"} build)",
                    style = MaterialTheme.typography.titleSmall,
                    color = ObsidianTokens.TextPrimary
                )
                Text(
                    text = if (BuildConfig.SELF_UPDATE_ENABLED) {
                        "Checks GitHub Releases automatically on launch (optional) or on demand."
                    } else {
                        "Updates are managed by F-Droid. You can still check GitHub Releases manually."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Check for updates on launch",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextPrimary
                    )
                    Switch(checked = autoCheckUpdates, onCheckedChange = onSetAutoCheckUpdates)
                }
                if (!updateStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(updateStatus, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.Cyan)
                }
                if (updateInfo != null && updateInfo.isNewer && updateInfo.releaseNotes.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = updateInfo.releaseNotes.trim(),
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianTokens.TextSecondary,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (updateProgress != null) {
                    Spacer(Modifier.height(8.dp))
                    BentoProgressBar(progress = updateProgress, color = ObsidianTokens.Emerald)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onCheckUpdate,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.EmeraldDim,
                            contentColor = ObsidianTokens.Emerald
                        )
                    ) {
                        Text("Check for updates", fontSize = 12.sp)
                    }
                    if (updateInfo != null && updateInfo.isNewer) {
                        FilledTonalButton(
                            onClick = {
                                if (BuildConfig.SELF_UPDATE_ENABLED && updateInfo.apkDownloadUrl != null) {
                                    onInstallUpdate(updateInfo)
                                } else {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(updateInfo.htmlUrl)))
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
        }

        // Privacy, Security & License
        item {
            BentoCard {
                Text("PRIVACY & SECURITY", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextSecondary)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Biometric / Device Lock", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary)
                        Text("Require fingerprint, face, or PIN on open", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                    }
                    Switch(checked = appLockEnabled, onCheckedChange = onSetAppLockEnabled)
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "MIT License • Open Source • Zero telemetry, analytics, or cloud sync.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
                Spacer(Modifier.height(10.dp))
                TextButton(onClick = { confirmWipe = true }) {
                    Text("Wipe All Local Credentials", color = ObsidianTokens.Rose, fontWeight = FontWeight.SemiBold)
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

    editingService?.let { type ->
        val existing = configs[type] ?: ServiceConfig(type = type)
        ServiceConfigDialog(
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
private fun ServiceConfigDialog(
    initial: ServiceConfig,
    testResult: String?,
    testInProgress: Boolean,
    onTest: (ServiceConfig) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ServiceConfig) -> Unit
) {
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var remoteBaseUrl by remember { mutableStateOf(initial.remoteBaseUrl) }
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var username by remember { mutableStateOf(initial.username) }
    var password by remember { mutableStateOf(initial.password) }
    var allowSelfSigned by remember { mutableStateOf(initial.allowSelfSignedTls) }

    fun currentDraft() = initial.copy(
        baseUrl = baseUrl.trim(),
        remoteBaseUrl = remoteBaseUrl.trim(),
        apiKey = apiKey.trim(),
        username = username.trim(),
        password = password,
        allowSelfSignedTls = allowSelfSigned,
        enabled = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianTokens.CardSurfaceSolid,
        title = { Text("Configure ${initial.type.label}", color = ObsidianTokens.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                if (initial.type == ServiceType.QBITTORRENT) {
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

                // Test Connection button + live inline result
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = { onTest(currentDraft()) },
                        enabled = !testInProgress && baseUrl.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.EmeraldDim,
                            contentColor = ObsidianTokens.Emerald
                        )
                    ) {
                        Text(if (testInProgress) "Testing…" else "Test Connection", fontSize = 12.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                if (!testResult.isNullOrBlank()) {
                    val isOk = testResult.startsWith("Online")
                    Text(
                        text = testResult,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOk) ObsidianTokens.Emerald else ObsidianTokens.Rose
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(currentDraft()) }) {
                Text("Save", color = ObsidianTokens.Cyan, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ObsidianTokens.TextSecondary)
            }
        }
    )
}
