package io.github.arrdock.core.media

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.design.ObsidianTokens

object JellyfinLauncher {
    const val PREF_ASK = ""
    const val PREF_BROWSER = "__browser__"

    private val knownPackageNames = setOf(
        "org.jellyfin.mobile",
        "org.jellyfin.androidtv",
        "dev.jarned.findroid",
        "com.findroid",
        "com.streamyfin",
        "com.github.damontecres.wholphin"
    )

    private val matchKeywords = listOf(
        "jellyfin",
        "notjustfin",
        "afinity",
        "affinity",
        "findroid",
        "streamyfin",
        "fladder",
        "plezy",
        "wholphin",
        "symfonik"
    )

    data class ClientOption(
        val packageName: String,
        val label: String,
        val isRecommended: Boolean,
        val handlesHttp: Boolean
    )

    fun buildTargetUrl(baseUrl: String, itemId: String? = null, searchQuery: String? = null): String {
        val base = baseUrl.trim().trimEnd('/')
        if (base.isBlank()) return ""
        return when {
            !itemId.isNullOrBlank() -> "$base/web/index.html#!/details?id=$itemId"
            !searchQuery.isNullOrBlank() -> "$base/web/index.html#!/search.html?query=${Uri.encode(searchQuery)}"
            else -> "$base/web/index.html"
        }
    }

    fun resolveLabel(context: Context, prefValue: String): String {
        if (prefValue == PREF_ASK) return "Ask every time"
        if (prefValue == PREF_BROWSER) return "Browser"
        return runCatching {
            val pm = context.packageManager
            val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(prefValue, PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(prefValue, 0)
            }
            pm.getApplicationLabel(appInfo).toString()
        }.getOrElse { prefValue.substringAfterLast('.') }
    }

    fun discoverClients(context: Context, sampleUrl: String? = null): List<ClientOption> {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val httpPackages = mutableSetOf<String>()
        val discovered = linkedMapOf<String, ClientOption>()

        val viewIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(sampleUrl?.takeIf { it.startsWith("http") } ?: "https://example.com")
        )
        val httpResolves = queryActivitiesCompat(pm, viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        httpResolves.forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg == selfPkg) return@forEach
            httpPackages.add(pkg)
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            val isRec = isLikelyJellyfinClient(pkg, label)
            discovered[pkg] = ClientOption(
                packageName = pkg,
                label = label,
                isRecommended = isRec,
                handlesHttp = true
            )
        }

        // Important: use flags = 0 (NOT MATCH_DEFAULT_ONLY) because LAUNCHER activities
        // rarely declare CATEGORY_DEFAULT. Passing MATCH_DEFAULT_ONLY hides native apps
        // like Official Jellyfin, Afinity, and NotJustFin.
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        queryActivitiesCompat(pm, launcherIntent, 0).forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg == selfPkg) return@forEach
            val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
            val isRec = isLikelyJellyfinClient(pkg, label)
            if (pkg !in discovered) {
                discovered[pkg] = ClientOption(
                    packageName = pkg,
                    label = label,
                    isRecommended = isRec,
                    handlesHttp = pkg in httpPackages
                )
            }
        }

        return discovered.values.sortedWith(
            compareByDescending<ClientOption> { it.isRecommended }
                .thenByDescending { it.handlesHttp }
                .thenBy { it.label.lowercase() }
        )
    }

    private fun isLikelyJellyfinClient(pkg: String, label: String): Boolean {
        if (pkg in knownPackageNames) return true
        val lowerPkg = pkg.lowercase()
        val lowerLabel = label.lowercase()
        return matchKeywords.any { kw -> lowerPkg.contains(kw) || lowerLabel.contains(kw) }
    }

    private fun queryActivitiesCompat(pm: PackageManager, intent: Intent, flags: Int) =
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, flags)
            }
        }.getOrDefault(emptyList())

    /**
     * Opens [targetUrl] using the user's chosen client package or browser.
     * For native clients that don't expose an HTTP deep-link filter for custom LAN hosts,
     * gracefully falls back to launching the client app directly.
     */
    fun open(context: Context, targetUrl: String, prefPackage: String): Result<String?> = runCatching {
        if (targetUrl.isBlank()) error("Jellyfin URL is not configured")
        if (prefPackage == PREF_BROWSER || prefPackage == PREF_ASK) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return@runCatching null
        }

        val deepLink = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
            .setPackage(prefPackage)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launchedDeepLink = runCatching {
            context.startActivity(deepLink)
            true
        }.getOrDefault(false)
        if (launchedDeepLink) return@runCatching null

        val appLaunch = context.packageManager.getLaunchIntentForPackage(prefPackage)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (appLaunch != null) {
            context.startActivity(appLaunch)
            return@runCatching "Opened ${resolveLabel(context, prefPackage)} (app doesn't accept direct web links for this host)."
        }

        error("App '$prefPackage' is not installed or cannot be launched.")
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JellyfinClientPickerSheet(
    title: String = "Open Jellyfin with…",
    subtitle: String = "Choose your preferred Jellyfin client app.",
    currentDefault: String,
    sampleUrl: String? = null,
    showAskOption: Boolean = false,
    defaultRemember: Boolean = true,
    onSelect: (packageName: String, rememberAsDefault: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val allClients = remember(sampleUrl) { JellyfinLauncher.discoverClients(context, sampleUrl) }
    var searchQuery by remember { mutableStateOf("") }
    val q = searchQuery.trim().lowercase()
    val filteredClients = remember(allClients, q) {
        if (q.isBlank()) allClients
        else allClients.filter { it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
    }
    val recommended = remember(filteredClients) { filteredClients.filter { it.isRecommended } }
    val others = remember(filteredClients) { filteredClients.filterNot { it.isRecommended } }

    var rememberDefault by remember { mutableStateOf(defaultRemember) }
    var showOtherApps by remember { mutableStateOf(recommended.isEmpty()) }
    var customPkg by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ObsidianTokens.CardSurfaceSolid
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("JELLYFIN CLIENT", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Violet)
                Text(title, style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextSecondary)
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    if (it.isNotBlank()) showOtherApps = true
                },
                placeholder = { Text("Search installed apps (e.g. NotJustFin, Afinity)…", fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (!showAskOption) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianTokens.Surface,
                    border = BorderStroke(1.dp, ObsidianTokens.CardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Remember as default", style = MaterialTheme.typography.bodyMedium, color = ObsidianTokens.TextPrimary)
                            Text("Change anytime in Settings → App", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                        }
                        Switch(checked = rememberDefault, onCheckedChange = { rememberDefault = it })
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (showAskOption) {
                    item {
                        ClientPickerRow(
                            label = "Ask every time",
                            sublabel = "Show this picker when tapping links",
                            selected = currentDefault == JellyfinLauncher.PREF_ASK,
                            icon = Icons.Rounded.Smartphone,
                            accent = ObsidianTokens.Cyan,
                            onClick = { onSelect(JellyfinLauncher.PREF_ASK, true) }
                        )
                    }
                }

                if (recommended.isNotEmpty()) {
                    item {
                        Text(
                            "DETECTED CLIENTS",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianTokens.TextMuted,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
                        )
                    }
                    items(recommended, key = { "rec_${it.packageName}" }) { opt ->
                        ClientPickerRow(
                            label = opt.label,
                            sublabel = opt.packageName + if (opt.handlesHttp) " • Direct link" else " • App launch",
                            selected = currentDefault == opt.packageName,
                            icon = Icons.Rounded.PlayCircle,
                            accent = ObsidianTokens.Violet,
                            onClick = { onSelect(opt.packageName, if (showAskOption) true else rememberDefault) }
                        )
                    }
                }

                item {
                    ClientPickerRow(
                        label = "System Browser",
                        sublabel = "Open Jellyfin web UI in browser",
                        selected = currentDefault == JellyfinLauncher.PREF_BROWSER,
                        icon = Icons.Rounded.Language,
                        accent = ObsidianTokens.TextSecondary,
                        onClick = { onSelect(JellyfinLauncher.PREF_BROWSER, if (showAskOption) true else rememberDefault) }
                    )
                }

                if (others.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showOtherApps = !showOtherApps }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "OTHER INSTALLED APPS (${others.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianTokens.TextMuted
                            )
                            Icon(
                                imageVector = if (showOtherApps) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = ObsidianTokens.TextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (showOtherApps) {
                        items(others, key = { "oth_${it.packageName}" }) { opt ->
                            ClientPickerRow(
                                label = opt.label,
                                sublabel = opt.packageName,
                                selected = currentDefault == opt.packageName,
                                icon = Icons.Rounded.Smartphone,
                                accent = ObsidianTokens.TextSecondary,
                                onClick = { onSelect(opt.packageName, if (showAskOption) true else rememberDefault) }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = ObsidianTokens.CardBorder.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = customPkg,
                    onValueChange = { customPkg = it },
                    label = { Text("Custom package name") },
                    placeholder = { Text("e.g. com.notjustfin.app") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = {
                        val trimmed = customPkg.trim()
                        if (trimmed.isNotBlank()) {
                            onSelect(trimmed, if (showAskOption) true else rememberDefault)
                        }
                    },
                    enabled = customPkg.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = ObsidianTokens.VioletDim,
                        contentColor = ObsidianTokens.Violet
                    )
                ) {
                    Text("Use", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun ClientPickerRow(
    label: String,
    sublabel: String,
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) accent.copy(alpha = 0.14f) else ObsidianTokens.Surface,
        border = BorderStroke(
            1.dp,
            if (selected) accent.copy(alpha = 0.45f) else ObsidianTokens.CardBorder
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = ObsidianTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = sublabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianTokens.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = accent, modifier = Modifier.size(18.dp))
            }
        }
    }
}
