package io.github.arrdock.ui.cockpit

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.design.BentoCard
import io.github.arrdock.core.design.BentoProgressBar
import io.github.arrdock.core.design.CircularStorageGauge
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.design.ServiceBrandBadge
import io.github.arrdock.core.design.SpeedSparkline
import io.github.arrdock.core.design.StatusDot
import io.github.arrdock.core.design.TabularText
import io.github.arrdock.core.model.ArrQueueWarning
import io.github.arrdock.core.model.CalendarEntry
import io.github.arrdock.core.model.CockpitCardId
import io.github.arrdock.core.model.DiskInfo
import io.github.arrdock.core.model.DiskWarningLevel
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.JellyfinPulse
import io.github.arrdock.core.model.JellyseerrRequest
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.model.TorrentItem
import io.github.arrdock.core.model.prioritizeCockpitQueue
import io.github.arrdock.data.aggregate.CockpitSnapshot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CockpitScreen(
    snapshot: CockpitSnapshot,
    downHistory: List<Long>,
    upHistory: List<Long>,
    isManualRefreshing: Boolean,
    refreshConfirm: String? = null,
    jellyfinBaseUrl: String = "",
    onOpenJellyfin: (itemId: String?, title: String?, isMovie: Boolean?) -> Unit = { _, _, _ -> },
    cardOrder: List<CockpitCardId> = CockpitCardId.entries.toList(),
    hiddenCards: Set<CockpitCardId> = emptySet(),
    monthCalendar: List<CalendarEntry> = emptyList(),
    onLoadMonthCalendar: () -> Unit = {},
    onRefresh: () -> Unit,
    onTogglePauseAll: () -> Unit,
    onToggleAltSpeed: () -> Unit,
    onToggleTorrentPause: (TorrentItem) -> Unit,
    onRemoveQueueWarning: (ArrQueueWarning) -> Unit = {},
    onImportQueueWarning: (ServiceType) -> Unit = {},
    onManualImportQueueWarning: (ArrQueueWarning) -> Unit = {},
    onApproveRequest: (JellyseerrRequest) -> Unit = {},
    onDeclineRequest: (JellyseerrRequest) -> Unit = {},
    onSearchBazarrMissing: () -> Unit = {},
    onScanJellyfin: () -> Unit = {},
    onControlJellyfinSession: (sessionId: String, stop: Boolean) -> Unit = { _, _ -> },
    onSendJellyfinMessage: (sessionId: String, text: String) -> Unit = { _, _ -> },
    onTestProwlarr: () -> Unit = {},
    onOpenServiceSetup: (ServiceType) -> Unit,
    onOpenQueue: () -> Unit,
    onOpenCommandPalette: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val isWideScreen = LocalConfiguration.current.screenWidthDp >= 600
    val hasAnyConfigured = snapshot.health.values.any { it.configured }
    val onlineCount = snapshot.health.values.count { it.online }
    val loadingCount = snapshot.health.values.count { it.configured && it.loading }
    val configuredCount = snapshot.health.values.count { it.configured }
    var showJellyfinSheet by remember { mutableStateOf(false) }
    var showMonthCalendar by remember { mutableStateOf(false) }
    var sparklineRange by remember { mutableStateOf(0) } // 0 = 1m (12), 1 = 10m (120), 2 = 1h (720)
    var scrubbedIdx by remember { mutableStateOf<Int?>(null) }
    val visibleCards = remember(cardOrder, hiddenCards) {
        (cardOrder + CockpitCardId.entries).distinct().filterNot { it in hiddenCards }
    }

    PullToRefreshBox(
        isRefreshing = isManualRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.fillMaxSize()
    ) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (isWideScreen) 2 else 1),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(ObsidianTokens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(ObsidianTokens.GridGap),
            horizontalArrangement = Arrangement.spacedBy(ObsidianTokens.GridGap)
        ) {
            // Minimal Header with crisp "Updated" feedback pill
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "ArrDock",
                            style = MaterialTheme.typography.headlineLarge
                        )
                        val pillBg = when {
                            onlineCount > 0 -> ObsidianTokens.MintPillBg
                            loadingCount > 0 -> ObsidianTokens.CyanDim
                            else -> ObsidianTokens.CardSurfaceElevated
                        }
                        val pillFg = when {
                            onlineCount > 0 -> ObsidianTokens.MintPillFg
                            loadingCount > 0 -> ObsidianTokens.Cyan
                            else -> ObsidianTokens.TextSecondary
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = pillBg
                        ) {
                            Text(
                                text = when {
                                    configuredCount == 0 -> "Setup"
                                    loadingCount > 0 && onlineCount == 0 -> "Syncing…"
                                    else -> "$onlineCount online"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = pillFg,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedVisibility(
                            visible = !refreshConfirm.isNullOrBlank(),
                            enter = fadeIn(),
                            exit = fadeOut()
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ObsidianTokens.EmeraldDim
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = ObsidianTokens.Emerald,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = refreshConfirm.orEmpty(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ObsidianTokens.Emerald
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = onOpenCommandPalette,
                            shape = CircleShape,
                            color = ObsidianTokens.CardSurfaceElevated,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "⌘",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ObsidianTokens.TextPrimary
                                )
                            }
                        }
                        Surface(
                            onClick = onRefresh,
                            shape = CircleShape,
                            color = ObsidianTokens.CardSurfaceElevated,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Refresh",
                                    tint = ObsidianTokens.TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // B2 Dual Hero Row: Downloads (soft teal tonal card) + Storage (circular arc gauge)
            item(span = { GridItemSpan(maxLineSpan) }) {
                val altActive = snapshot.transfer.altSpeedEnabled
                val pauseAll = !snapshot.transfer.allPaused
                val windowSize = when (sparklineRange) {
                    0 -> 12
                    1 -> 120
                    else -> 720
                }
                val slicedDown = remember(downHistory, windowSize) {
                    downsampleSeries(downHistory.takeLast(windowSize), 36)
                }
                val slicedUp = remember(upHistory, windowSize) {
                    downsampleSeries(upHistory.takeLast(windowSize), 36)
                }
                val worstDisk = snapshot.disks.minByOrNull { it.freeFraction }
                val diskAccent = when (worstDisk?.warningLevel) {
                    DiskWarningLevel.CRITICAL -> ObsidianTokens.Rose
                    DiskWarningLevel.LOW -> ObsidianTokens.Amber
                    else -> ObsidianTokens.Cyan
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(ObsidianTokens.GridGap)
                ) {
                    // Left: Downloads card
                    BentoCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        containerColor = if (altActive) Color(0xFF241F16) else ObsidianTokens.TealSurface,
                        onClick = onOpenQueue,
                        contentPadding = 16.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Downloads",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = ObsidianTokens.TextSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Surface(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onTogglePauseAll()
                                    },
                                    shape = CircleShape,
                                    color = ObsidianTokens.Background.copy(alpha = 0.45f),
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (pauseAll) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (pauseAll) "Pause" else "Resume",
                                            tint = if (pauseAll) ObsidianTokens.TextPrimary else ObsidianTokens.Emerald,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                                Surface(
                                    onClick = {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleAltSpeed()
                                    },
                                    shape = CircleShape,
                                    color = if (altActive) ObsidianTokens.AmberDim else ObsidianTokens.Background.copy(alpha = 0.45f),
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.Speed,
                                            contentDescription = "Alt-Speed",
                                            tint = if (altActive) ObsidianTokens.Amber else ObsidianTokens.TextSecondary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        TabularText(
                            text = Formatters.speed(snapshot.transfer.dlSpeedBytesPerSec),
                            style = TextStyle(
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianTokens.TextPrimary
                            )
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color(0x20FFFFFF)
                            ) {
                                val activeCount = snapshot.transfer.activeDownloading
                                Text(
                                    text = if (activeCount > 0) "$activeCount active" else "Idle",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = ObsidianTokens.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            if (snapshot.transfer.ulSpeedBytesPerSec > 0L) {
                                TabularText(
                                    text = "↑ ${Formatters.speed(snapshot.transfer.ulSpeedBytesPerSec)}",
                                    style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.Emerald)
                                )
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Spacer(Modifier.height(10.dp))
                        SpeedSparkline(
                            downSamples = slicedDown,
                            upSamples = slicedUp,
                            modifier = Modifier.height(34.dp),
                            onScrubIndex = { scrubbedIdx = it }
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            val labels = listOf("1m", "10m", "1h")
                            Text(
                                text = labels[sparklineRange],
                                fontSize = 9.sp,
                                color = ObsidianTokens.TextMuted,
                                modifier = Modifier.clickable {
                                    sparklineRange = (sparklineRange + 1) % 3
                                    scrubbedIdx = null
                                }
                            )
                        }
                    }

                    // Right: Storage Circular Gauge card
                    BentoCard(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = 16.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            if (worstDisk == null) {
                                CircularStorageGauge(
                                    progress = 0f,
                                    label = "—",
                                    accentColor = ObsidianTokens.TextMuted,
                                    size = 86.dp
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = "No drives",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ObsidianTokens.TextSecondary
                                )
                            } else {
                                CircularStorageGauge(
                                    progress = worstDisk.usedFraction,
                                    label = "${(worstDisk.usedFraction * 100).toInt()}%",
                                    accentColor = diskAccent,
                                    size = 86.dp
                                )
                                Spacer(Modifier.height(10.dp))
                                TabularText(
                                    text = "${Formatters.bytes(worstDisk.freeBytes)} free",
                                    style = TextStyle(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ObsidianTokens.TextPrimary
                                    )
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = worstDisk.path.ifBlank { "/storage" },
                                    fontSize = 11.sp,
                                    color = ObsidianTokens.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // B2 Services 4-tile horizontal strip with brand badges
            item(span = { GridItemSpan(maxLineSpan) }) {
                val coreServices = listOf(
                    ServiceType.SONARR,
                    ServiceType.RADARR,
                    ServiceType.QBITTORRENT,
                    ServiceType.JELLYFIN
                )
                val extraConfigured = ServiceType.entries.filter {
                    it !in coreServices && snapshot.health[it]?.configured == true
                }
                val displayedServices = coreServices + extraConfigured

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Services",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianTokens.TextPrimary
                    )
                    if (displayedServices.size <= 4) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            displayedServices.forEach { type ->
                                val h = snapshot.health[type]
                                val online = h?.online == true
                                val configured = h?.configured == true
                                val loading = h?.loading == true
                                val dotColor = when {
                                    !configured -> ObsidianTokens.TextMuted
                                    online -> ObsidianTokens.Emerald
                                    loading -> ObsidianTokens.Cyan
                                    else -> ObsidianTokens.Rose
                                }
                                BentoCard(
                                    modifier = Modifier.weight(1f),
                                    contentPadding = 10.dp,
                                    onClick = { onOpenServiceSetup(type) }
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        ServiceBrandBadge(service = type, size = 36.dp, dimmed = !configured)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (type == ServiceType.QBITTORRENT) "qBit" else type.label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = ObsidianTokens.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            StatusDot(color = dotColor, size = 5.dp)
                                            TabularText(
                                                text = when {
                                                    !configured -> "Off"
                                                    loading -> "…"
                                                    online && h?.latencyMs != null -> "${h.latencyMs}ms"
                                                    online -> "OK"
                                                    else -> "Err"
                                                },
                                                style = TextStyle(fontSize = 9.5.sp, color = ObsidianTokens.TextMuted)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(displayedServices, key = { it.name }) { type ->
                                val h = snapshot.health[type]
                                val online = h?.online == true
                                val configured = h?.configured == true
                                val loading = h?.loading == true
                                val dotColor = when {
                                    !configured -> ObsidianTokens.TextMuted
                                    online -> ObsidianTokens.Emerald
                                    loading -> ObsidianTokens.Cyan
                                    else -> ObsidianTokens.Rose
                                }
                                BentoCard(
                                    modifier = Modifier.width(84.dp),
                                    contentPadding = 10.dp,
                                    onClick = { onOpenServiceSetup(type) }
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        ServiceBrandBadge(service = type, size = 36.dp, dimmed = !configured)
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            text = if (type == ServiceType.QBITTORRENT) "qBit" else type.label,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = ObsidianTokens.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            StatusDot(color = dotColor, size = 5.dp)
                                            TabularText(
                                                text = when {
                                                    !configured -> "Off"
                                                    loading -> "…"
                                                    online && h?.latencyMs != null -> "${h.latencyMs}ms"
                                                    online -> "OK"
                                                    else -> "Err"
                                                },
                                                style = TextStyle(fontSize = 9.5.sp, color = ObsidianTokens.TextMuted)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!hasAnyConfigured) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    BentoCard(accentGlow = ObsidianTokens.Cyan, borderColor = ObsidianTokens.Cyan.copy(alpha = 0.35f)) {
                        Text("Connect your self-hosted stack", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap any service chip inside the Hero card above to enter your Local URL, optional Tailscale/Remote URL, and API key. Everything stays encrypted on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextSecondary
                        )
                    }
                }
            }

            visibleCards.filterNot { it == CockpitCardId.HERO }.forEach { cardId ->
                when (cardId) {
                    CockpitCardId.HERO -> Unit

                    CockpitCardId.JELLYFIN_STORAGE -> {
                        // Balanced 2-column Bento row: Jellyfin Pulse + Storage Overview
                        item(key = "card_jf_storage") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(IntrinsicSize.Max),
                                horizontalArrangement = Arrangement.spacedBy(ObsidianTokens.GridGap)
                            ) {
                                // Jellyfin Pulse Tile
                                BentoCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    accentGlow = ObsidianTokens.Violet,
                                    onClick = { showJellyfinSheet = true }
                                ) {
                                    Text("JELLYFIN", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Violet)
                                    Spacer(Modifier.height(6.dp))
                                    TabularText(
                                        text = "${snapshot.jellyfinPulse.activeStreams}",
                                        style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = ObsidianTokens.TextPrimary)
                                    )
                                    Text(
                                        text = if (snapshot.jellyfinPulse.activeStreams == 1) "active stream" else "active streams",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ObsidianTokens.TextSecondary
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Spacer(Modifier.height(6.dp))
                                    val firstResume = snapshot.jellyfinPulse.resumeItems.firstOrNull()
                                    if (firstResume != null) {
                                        Text(
                                            text = "▶ ${firstResume.title}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.Violet,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                    }
                                    TabularText(
                                        text = "${snapshot.jellyfinPulse.movieCount} movies • ${snapshot.jellyfinPulse.seriesCount} shows",
                                        style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextMuted),
                                        maxLines = 1
                                    )
                                }

                                // Primary Disk Tile
                                val worstDisk = snapshot.disks.minByOrNull { it.freeFraction }
                                val diskAccent = when (worstDisk?.warningLevel) {
                                    DiskWarningLevel.CRITICAL -> ObsidianTokens.Rose
                                    DiskWarningLevel.LOW -> ObsidianTokens.Amber
                                    else -> ObsidianTokens.Emerald
                                }
                                BentoCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    accentGlow = if (worstDisk != null) diskAccent else null
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Storage, contentDescription = null, tint = diskAccent, modifier = Modifier.size(13.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("STORAGE", style = MaterialTheme.typography.labelSmall, color = diskAccent)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    if (worstDisk == null) {
                                        Text(
                                            text = "No drives reported",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ObsidianTokens.TextMuted
                                        )
                                    } else {
                                        TabularText(
                                            text = "${(worstDisk.freeFraction * 100).toInt()}%",
                                            style = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = ObsidianTokens.TextPrimary)
                                        )
                                        Text(
                                            text = "${Formatters.bytes(worstDisk.freeBytes)} free",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = diskAccent
                                        )
                                        Spacer(Modifier.weight(1f))
                                        Spacer(Modifier.height(6.dp))
                                        BentoProgressBar(progress = worstDisk.usedFraction, color = diskAccent, height = 5.dp)
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${worstDisk.label} (${snapshot.disks.size} mounts)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.TextMuted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.HEALTH_CHECKS -> {
                        if (snapshot.healthChecks.isNotEmpty()) {
                            item(key = "card_health_checks") {
                                val hasError = snapshot.healthChecks.any { it.type.equals("error", ignoreCase = true) }
                                val accent = if (hasError) ObsidianTokens.Rose else ObsidianTokens.Amber
                                BentoCard(
                                    accentGlow = accent,
                                    borderColor = accent.copy(alpha = 0.4f)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = "System Health (${snapshot.healthChecks.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = accent
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    snapshot.healthChecks.take(4).forEachIndexed { idx, check ->
                                        val checkColor = if (check.type.equals("error", ignoreCase = true)) ObsidianTokens.Rose else ObsidianTokens.Amber
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            StatusDot(color = checkColor, size = 6.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${check.source.label} • ${check.type.replaceFirstChar { it.uppercase() }}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = checkColor
                                                )
                                                Text(
                                                    text = check.message,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ObsidianTokens.TextPrimary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (idx < snapshot.healthChecks.lastIndex && idx < 3) Spacer(Modifier.height(6.dp))
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.QUEUE_WARNINGS -> {
                        if (snapshot.queueWarnings.isNotEmpty()) {
                            item(key = "card_queue_warnings") {
                                BentoCard(
                                    accentGlow = ObsidianTokens.Amber,
                                    borderColor = ObsidianTokens.Amber.copy(alpha = 0.45f)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Warning, contentDescription = null, tint = ObsidianTokens.Amber, modifier = Modifier.size(16.dp))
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
                                            Row {
                                                IconButton(
                                                    onClick = { onManualImportQueueWarning(warn) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Rounded.FileDownload, contentDescription = "Manual Import", tint = ObsidianTokens.Emerald, modifier = Modifier.size(16.dp))
                                                }
                                                IconButton(
                                                    onClick = { onImportQueueWarning(warn.source) },
                                                    modifier = Modifier.size(32.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Refresh, contentDescription = "Retry Import", tint = ObsidianTokens.Cyan, modifier = Modifier.size(16.dp))
                                                }
                                                if (warn.id > 0) {
                                                    IconButton(
                                                        onClick = { onRemoveQueueWarning(warn) },
                                                        modifier = Modifier.size(32.dp)
                                                    ) {
                                                        Icon(Icons.Rounded.Delete, contentDescription = "Remove & Blocklist", tint = ObsidianTokens.Rose, modifier = Modifier.size(16.dp))
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.height(4.dp))
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.CALENDAR -> {
                        if (snapshot.calendar.isNotEmpty()) {
                            item(key = "card_calendar") {
                                BentoCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = ObsidianTokens.Cyan, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("UPCOMING (7 DAYS)", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                                        }
                                        Surface(
                                            onClick = {
                                                onLoadMonthCalendar()
                                                showMonthCalendar = true
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            color = ObsidianTokens.CyanDim,
                                            border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "Month / .ics",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ObsidianTokens.Cyan,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    snapshot.calendar.forEachIndexed { idx, entry ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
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
                                        if (idx < snapshot.calendar.lastIndex) Spacer(Modifier.height(6.dp))
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.PROWLARR -> {
                        if (snapshot.health[ServiceType.PROWLARR]?.configured == true) {
                            item(key = "card_prowlarr") {
                                val pr = snapshot.prowlarrHealth
                                val accent = if (pr.failingNames.isEmpty()) ObsidianTokens.Emerald else ObsidianTokens.Amber
                                BentoCard(accentGlow = if (pr.failingNames.isNotEmpty()) accent else null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("PROWLARR INDEXERS", style = MaterialTheme.typography.labelSmall, color = accent)
                                            Spacer(Modifier.height(4.dp))
                                            TabularText(
                                                text = "${pr.healthyIndexers}/${pr.totalIndexers} healthy" +
                                                    if (pr.failingNames.isNotEmpty()) " • ${pr.failingNames.size} failing" else "",
                                                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.TextPrimary)
                                            )
                                            if (pr.failingNames.isNotEmpty()) {
                                                Text(
                                                    text = pr.failingNames.joinToString(", "),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = ObsidianTokens.Amber,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onTestProwlarr()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = accent.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "Test All",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = accent,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.JELLYSEERR -> {
                        val seerrCounts = snapshot.seerrCounts
                        val seerrConfigured = snapshot.health[ServiceType.JELLYSEERR]?.configured == true
                        if (snapshot.pendingRequests.isNotEmpty() || (seerrConfigured && (seerrCounts.completed > 0 || seerrCounts.available > 0 || seerrCounts.approved > 0))) {
                            item(key = "card_jellyseerr") {
                                BentoCard(accentGlow = ObsidianTokens.Violet) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "SEERR REQUESTS (${snapshot.pendingRequests.size} PENDING)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.Violet
                                        )
                                        if (seerrCounts.completed > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = ObsidianTokens.EmeraldDim,
                                                border = BorderStroke(1.dp, ObsidianTokens.Emerald.copy(alpha = 0.35f))
                                            ) {
                                                Text(
                                                    text = "${seerrCounts.completed} completed",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ObsidianTokens.Emerald,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (seerrCounts.approved > 0 || seerrCounts.available > 0) {
                                        Spacer(Modifier.height(4.dp))
                                        TabularText(
                                            text = "${seerrCounts.approved} approved • ${seerrCounts.available} available",
                                            style = TextStyle(fontSize = 10.5.sp, color = ObsidianTokens.TextMuted)
                                        )
                                    }
                                    if (snapshot.pendingRequests.isNotEmpty()) {
                                        Spacer(Modifier.height(8.dp))
                                        snapshot.pendingRequests.take(4).forEachIndexed { idx, req ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(req.title, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    Text("by ${req.requestedBy}", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                                                }
                                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Surface(
                                                        onClick = {
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onApproveRequest(req)
                                                        },
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = ObsidianTokens.EmeraldDim,
                                                        border = BorderStroke(1.dp, ObsidianTokens.Emerald.copy(alpha = 0.35f))
                                                    ) {
                                                        Text("Approve", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Emerald, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                                                    }
                                                    Surface(
                                                        onClick = {
                                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onDeclineRequest(req)
                                                        },
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = ObsidianTokens.RoseDim,
                                                        border = BorderStroke(1.dp, ObsidianTokens.Rose.copy(alpha = 0.35f))
                                                    ) {
                                                        Text("Decline", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Rose, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                                                    }
                                                }
                                            }
                                            if (idx < snapshot.pendingRequests.lastIndex) Spacer(Modifier.height(6.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.BAZARR -> {
                        if (snapshot.health[ServiceType.BAZARR]?.configured == true) {
                            item(key = "card_bazarr") {
                                val bz = snapshot.bazarrStatus
                                val totalMissing = bz.missingEpisodes + bz.missingMovies
                                val accent = if (totalMissing == 0) ObsidianTokens.Emerald else ObsidianTokens.Amber
                                BentoCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("BAZARR SUBTITLES", style = MaterialTheme.typography.labelSmall, color = accent)
                                            Spacer(Modifier.height(4.dp))
                                            TabularText(
                                                text = "${bz.missingEpisodes} ep • ${bz.missingMovies} movie missing",
                                                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.TextPrimary)
                                            )
                                        }
                                        Surface(
                                            onClick = {
                                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onSearchBazarrMissing()
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = accent.copy(alpha = 0.16f),
                                            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
                                        ) {
                                            Text("Search", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = accent, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.ROMARR -> {
                        val romHealth = snapshot.health[ServiceType.ROMARR]
                        if (romHealth?.configured == true) {
                            item(key = "card_romarr") {
                                val rs = snapshot.romarrStatus
                                val online = romHealth.online
                                val accent = if (online) ObsidianTokens.Emerald else ObsidianTokens.Rose
                                BentoCard(accentGlow = accent) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text("ROMARR GAMES", style = MaterialTheme.typography.labelSmall, color = accent)
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = ObsidianTokens.VioletDim,
                                                    border = BorderStroke(1.dp, ObsidianTokens.Violet.copy(alpha = 0.35f))
                                                ) {
                                                    Text("BETA", fontSize = 8.sp, fontWeight = FontWeight.Bold, color = ObsidianTokens.Violet, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                                                }
                                            }
                                            Spacer(Modifier.height(4.dp))
                                            val speedText = if (rs.dlSpeedBytesPerSec > 0L) " • ${Formatters.speed(rs.dlSpeedBytesPerSec)}" else ""
                                            TabularText(
                                                text = if (online) {
                                                    "${rs.queueCount} queue • ${rs.wantedCount} wanted • ${rs.gamesCount} games$speedText"
                                                } else {
                                                    romHealth.error ?: "Offline"
                                                },
                                                style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.TextPrimary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.LIDARR_READARR -> {
                        val lidConfigured = snapshot.health[ServiceType.LIDARR]?.configured == true
                        val rdConfigured = snapshot.health[ServiceType.READARR]?.configured == true
                        if (lidConfigured || rdConfigured) {
                            item(key = "card_lidarr_readarr") {
                                BentoCard {
                                    Text("MUSIC & BOOKS", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                                    Spacer(Modifier.height(6.dp))
                                    if (lidConfigured) {
                                        val s = snapshot.lidarrSummary
                                        val free = if (s.diskFreeBytes > 0L) " • ${Formatters.bytes(s.diskFreeBytes)} free" else ""
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Lidarr", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Emerald)
                                            TabularText(
                                                text = "${s.totalItems} artists • ${s.wantedCount} wanted • ${s.queueCount} queue$free",
                                                style = TextStyle(fontSize = 11.sp, color = ObsidianTokens.TextSecondary)
                                            )
                                        }
                                    }
                                    if (lidConfigured && rdConfigured) Spacer(Modifier.height(6.dp))
                                    if (rdConfigured) {
                                        val s = snapshot.readarrSummary
                                        val free = if (s.diskFreeBytes > 0L) " • ${Formatters.bytes(s.diskFreeBytes)} free" else ""
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Readarr", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Cyan)
                                            TabularText(
                                                text = "${s.totalItems} authors • ${s.wantedCount} wanted • ${s.queueCount} queue$free",
                                                style = TextStyle(fontSize = 11.sp, color = ObsidianTokens.TextSecondary)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.HISTORY -> {
                        if (snapshot.history.isNotEmpty()) {
                            item(key = "card_history") {
                                BentoCard {
                                    Text("RECENT ACTIVITY", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                                    Spacer(Modifier.height(8.dp))
                                    snapshot.history.take(5).forEachIndexed { idx, ev ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(ev.title, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text("${ev.source.label} • ${ev.eventType}", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            TabularText(text = ev.date, style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextSecondary))
                                        }
                                        if (idx < snapshot.history.lastIndex && idx < 4) Spacer(Modifier.height(6.dp))
                                    }
                                }
                            }
                        }
                    }

                    CockpitCardId.LIVE_QUEUE -> {
                        item(key = "card_live_queue") {
                            val activeDlCount = snapshot.torrents.count { it.isActivelyDownloading }
                            BentoCard(onClick = onOpenQueue) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("LIVE QUEUE", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                                    TabularText(
                                        text = if (activeDlCount > 0) "$activeDlCount active • ${snapshot.torrents.size} total"
                                        else "${snapshot.torrents.size} total • Tap to manage",
                                        style = TextStyle(fontSize = 10.sp, color = if (activeDlCount > 0) ObsidianTokens.Cyan else ObsidianTokens.TextMuted)
                                    )
                                }
                                Spacer(Modifier.height(10.dp))
                                val preview = prioritizeCockpitQueue(snapshot.torrents, 4)
                                if (preview.isEmpty()) {
                                    Text(
                                        text = if (snapshot.health[ServiceType.QBITTORRENT]?.loading == true) "Syncing qBittorrent queue…"
                                        else "No active torrents reported.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ObsidianTokens.TextMuted
                                    )
                                } else {
                                    preview.forEachIndexed { idx, torrent ->
                                        CompactTorrentRow(torrent = torrent, onTogglePause = { onToggleTorrentPause(torrent) })
                                        if (idx < preview.lastIndex) Spacer(Modifier.height(10.dp))
                                    }
                                }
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
            jellyfinBaseUrl = jellyfinBaseUrl,
            onOpenJellyfin = { itemId -> onOpenJellyfin(itemId, null, null) },
            onScanLibrary = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onScanJellyfin()
            },
            onControlSession = { id, stop ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onControlJellyfinSession(id, stop)
            },
            onSendMessage = { id, text ->
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSendJellyfinMessage(id, text)
            },
            onDismiss = { showJellyfinSheet = false }
        )
    }

    if (showMonthCalendar) {
        CalendarMonthSheet(
            entries = monthCalendar.ifEmpty { snapshot.calendar },
            onDismiss = { showMonthCalendar = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun JellyfinDetailsSheet(
    pulse: JellyfinPulse,
    jellyfinBaseUrl: String = "",
    onOpenJellyfin: (String?) -> Unit = {},
    onScanLibrary: () -> Unit,
    onControlSession: (String, Boolean) -> Unit,
    onSendMessage: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val normalizedJf = remember(jellyfinBaseUrl) { jellyfinBaseUrl.trim().trimEnd('/') }
    fun openJellyfinItem(itemId: String?) {
        if (normalizedJf.isBlank()) return
        onOpenJellyfin(itemId)
    }
    var messageTargetSessionId by remember { mutableStateOf<String?>(null) }
    var messageText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianTokens.CardSurfaceSolid) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Jellyfin Pulse", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                Surface(
                    onClick = onScanLibrary,
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianTokens.VioletDim,
                    border = BorderStroke(1.dp, ObsidianTokens.Violet.copy(alpha = 0.35f))
                ) {
                    Text(
                        text = "Scan Library",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ObsidianTokens.Violet,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            TabularText(
                text = "${pulse.movieCount} Movies • ${pulse.seriesCount} Series • ${pulse.episodeCount} Episodes",
                style = TextStyle(fontSize = 12.sp, color = ObsidianTokens.TextSecondary)
            )
            if (pulse.sessions.isEmpty()) {
                BentoCard {
                    Text("No active playback sessions right now.", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextMuted)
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
                            text = buildString {
                                append("${session.userName} • ${session.client} (${session.deviceName})")
                                if (!session.playMethod.isNullOrBlank()) append(" • ${session.playMethod}")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (session.progress != null) {
                            Spacer(Modifier.height(8.dp))
                            BentoProgressBar(progress = session.progress, color = ObsidianTokens.Violet)
                            Spacer(Modifier.height(2.dp))
                            TabularText(
                                text = "${(session.progress * 100).toInt()}% watched",
                                style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextMuted)
                            )
                        }
                        if (session.id.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    onClick = { onControlSession(session.id, false) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = ObsidianTokens.CyanDim,
                                    border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = if (session.isPaused) "Resume" else "Pause",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ObsidianTokens.Cyan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    onClick = { onControlSession(session.id, true) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = ObsidianTokens.RoseDim,
                                    border = BorderStroke(1.dp, ObsidianTokens.Rose.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "Stop",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ObsidianTokens.Rose,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                                Surface(
                                    onClick = {
                                        messageText = ""
                                        messageTargetSessionId = session.id
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    color = ObsidianTokens.VioletDim,
                                    border = BorderStroke(1.dp, ObsidianTokens.Violet.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "Message",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ObsidianTokens.Violet,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (pulse.resumeItems.isNotEmpty()) {
                Text("CONTINUE WATCHING & NEXT UP", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pulse.resumeItems.take(5).forEach { r ->
                        BentoCard(
                            contentPadding = 10.dp,
                            accentGlow = if (r.isNextUp) ObsidianTokens.Emerald else ObsidianTokens.Cyan,
                            onClick = if (normalizedJf.isNotBlank()) ({ openJellyfinItem(r.id) }) else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = r.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ObsidianTokens.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = r.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianTokens.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (normalizedJf.isNotBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = "Open in Jellyfin",
                                        tint = if (r.isNextUp) ObsidianTokens.Emerald else ObsidianTokens.Cyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            if (r.progress != null && r.progress > 0f) {
                                Spacer(Modifier.height(6.dp))
                                BentoProgressBar(progress = r.progress, color = ObsidianTokens.Cyan, height = 4.dp)
                            }
                        }
                    }
                }
            }

            if (pulse.recentlyAdded.isNotEmpty()) {
                Text("RECENTLY ADDED", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Emerald)
                BentoCard {
                    pulse.recentlyAdded.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (normalizedJf.isNotBlank() && !item.id.isNullOrBlank()) {
                                        Modifier.clickable { openJellyfinItem(item.id) }
                                    } else Modifier
                                )
                                .padding(vertical = 2.dp),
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(item.type, style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                                if (normalizedJf.isNotBlank() && !item.id.isNullOrBlank()) {
                                    Icon(
                                        imageVector = Icons.Rounded.OpenInNew,
                                        contentDescription = "Open in Jellyfin",
                                        tint = ObsidianTokens.Emerald,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                        if (idx < pulse.recentlyAdded.lastIndex) Spacer(Modifier.height(6.dp))
                    }
                }
            }
        }
    }

    val targetId = messageTargetSessionId
    if (targetId != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { messageTargetSessionId = null },
            containerColor = ObsidianTokens.CardSurfaceSolid,
            title = { Text("Send Message to Stream", color = ObsidianTokens.TextPrimary) },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = messageText,
                    onValueChange = { messageText = it },
                    label = { Text("Message") },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        onSendMessage(targetId, messageText)
                        messageTargetSessionId = null
                    }
                ) {
                    Text("Send", color = ObsidianTokens.Violet, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { messageTargetSessionId = null }) {
                    Text("Cancel", color = ObsidianTokens.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun CompactTorrentRow(torrent: TorrentItem, onTogglePause: () -> Unit) {
    val barColor = when {
        torrent.isPaused -> ObsidianTokens.TextMuted
        torrent.isStalled -> ObsidianTokens.Amber
        torrent.progress >= 1f -> ObsidianTokens.Emerald
        else -> ObsidianTokens.Cyan
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .padding(vertical = 2.dp),
            shape = RoundedCornerShape(3.dp),
            color = barColor
        ) {}
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = torrent.name,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = ObsidianTokens.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TabularText(
                            text = "${(torrent.progress * 100).toInt()}% • ${Formatters.speed(torrent.dlSpeed)}",
                            style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextSecondary)
                        )
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = ObsidianTokens.Surface,
                            border = BorderStroke(1.dp, ObsidianTokens.CardBorder)
                        ) {
                            TabularText(
                                text = "ETA ${Formatters.eta(torrent.etaSeconds)}",
                                style = TextStyle(fontSize = 9.sp, color = ObsidianTokens.TextMuted),
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                            )
                        }
                    }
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
}

private fun downsampleSeries(samples: List<Long>, maxPoints: Int): List<Long> {
    if (samples.size <= maxPoints || maxPoints < 2) return samples
    val bucket = samples.size.toDouble() / maxPoints.toDouble()
    return List(maxPoints) { i ->
        val start = (i * bucket).toInt().coerceIn(0, samples.lastIndex)
        val end = ((i + 1) * bucket).toInt().coerceIn(start + 1, samples.size)
        samples.subList(start, end).maxOrNull() ?: 0L
    }
}
