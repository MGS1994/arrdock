package io.github.arrdock.ui.queue

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.design.BentoCard
import io.github.arrdock.core.design.BentoProgressBar
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.design.TabularText
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.GlobalSpeedLimits
import io.github.arrdock.core.model.QueueSwipeAction
import io.github.arrdock.core.model.TorrentDetails
import io.github.arrdock.core.model.TorrentItem

private enum class QueueFilter(val label: String) {
    ALL("All"),
    DOWNLOADING("Downloading"),
    SEEDING("Seeding"),
    PAUSED("Paused"),
    STALLED("Stalled")
}

private enum class QueueSort(val label: String) {
    SPEED("Speed"),
    PROGRESS("Progress"),
    NAME("Name"),
    ETA("ETA"),
    SIZE("Size"),
    RATIO("Ratio")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(
    torrents: List<TorrentItem>,
    isConfigured: Boolean = true,
    allPaused: Boolean = false,
    isManualRefreshing: Boolean = false,
    torrentDetails: TorrentDetails? = null,
    isLoadingTorrentDetails: Boolean = false,
    swipeLeftAction: QueueSwipeAction = QueueSwipeAction.DELETE,
    swipeRightAction: QueueSwipeAction = QueueSwipeAction.PAUSE_RESUME,
    globalLimits: GlobalSpeedLimits = GlobalSpeedLimits(),
    onLoadGlobalLimits: () -> Unit = {},
    onSetGlobalDlLimit: (Long) -> Unit = {},
    onSetGlobalUlLimit: (Long) -> Unit = {},
    onRefresh: () -> Unit = {},
    onConfigureQbit: () -> Unit = {},
    onTogglePauseAll: () -> Unit = {},
    onReannounceStalled: () -> Unit = {},
    onTogglePause: (TorrentItem) -> Unit,
    onReannounce: (TorrentItem) -> Unit,
    onDelete: (TorrentItem, Boolean) -> Unit,
    onOpenTorrentDetails: (TorrentItem) -> Unit = {},
    onDismissTorrentDetails: () -> Unit = {},
    onToggleSequential: (String) -> Unit = {},
    onSetDlLimit: (String, Long) -> Unit = { _, _ -> },
    onSetUlLimit: (String, Long) -> Unit = { _, _ -> },
    onSetCategory: (String, String) -> Unit = { _, _ -> },
    onSetLocation: (String, String) -> Unit = { _, _ -> },
    onBatchPause: (Set<String>, Boolean) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var filter by remember { mutableStateOf(QueueFilter.ALL) }
    var sort by remember { mutableStateOf(QueueSort.SPEED) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedHashes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showLimitsSheet by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TorrentItem?>(null) }
    var selectedTorrent by remember { mutableStateOf<TorrentItem?>(null) }

    val categories = remember(torrents) {
        torrents.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val stalledCount = remember(torrents) { torrents.count { it.isStalled } }

    val filtered = remember(torrents, filter, sort, searchQuery, selectedCategory) {
        val base = when (filter) {
            QueueFilter.ALL -> torrents
            QueueFilter.DOWNLOADING -> torrents.filter { it.isDownloading }
            QueueFilter.SEEDING -> torrents.filter { it.isSeeding }
            QueueFilter.PAUSED -> torrents.filter { it.isPaused }
            QueueFilter.STALLED -> torrents.filter { it.isStalled }
        }
        val byCat = if (selectedCategory.isNullOrBlank()) base else base.filter { it.category == selectedCategory }
        val searched = if (searchQuery.isBlank()) {
            byCat
        } else {
            val q = searchQuery.trim()
            byCat.filter { it.name.contains(q, ignoreCase = true) }
        }
        when (sort) {
            QueueSort.SPEED -> searched.sortedByDescending { it.dlSpeed + it.ulSpeed }
            QueueSort.PROGRESS -> searched.sortedByDescending { it.progress }
            QueueSort.NAME -> searched.sortedBy { it.name.lowercase() }
            QueueSort.ETA -> searched.sortedBy { if (it.etaSeconds <= 0L) Long.MAX_VALUE else it.etaSeconds }
            QueueSort.SIZE -> searched.sortedByDescending { it.sizeBytes }
            QueueSort.RATIO -> searched.sortedByDescending { it.ratio }
        }
    }

    val activeFilterLabel = remember(filter, sort, selectedCategory) {
        listOfNotNull(
            filter.takeIf { it != QueueFilter.ALL }?.label,
            sort.takeIf { it != QueueSort.SPEED }?.label,
            selectedCategory?.takeIf { it.isNotBlank() }
        ).joinToString(" • ").ifBlank { null }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = ObsidianTokens.ScreenPadding, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Download Queue", style = MaterialTheme.typography.headlineSmall)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isConfigured) {
                        Surface(
                            onClick = {
                                onLoadGlobalLimits()
                                showLimitsSheet = true
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianTokens.CyanDim,
                            border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "Limits & Ratios",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ObsidianTokens.Cyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    TabularText(
                        text = "${filtered.size}/${torrents.size}",
                        style = TextStyle(fontSize = 12.sp, color = ObsidianTokens.TextMuted)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianTokens.CardSurfaceSolid,
                    border = BorderStroke(1.dp, ObsidianTokens.CardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = ObsidianTokens.Cyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (searchQuery.isEmpty()) {
                                Text(
                                    text = "Search queue…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ObsidianTokens.TextMuted,
                                    maxLines = 1
                                )
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(fontSize = 13.sp, color = ObsidianTokens.TextPrimary),
                                cursorBrush = SolidColor(ObsidianTokens.Cyan),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }, modifier = Modifier.size(24.dp)) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear",
                                    tint = ObsidianTokens.TextMuted,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
                val filterActive = showFilters || activeFilterLabel != null
                Surface(
                    onClick = { showFilters = !showFilters },
                    modifier = Modifier.height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    color = if (filterActive) ObsidianTokens.CyanDim else ObsidianTokens.CardSurfaceSolid,
                    border = BorderStroke(
                        1.dp,
                        if (filterActive) ObsidianTokens.Cyan.copy(alpha = 0.4f) else ObsidianTokens.CardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Filters & Sort",
                            tint = if (filterActive) ObsidianTokens.Cyan else ObsidianTokens.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        if (!activeFilterLabel.isNullOrBlank()) {
                            Text(
                                text = activeFilterLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ObsidianTokens.Cyan,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (showFilters) {
                Spacer(Modifier.height(4.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(QueueFilter.entries) { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.CyanDim,
                                selectedLabelColor = ObsidianTokens.Cyan,
                                containerColor = ObsidianTokens.CardSurfaceSolid,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(QueueSort.entries) { s ->
                        FilterChip(
                            selected = sort == s,
                            onClick = { sort = s },
                            label = { Text("Sort: ${s.label}", fontSize = 10.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.EmeraldDim,
                                selectedLabelColor = ObsidianTokens.Emerald,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextMuted
                            )
                        )
                    }
                }

                if (categories.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { selectedCategory = null },
                                label = { Text("All cats", fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ObsidianTokens.VioletDim,
                                    selectedLabelColor = ObsidianTokens.Violet,
                                    containerColor = ObsidianTokens.Surface,
                                    labelColor = ObsidianTokens.TextMuted
                                )
                            )
                        }
                        items(categories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                                label = { Text(cat, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ObsidianTokens.VioletDim,
                                    selectedLabelColor = ObsidianTokens.Violet,
                                    containerColor = ObsidianTokens.Surface,
                                    labelColor = ObsidianTokens.TextMuted
                                )
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            if (selectedHashes.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(
                        onClick = {
                            onBatchPause(selectedHashes, true)
                            selectedHashes = emptySet()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(30.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.CyanDim,
                            contentColor = ObsidianTokens.Cyan
                        )
                    ) { Text("Pause (${selectedHashes.size})", fontSize = 10.sp) }
                    FilledTonalButton(
                        onClick = {
                            onBatchPause(selectedHashes, false)
                            selectedHashes = emptySet()
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.height(30.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.EmeraldDim,
                            contentColor = ObsidianTokens.Emerald
                        )
                    ) { Text("Resume (${selectedHashes.size})", fontSize = 10.sp) }
                    TextButton(onClick = { selectedHashes = emptySet() }, modifier = Modifier.height(30.dp)) {
                        Text("Clear", fontSize = 10.sp, color = ObsidianTokens.TextMuted)
                    }
                }
            }

            if (torrents.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = onTogglePauseAll,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (allPaused) ObsidianTokens.EmeraldDim else ObsidianTokens.CyanDim,
                            contentColor = if (allPaused) ObsidianTokens.Emerald else ObsidianTokens.Cyan
                        )
                    ) {
                        Text(if (allPaused) "Resume All" else "Pause All", fontSize = 11.sp)
                    }
                    if (stalledCount > 0) {
                        FilledTonalButton(
                            onClick = onReannounceStalled,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = ObsidianTokens.AmberDim,
                                contentColor = ObsidianTokens.Amber
                            )
                        ) {
                            Text("Reannounce Stalled ($stalledCount)", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isManualRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            if (!isConfigured) {
                BentoCard(modifier = Modifier.padding(horizontal = ObsidianTokens.ScreenPadding)) {
                    Text(
                        text = "qBittorrent is not configured yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ObsidianTokens.TextSecondary
                    )
                    Spacer(Modifier.height(10.dp))
                    FilledTonalButton(
                        onClick = onConfigureQbit,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.CyanDim,
                            contentColor = ObsidianTokens.Cyan
                        )
                    ) {
                        Text("Configure qBittorrent", fontSize = 12.sp)
                    }
                }
            } else if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = ObsidianTokens.ScreenPadding),
                    contentAlignment = Alignment.Center
                ) {
                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = 24.dp
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = ObsidianTokens.TealSurface,
                                modifier = Modifier.size(52.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        tint = ObsidianTokens.Emerald,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    torrents.isEmpty() -> "Queue is idle"
                                    searchQuery.isNotBlank() -> "No matches for \"$searchQuery\""
                                    else -> "No ${filter.label.lowercase()} torrents"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = ObsidianTokens.TextPrimary
                            )
                            Text(
                                text = "Share a magnet link or open a .torrent file to send it straight to qBittorrent.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianTokens.TextMuted,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = ObsidianTokens.ScreenPadding,
                        end = ObsidianTokens.ScreenPadding,
                        bottom = ObsidianTokens.ScreenPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.hash }) { torrent ->
                        val barColor = when {
                            torrent.isPaused -> ObsidianTokens.TextMuted
                            torrent.isStalled -> ObsidianTokens.Amber
                            torrent.progress >= 1f -> ObsidianTokens.Emerald
                            else -> ObsidianTokens.Cyan
                        }
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                val action = when (value) {
                                    SwipeToDismissBoxValue.StartToEnd -> swipeRightAction
                                    SwipeToDismissBoxValue.EndToStart -> swipeLeftAction
                                    SwipeToDismissBoxValue.Settled -> QueueSwipeAction.NONE
                                }
                                if (action != QueueSwipeAction.NONE) {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    when (action) {
                                        QueueSwipeAction.PAUSE_RESUME -> onTogglePause(torrent)
                                        QueueSwipeAction.DELETE -> pendingDelete = torrent
                                        QueueSwipeAction.REANNOUNCE -> onReannounce(torrent)
                                        QueueSwipeAction.NONE -> Unit
                                    }
                                }
                                false // Always snap back smoothly; Delete waits for confirmation.
                            }
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = swipeRightAction != QueueSwipeAction.NONE,
                            enableDismissFromEndToStart = swipeLeftAction != QueueSwipeAction.NONE,
                            backgroundContent = {
                                val dir = dismissState.dismissDirection
                                val action = when (dir) {
                                    SwipeToDismissBoxValue.StartToEnd -> swipeRightAction
                                    SwipeToDismissBoxValue.EndToStart -> swipeLeftAction
                                    else -> QueueSwipeAction.NONE
                                }
                                val bgColor = when (action) {
                                    QueueSwipeAction.DELETE -> ObsidianTokens.RoseDim
                                    QueueSwipeAction.PAUSE_RESUME -> if (torrent.isPaused) ObsidianTokens.EmeraldDim else ObsidianTokens.CyanDim
                                    QueueSwipeAction.REANNOUNCE -> ObsidianTokens.AmberDim
                                    QueueSwipeAction.NONE -> androidx.compose.ui.graphics.Color.Transparent
                                }
                                val fgColor = when (action) {
                                    QueueSwipeAction.DELETE -> ObsidianTokens.Rose
                                    QueueSwipeAction.PAUSE_RESUME -> if (torrent.isPaused) ObsidianTokens.Emerald else ObsidianTokens.Cyan
                                    QueueSwipeAction.REANNOUNCE -> ObsidianTokens.Amber
                                    QueueSwipeAction.NONE -> ObsidianTokens.TextMuted
                                }
                                val align = if (dir == SwipeToDismissBoxValue.StartToEnd) Alignment.CenterStart else Alignment.CenterEnd
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(bgColor)
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = align
                                ) {
                                    if (action != QueueSwipeAction.NONE) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = when (action) {
                                                    QueueSwipeAction.DELETE -> Icons.Rounded.Delete
                                                    QueueSwipeAction.PAUSE_RESUME -> if (torrent.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause
                                                    QueueSwipeAction.REANNOUNCE -> Icons.Rounded.Refresh
                                                    QueueSwipeAction.NONE -> Icons.Rounded.Pause
                                                },
                                                contentDescription = action.label,
                                                tint = fgColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (action == QueueSwipeAction.PAUSE_RESUME) {
                                                    if (torrent.isPaused) "Resume" else "Pause"
                                                } else action.label,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = fgColor
                                            )
                                        }
                                    }
                                }
                            }
                        ) {
                            val pulseAlpha = if (torrent.isDownloading) {
                                val inf = rememberInfiniteTransition(label = "rail_pulse")
                                val animated by inf.animateFloat(
                                    initialValue = 0.50f,
                                    targetValue = 1.0f,
                                    animationSpec = infiniteRepeatable(
                                        animation = tween(900),
                                        repeatMode = RepeatMode.Reverse
                                    ),
                                    label = "rail_alpha"
                                )
                                animated
                            } else 1f
                            BentoCard(
                                contentPadding = 0.dp,
                                accentGlow = if (torrent.isDownloading || torrent.isStalled) barColor else null,
                                onClick = {
                                    selectedTorrent = torrent
                                    onOpenTorrentDetails(torrent)
                                }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(androidx.compose.foundation.layout.IntrinsicSize.Min)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .fillMaxHeight()
                                            .background(barColor.copy(alpha = pulseAlpha))
                                    )
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(horizontal = 12.dp, vertical = 11.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val isSelected = torrent.hash in selectedHashes
                                            IconButton(
                                                onClick = {
                                                    selectedHashes = if (isSelected) selectedHashes - torrent.hash else selectedHashes + torrent.hash
                                                },
                                                modifier = Modifier.size(26.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                    contentDescription = "Select torrent",
                                                    tint = if (isSelected) ObsidianTokens.Cyan else ObsidianTokens.TextMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            Text(
                                                text = torrent.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ObsidianTokens.TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = barColor.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, barColor.copy(alpha = 0.35f))
                                            ) {
                                                TabularText(
                                                    text = "${(torrent.progress * 100).toInt()}%",
                                                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = barColor),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        BentoProgressBar(progress = torrent.progress, color = barColor, height = 5.dp)
                                        Spacer(Modifier.height(7.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                                    TabularText(
                                                        text = Formatters.bytes(torrent.sizeBytes),
                                                        style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextSecondary)
                                                    )
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = ObsidianTokens.Surface,
                                                        border = BorderStroke(1.dp, ObsidianTokens.CardBorder)
                                                    ) {
                                                        TabularText(
                                                            text = "ETA ${Formatters.eta(torrent.etaSeconds)}",
                                                            style = TextStyle(fontSize = 9.sp, color = ObsidianTokens.TextSecondary),
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                    Surface(
                                                        shape = RoundedCornerShape(5.dp),
                                                        color = if (torrent.ratio >= 1.0) ObsidianTokens.EmeraldDim else ObsidianTokens.Surface,
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (torrent.ratio >= 1.0) ObsidianTokens.Emerald.copy(alpha = 0.35f) else ObsidianTokens.CardBorder
                                                        )
                                                    ) {
                                                        TabularText(
                                                            text = "R ${String.format("%.2f", torrent.ratio)}",
                                                            style = TextStyle(
                                                                fontSize = 9.sp,
                                                                color = if (torrent.ratio >= 1.0) ObsidianTokens.Emerald else ObsidianTokens.TextMuted
                                                            ),
                                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                                TabularText(
                                                    text = "↓ ${Formatters.speed(torrent.dlSpeed)}  ↑ ${Formatters.speed(torrent.ulSpeed)}",
                                                    style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextMuted)
                                                )
                                            }
                                            Row {
                                                IconButton(onClick = { onTogglePause(torrent) }, modifier = Modifier.size(32.dp)) {
                                                    Icon(
                                                        imageVector = if (torrent.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                                        contentDescription = if (torrent.isPaused) "Resume" else "Pause",
                                                        tint = barColor,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                IconButton(onClick = { onReannounce(torrent) }, modifier = Modifier.size(32.dp)) {
                                                    Icon(
                                                        Icons.Rounded.Refresh,
                                                        contentDescription = "Reannounce",
                                                        tint = ObsidianTokens.TextSecondary,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                                IconButton(onClick = { pendingDelete = torrent }, modifier = Modifier.size(32.dp)) {
                                                    Icon(
                                                        Icons.Rounded.Delete,
                                                        contentDescription = "Remove",
                                                        tint = ObsidianTokens.Rose,
                                                        modifier = Modifier.size(17.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLimitsSheet) {
        val categorySummaries = remember(torrents) {
            torrents
                .groupBy { it.category.ifBlank { "Uncategorized" } }
                .entries
                .sortedByDescending { (_, list) -> list.sumOf { it.sizeBytes } }
                .map { (cat, list) ->
                    val totalSize = list.sumOf { it.sizeBytes }
                    val avgRatio = if (list.isEmpty()) 0.0 else list.sumOf { it.ratio } / list.size
                    Triple(cat, list.size to totalSize, avgRatio)
                }
        }
        val speedPresets = listOf(
            0L to "∞",
            1L * 1024 * 1024 to "1 MB/s",
            5L * 1024 * 1024 to "5 MB/s",
            10L * 1024 * 1024 to "10 MB/s",
            25L * 1024 * 1024 to "25 MB/s"
        )
        ModalBottomSheet(
            onDismissRequest = { showLimitsSheet = false },
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Global Limits & Ratios", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                Text("GLOBAL DOWNLOAD LIMIT", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(speedPresets) { (limit, label) ->
                        FilterChip(
                            selected = globalLimits.dlLimitBytesPerSec == limit,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetGlobalDlLimit(limit)
                            },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.CyanDim,
                                selectedLabelColor = ObsidianTokens.Cyan,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
                Text("GLOBAL UPLOAD LIMIT", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(speedPresets) { (limit, label) ->
                        FilterChip(
                            selected = globalLimits.ulLimitBytesPerSec == limit,
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetGlobalUlLimit(limit)
                            },
                            label = { Text(label, fontSize = 11.sp) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.EmeraldDim,
                                selectedLabelColor = ObsidianTokens.Emerald,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
                Text("SHARE RATIO BY CATEGORY", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                if (categorySummaries.isEmpty()) {
                    Text(
                        text = "No torrents currently loaded.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextMuted
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        categorySummaries.forEach { (cat, countSize, avgRatio) ->
                            BentoCard(contentPadding = 10.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = cat,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ObsidianTokens.TextPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        TabularText(
                                            text = "${countSize.first} torrent(s) • ${Formatters.bytes(countSize.second)}",
                                            style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextMuted)
                                        )
                                    }
                                    TabularText(
                                        text = "Ratio ${String.format("%.2f", avgRatio)}",
                                        style = TextStyle(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (avgRatio >= 1.0) ObsidianTokens.Emerald else ObsidianTokens.Amber
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = ObsidianTokens.CardSurfaceSolid,
            title = { Text("Remove torrent?", color = ObsidianTokens.TextPrimary) },
            text = {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete(item, false)
                    pendingDelete = null
                }) {
                    Text("Keep Files", color = ObsidianTokens.Cyan)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onDelete(item, true)
                    pendingDelete = null
                }) {
                    Text("Delete Files", color = ObsidianTokens.Rose)
                }
            }
        )
    }

    selectedTorrent?.let { item ->
        val details = torrentDetails?.takeIf { it.hash == item.hash }
        ModalBottomSheet(
            onDismissRequest = {
                selectedTorrent = null
                onDismissTorrentDetails()
            },
            containerColor = ObsidianTokens.CardSurfaceSolid
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(item.name, style = MaterialTheme.typography.titleMedium, color = ObsidianTokens.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                TabularText(
                    text = "${(item.progress * 100).toInt()}% • ${Formatters.bytes(item.sizeBytes)} • Seeds ${item.seeds} • Peers ${item.leechers} • Ratio ${String.format("%.2f", item.ratio)}",
                    style = TextStyle(fontSize = 11.sp, color = ObsidianTokens.TextSecondary)
                )
                if (isLoadingTorrentDetails) {
                    CircularProgressIndicator(color = ObsidianTokens.Cyan)
                } else if (details != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Sequential download", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary)
                        Switch(
                            checked = details.sequentialDownload,
                            onCheckedChange = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSequential(item.hash)
                            }
                        )
                    }
                    Text("DOWNLOAD LIMIT", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0L to "Unlimited", 512 * 1024L to "512 KB/s", 2 * 1024 * 1024L to "2 MB/s", 5 * 1024 * 1024L to "5 MB/s").forEach { (limit, label) ->
                            FilterChip(
                                selected = details.dlLimitBytesPerSec == limit,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetDlLimit(item.hash, limit)
                                },
                                label = { Text(label, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ObsidianTokens.CyanDim,
                                    selectedLabelColor = ObsidianTokens.Cyan,
                                    containerColor = ObsidianTokens.Surface,
                                    labelColor = ObsidianTokens.TextSecondary
                                )
                            )
                        }
                    }
                    if (details.trackers.isNotEmpty()) {
                        Text("TRACKERS", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                        details.trackers.take(5).forEach { t ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(t.url, style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                TabularText(
                                    text = "${t.status} • ${t.peers}p",
                                    style = TextStyle(
                                        fontSize = 10.sp,
                                        color = if (t.status == "Working") ObsidianTokens.Emerald else ObsidianTokens.Amber
                                    )
                                )
                            }
                        }
                    }

                    Text("UPLOAD LIMIT", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0L to "Unlimited", 256 * 1024L to "256 KB/s", 1024 * 1024L to "1 MB/s").forEach { (limit, label) ->
                            FilterChip(
                                selected = details.ulLimitBytesPerSec == limit,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetUlLimit(item.hash, limit)
                                },
                                label = { Text(label, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ObsidianTokens.EmeraldDim,
                                    selectedLabelColor = ObsidianTokens.Emerald,
                                    containerColor = ObsidianTokens.Surface,
                                    labelColor = ObsidianTokens.TextSecondary
                                )
                            )
                        }
                    }

                    var catInput by remember(item.hash) { mutableStateOf(item.category) }
                    var pathInput by remember(item.hash) { mutableStateOf(item.savePath) }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = catInput,
                            onValueChange = { catInput = it },
                            label = { Text("Category", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { onSetCategory(item.hash, catInput.trim()) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = ObsidianTokens.VioletDim,
                                contentColor = ObsidianTokens.Violet
                            )
                        ) { Text("Set", fontSize = 11.sp) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = pathInput,
                            onValueChange = { pathInput = it },
                            label = { Text("Save Path", fontSize = 10.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { onSetLocation(item.hash, pathInput.trim()) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = ObsidianTokens.CyanDim,
                                contentColor = ObsidianTokens.Cyan
                            )
                        ) { Text("Move", fontSize = 11.sp) }
                    }
                }
            }
        }
    }
}
