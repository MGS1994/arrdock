package io.github.arrdock.ui.cockpit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.design.BentoCard
import io.github.arrdock.core.design.BentoProgressBar
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.design.ServiceStatusPill
import io.github.arrdock.core.design.SpeedSparkline
import io.github.arrdock.core.design.StatusDot
import io.github.arrdock.core.design.TabularText
import io.github.arrdock.core.model.ArrQueueWarning
import io.github.arrdock.core.model.DiskInfo
import io.github.arrdock.core.model.DiskWarningLevel
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.JellyfinPulse
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.model.TorrentItem
import io.github.arrdock.data.aggregate.CockpitSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CockpitScreen(
    snapshot: CockpitSnapshot,
    downHistory: List<Long>,
    upHistory: List<Long>,
    isManualRefreshing: Boolean,
    onRefresh: () -> Unit,
    onTogglePauseAll: () -> Unit,
    onToggleAltSpeed: () -> Unit,
    onToggleTorrentPause: (TorrentItem) -> Unit,
    onRemoveQueueWarning: (ArrQueueWarning) -> Unit = {},
    onOpenServiceSetup: (ServiceType) -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val hasAnyConfigured = snapshot.health.values.any { it.configured }
    val anyOnline = snapshot.health.values.any { it.online }
    var showJellyfinSheet by remember { mutableStateOf(false) }

    PullToRefreshBox(
        isRefreshing = isManualRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(ObsidianTokens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(ObsidianTokens.GridGap)
        ) {
            // Calm, flicker-free header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ArrDock",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StatusDot(
                                color = if (anyOnline) ObsidianTokens.Emerald else ObsidianTokens.TextMuted,
                                size = 6.dp
                            )
                            Text(
                                text = if (anyOnline) "Live • Obsidian Bento" else "Obsidian Bento Cockpit",
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianTokens.TextMuted
                            )
                        }
                    }
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh",
                            tint = ObsidianTokens.Cyan
                        )
                    }
                }
            }

            // 4-Service Health Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(ServiceType.SONARR, ServiceType.RADARR).forEach { type ->
                            val h = snapshot.health[type]
                            val accent = if (type == ServiceType.SONARR) ObsidianTokens.Cyan else ObsidianTokens.Emerald
                            ServiceStatusPill(
                                name = type.label,
                                online = h?.online == true,
                                configured = h?.configured == true,
                                latencyMs = h?.latencyMs,
                                accentColor = accent,
                                onClick = { onOpenServiceSetup(type) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(ServiceType.QBITTORRENT, ServiceType.JELLYFIN).forEach { type ->
                            val h = snapshot.health[type]
                            val accent = if (type == ServiceType.QBITTORRENT) ObsidianTokens.Cyan else ObsidianTokens.Violet
                            ServiceStatusPill(
                                name = type.label,
                                online = h?.online == true,
                                configured = h?.configured == true,
                                latencyMs = h?.latencyMs,
                                accentColor = accent,
                                onClick = { onOpenServiceSetup(type) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Empty-state onboarding card
            if (!hasAnyConfigured) {
                item {
                    BentoCard(accentGlow = ObsidianTokens.Cyan, borderColor = ObsidianTokens.Cyan.copy(alpha = 0.35f)) {
                        Text(
                            text = "Connect your self-hosted stack",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap any status pill above to enter your local URL and API key for Sonarr, Radarr, qBittorrent, or Jellyfin. Credentials stay encrypted on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextSecondary
                        )
                    }
                }
            }

            // Balanced Bento Row: Redesigned Live Transfer Tile + Jellyfin Pulse Tile
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(ObsidianTokens.GridGap)
                ) {
                    val altActive = snapshot.transfer.altSpeedEnabled
                    val transferAccent = if (altActive) ObsidianTokens.Amber else ObsidianTokens.Cyan

                    BentoCard(
                        modifier = Modifier
                            .weight(1.2f)
                            .fillMaxHeight(),
                        accentGlow = transferAccent,
                        borderColor = if (altActive) transferAccent.copy(alpha = 0.45f) else ObsidianTokens.CardBorder
                    ) {
                        // Clean header matching Jellyfin & Disk Space tiles
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TRANSFER",
                                style = MaterialTheme.typography.labelSmall,
                                color = transferAccent
                            )
                            if (altActive) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ObsidianTokens.AmberDim,
                                    border = BorderStroke(1.dp, ObsidianTokens.Amber.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "ALT",
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianTokens.Amber,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            } else {
                                TabularText(
                                    text = "${snapshot.transfer.activeDownloading} DL",
                                    style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextMuted)
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))

                        // Live download speed (primary metric, matching Jellyfin's bold visual weight)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.ArrowDownward,
                                contentDescription = null,
                                tint = ObsidianTokens.Cyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            TabularText(
                                text = Formatters.speed(snapshot.transfer.dlSpeedBytesPerSec),
                                style = TextStyle(
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ObsidianTokens.TextPrimary
                                )
                            )
                        }

                        Spacer(Modifier.height(2.dp))

                        // Live upload speed (secondary metric)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.ArrowUpward,
                                contentDescription = null,
                                tint = ObsidianTokens.Emerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            TabularText(
                                text = Formatters.speed(snapshot.transfer.ulSpeedBytesPerSec),
                                style = TextStyle(fontSize = 12.sp, color = ObsidianTokens.TextSecondary)
                            )
                        }

                        Spacer(Modifier.height(6.dp))

                        // Compact live sparkline
                        SpeedSparkline(
                            downSamples = downHistory,
                            upSamples = upHistory,
                            modifier = Modifier.height(24.dp)
                        )

                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.height(8.dp))

                        // Matched Obsidian pill controls
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val pauseAll = !snapshot.transfer.allPaused
                            Surface(
                                onClick = onTogglePauseAll,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (pauseAll) ObsidianTokens.CyanDim else ObsidianTokens.EmeraldDim,
                                border = BorderStroke(
                                    1.dp,
                                    (if (pauseAll) ObsidianTokens.Cyan else ObsidianTokens.Emerald).copy(alpha = 0.3f)
                                )
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = if (pauseAll) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = if (pauseAll) ObsidianTokens.Cyan else ObsidianTokens.Emerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = if (pauseAll) "Pause" else "Resume",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (pauseAll) ObsidianTokens.Cyan else ObsidianTokens.Emerald
                                    )
                                }
                            }

                            Surface(
                                onClick = onToggleAltSpeed,
                                modifier = Modifier.height(32.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = if (altActive) ObsidianTokens.AmberDim else ObsidianTokens.CardSurfaceSolid,
                                border = BorderStroke(
                                    1.dp,
                                    if (altActive) ObsidianTokens.Amber.copy(alpha = 0.45f) else ObsidianTokens.CardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Speed,
                                        contentDescription = "Alt-Speed",
                                        tint = if (altActive) ObsidianTokens.Amber else ObsidianTokens.TextSecondary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "Alt",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (altActive) ObsidianTokens.Amber else ObsidianTokens.TextSecondary
                                    )
                                }
                            }
                        }
                    }

                    // Jellyfin Pulse Tile (matched height)
                    BentoCard(
                        modifier = Modifier
                            .weight(0.95f)
                            .fillMaxHeight(),
                        accentGlow = ObsidianTokens.Violet,
                        onClick = { showJellyfinSheet = true }
                    ) {
                        Text(
                            text = "JELLYFIN",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianTokens.Violet
                        )
                        Spacer(Modifier.height(8.dp))
                        TabularText(
                            text = "${snapshot.jellyfinPulse.activeStreams}",
                            style = TextStyle(
                                fontSize = 28.sp,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianTokens.TextPrimary
                            )
                        )
                        Text(
                            text = if (snapshot.jellyfinPulse.activeStreams == 1) "active stream" else "active streams",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextSecondary
                        )
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.height(8.dp))
                        TabularText(
                            text = "${snapshot.jellyfinPulse.movieCount} movies • ${snapshot.jellyfinPulse.seriesCount} shows",
                            style = TextStyle(fontSize = 11.sp, color = ObsidianTokens.TextMuted),
                            maxLines = 2
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = snapshot.jellyfinPulse.nowPlaying.firstOrNull() ?: "Tap for details",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (snapshot.jellyfinPulse.nowPlaying.isNotEmpty()) {
                                ObsidianTokens.Violet
                            } else {
                                ObsidianTokens.TextMuted
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Disk Space Warning Card
            if (snapshot.disks.isNotEmpty()) {
                item {
                    DiskSpaceBentoCard(disks = snapshot.disks.take(4))
                }
            }

            // *arr Queue Warnings (with 1-tap remove + blocklist)
            if (snapshot.queueWarnings.isNotEmpty()) {
                item {
                    BentoCard(
                        accentGlow = ObsidianTokens.Amber,
                        borderColor = ObsidianTokens.Amber.copy(alpha = 0.45f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = ObsidianTokens.Amber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Queue Warnings (${snapshot.queueWarnings.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = ObsidianTokens.Amber
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        snapshot.queueWarnings.take(4).forEach { warn ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${warn.source.label}: ${warn.title}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ObsidianTokens.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!warn.message.isNullOrBlank()) {
                                        Text(
                                            text = warn.message,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (warn.id > 0) {
                                    IconButton(
                                        onClick = { onRemoveQueueWarning(warn) },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Remove & Blocklist",
                                            tint = ObsidianTokens.Rose,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                }
            }

            // 7-Day Upcoming Calendar Card
            if (snapshot.calendar.isNotEmpty()) {
                item {
                    BentoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = ObsidianTokens.Cyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "UPCOMING (7 DAYS)",
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianTokens.Cyan
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        snapshot.calendar.forEachIndexed { idx, entry ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    StatusDot(
                                        color = when {
                                            entry.hasFile -> ObsidianTokens.Emerald
                                            entry.source == ServiceType.SONARR -> ObsidianTokens.Cyan
                                            else -> ObsidianTokens.Violet
                                        },
                                        size = 6.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ObsidianTokens.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = entry.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                TabularText(
                                    text = entry.date,
                                    style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextSecondary)
                                )
                            }
                            if (idx < snapshot.calendar.lastIndex) {
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }

            // Live Download Queue Preview
            item {
                BentoCard(onClick = onOpenQueue) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "LIVE QUEUE",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianTokens.Cyan
                        )
                        TabularText(
                            text = "${snapshot.transfer.activeDownloading} DL • ${snapshot.transfer.activeSeeding} UP",
                            style = TextStyle(fontSize = 11.sp, color = ObsidianTokens.TextMuted)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    val preview = snapshot.torrents.take(4)
                    if (preview.isEmpty()) {
                        Text(
                            text = "No active torrents reported.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextMuted
                        )
                    } else {
                        preview.forEachIndexed { idx, torrent ->
                            CompactTorrentRow(
                                torrent = torrent,
                                onTogglePause = { onToggleTorrentPause(torrent) }
                            )
                            if (idx < preview.lastIndex) {
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showJellyfinSheet) {
        JellyfinDetailsSheet(
            pulse = snapshot.jellyfinPulse,
            onDismiss = { showJellyfinSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JellyfinDetailsSheet(
    pulse: JellyfinPulse,
    onDismiss: () -> Unit
) {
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
            Text(
                text = "Jellyfin Pulse",
                style = MaterialTheme.typography.headlineSmall,
                color = ObsidianTokens.TextPrimary
            )
            TabularText(
                text = "${pulse.movieCount} Movies • ${pulse.seriesCount} Series • ${pulse.episodeCount} Episodes",
                style = TextStyle(fontSize = 12.sp, color = ObsidianTokens.TextSecondary)
            )
            if (pulse.sessions.isEmpty()) {
                BentoCard {
                    Text(
                        text = "No active playback sessions right now.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextMuted
                    )
                }
            } else {
                Text("NOW PLAYING", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Violet)
                pulse.sessions.forEach { session ->
                    BentoCard(accentGlow = ObsidianTokens.Violet) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = ObsidianTokens.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (session.isPaused) "PAUSED" else "PLAYING",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (session.isPaused) ObsidianTokens.Amber else ObsidianTokens.Emerald
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${session.userName} • ${session.client} (${session.deviceName})",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (session.progress != null) {
                            Spacer(Modifier.height(8.dp))
                            BentoProgressBar(
                                progress = session.progress,
                                color = ObsidianTokens.Violet
                            )
                            Spacer(Modifier.height(2.dp))
                            TabularText(
                                text = "${(session.progress * 100).toInt()}% watched",
                                style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextMuted)
                            )
                        }
                    }
                }
            }

            if (pulse.recentlyAdded.isNotEmpty()) {
                Text("RECENTLY ADDED", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Emerald)
                BentoCard {
                    pulse.recentlyAdded.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append(item.name)
                                    if (item.year != null) append(" (${item.year})")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianTokens.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = item.type,
                                style = MaterialTheme.typography.labelSmall,
                                color = ObsidianTokens.TextMuted
                            )
                        }
                        if (idx < pulse.recentlyAdded.lastIndex) {
                            Spacer(Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiskSpaceBentoCard(disks: List<DiskInfo>) {
    val worst = disks.minByOrNull { it.freeFraction }?.warningLevel ?: DiskWarningLevel.OK
    val accent = when (worst) {
        DiskWarningLevel.CRITICAL -> ObsidianTokens.Rose
        DiskWarningLevel.LOW -> ObsidianTokens.Amber
        DiskWarningLevel.OK -> ObsidianTokens.Emerald
    }
    BentoCard(
        accentGlow = if (worst != DiskWarningLevel.OK) accent else null,
        borderColor = if (worst != DiskWarningLevel.OK) accent.copy(alpha = 0.45f) else ObsidianTokens.CardBorder
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Storage,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "DISK SPACE",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            if (worst != DiskWarningLevel.OK) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = if (worst == DiskWarningLevel.CRITICAL) "CRITICAL" else "LOW SPACE",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = accent,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        disks.forEachIndexed { idx, disk ->
            val barColor = when (disk.warningLevel) {
                DiskWarningLevel.CRITICAL -> ObsidianTokens.Rose
                DiskWarningLevel.LOW -> ObsidianTokens.Amber
                DiskWarningLevel.OK -> ObsidianTokens.Emerald
            }
            val pctFree = (disk.freeFraction * 100).toInt()
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = disk.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                TabularText(
                    text = "${Formatters.bytes(disk.freeBytes)} • $pctFree% free",
                    style = TextStyle(fontSize = 11.sp, color = barColor)
                )
            }
            Spacer(Modifier.height(4.dp))
            BentoProgressBar(progress = disk.usedFraction, color = barColor)
            if (idx < disks.lastIndex) Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CompactTorrentRow(
    torrent: TorrentItem,
    onTogglePause: () -> Unit
) {
    val barColor = when {
        torrent.isPaused -> ObsidianTokens.TextMuted
        torrent.isStalled -> ObsidianTokens.Amber
        torrent.progress >= 1f -> ObsidianTokens.Emerald
        else -> ObsidianTokens.Cyan
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = torrent.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = ObsidianTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TabularText(
                    text = "${(torrent.progress * 100).toInt()}% • ${Formatters.speed(torrent.dlSpeed)} • ETA ${Formatters.eta(torrent.etaSeconds)}",
                    style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextSecondary)
                )
            }
            IconButton(onClick = onTogglePause, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = if (torrent.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = if (torrent.isPaused) "Resume" else "Pause",
                    tint = barColor,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        BentoProgressBar(progress = torrent.progress, color = barColor, height = 5.dp)
    }
}
