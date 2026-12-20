package io.github.arrdock.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.BuildConfig
import io.github.arrdock.core.design.BentoCard
import io.github.arrdock.core.design.BentoProgressBar
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.update.UpdateInfo

@Composable
fun SettingsScreen(
    configs: Map<ServiceType, ServiceConfig>,
    health: Map<ServiceType, ServiceHealth> = emptyMap(),
    pollingSeconds: Int,
    updateInfo: UpdateInfo?,
    updateStatus: String?,
    updateProgress: Float?,
    onSaveConfig: (ServiceConfig) -> Unit,
    onSetPollingSeconds: (Int) -> Unit,
    onCheckUpdate: () -> Unit,
    onInstallUpdate: (UpdateInfo) -> Unit,
    onWipeAllData: () -> Unit,
    focusService: ServiceType? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var editingService by remember(focusService) { mutableStateOf(focusService) }
    var confirmWipe by remember { mutableStateOf(false) }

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
                            onClick = { editingService = type },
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
                        "Checks GitHub Releases only when you tap the button below."
                    } else {
                        "Updates are managed by F-Droid. You can still check GitHub Releases manually."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
                if (!updateStatus.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(updateStatus, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.Cyan)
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

        // Privacy & License
        item {
            BentoCard {
                Text("PRIVACY & LICENSE", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextSecondary)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "MIT License • Open Source • No analytics, crash reporting, or cloud sync.",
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

    editingService?.let { type ->
        val existing = configs[type] ?: ServiceConfig(type = type)
        ServiceConfigDialog(
            initial = existing,
            onDismiss = { editingService = null },
            onSave = {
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
    onDismiss: () -> Unit,
    onSave: (ServiceConfig) -> Unit
) {
    var baseUrl by remember { mutableStateOf(initial.baseUrl) }
    var apiKey by remember { mutableStateOf(initial.apiKey) }
    var username by remember { mutableStateOf(initial.username) }
    var password by remember { mutableStateOf(initial.password) }
    var allowSelfSigned by remember { mutableStateOf(initial.allowSelfSignedTls) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianTokens.CardSurfaceSolid,
        title = { Text("Configure ${initial.type.label}", color = ObsidianTokens.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = { baseUrl = it },
                    label = { Text("Base URL (e.g. http://192.168.1.10:${initial.type.defaultPort})") },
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
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(
                    initial.copy(
                        baseUrl = baseUrl.trim(),
                        apiKey = apiKey.trim(),
                        username = username.trim(),
                        password = password,
                        allowSelfSignedTls = allowSelfSigned,
                        enabled = true
                    )
                )
            }) {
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
