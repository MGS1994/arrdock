package io.github.arrdock.ui.cockpit

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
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
import io.github.arrdock.core.design.MinimalWaveSparkline
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.design.ServiceBrandBadge
import io.github.arrdock.core.design.SpeedSparkline
import io.github.arrdock.core.design.StatusDot
import io.github.arrdock.core.design.TabularText
import io.github.arrdock.core.media.PosterImage
import io.github.arrdock.core.media.PosterLoader
import io.github.arrdock.core.model.ArrQueueWarning
import io.github.arrdock.core.model.CalendarEntry
import io.github.arrdock.core.model.CockpitCardId
import io.github.arrdock.core.model.DiskInfo
import io.github.arrdock.core.model.DiskWarningLevel
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.JellyfinPulse
import io.github.arrdock.core.model.JellyseerrRequest
import io.github.arrdock.core.model.LibraryMovie
import io.github.arrdock.core.model.LibrarySeries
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
    posterLoader: PosterLoader? = null,
    seriesList: List<LibrarySeries> = emptyList(),
    moviesList: List<LibraryMovie> = emptyList(),
    sonarrApiKey: String? = null,
    sonarrAllowSelfSigned: Boolean = false,
    radarrApiKey: String? = null,
    radarrAllowSelfSigned: Boolean = false,
    onOpenJellyfin: (itemId: String?, title: String?, isMovie: Boolean?) -> Unit = { _, _, _ -> },
    onOpenLibrary: () -> Unit = {},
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

            // OPTION B — 1. Cinematic Hero Carousel (Up Next -> Jellyfin Live -> Continue Watching)
            item(span = { GridItemSpan(maxLineSpan) }) {
                var heroIndex by remember { mutableIntStateOf(0) }
                val firstUpcoming = snapshot.calendar.firstOrNull()
                val firstSession = snapshot.jellyfinPulse.sessions.firstOrNull()
                val firstResume = snapshot.jellyfinPulse.resumeItems.firstOrNull()

                val slideCount = buildList {
                    if (firstSession != null) add("LIVE")
                    if (firstUpcoming != null) add("UP_NEXT")
                    if (firstResume != null) add("RESUME")
                    if (isEmpty()) add("DEFAULT")
                }
                val activeSlide = slideCount[heroIndex % slideCount.size]

                val heroBg = when (activeSlide) {
                    "LIVE" -> Brush.linearGradient(
                        listOf(Color(0xFF211834), Color(0xFF10131C), Color(0xFF251A3C))
                    )
                    "RESUME" -> Brush.linearGradient(
                        listOf(Color(0xFF241C14), Color(0xFF121318), Color(0xFF261E16))
                    )
                    else -> Brush.linearGradient(
                        listOf(Color(0xFF162430), Color(0xFF0E151D), Color(0xFF1D2936))
                    )
                }
                val eyebrow = when (activeSlide) {
                    "LIVE" -> "JELLYFIN LIVE"
                    "RESUME" -> "CONTINUE WATCHING"
                    "UP_NEXT" -> "UP NEXT"
                    else -> "ARRDOCK"
                }
                val heroTitle = when (activeSlide) {
                    "LIVE" -> firstSession?.nowPlaying ?: "Active Stream"
                    "RESUME" -> firstResume?.title ?: "Jellyfin"
                    "UP_NEXT" -> firstUpcoming?.title ?: "All caught up"
                    else -> "All caught up"
                }
                val heroSub = when (activeSlide) {
                    "LIVE" -> listOfNotNull(
                        firstSession?.userName?.takeIf { it.isNotBlank() },
                        firstSession?.playMethod?.takeIf { it.isNotBlank() }
                    ).joinToString(" • ").ifBlank { "Now playing" }
                    "RESUME" -> firstResume?.subtitle?.ifBlank { "Tap to resume in Jellyfin" } ?: "Tap to resume"
                    "UP_NEXT" -> firstUpcoming?.subtitle?.ifBlank { firstUpcoming.source.label } ?: ""
                    else -> "${snapshot.jellyfinPulse.movieCount} movies • ${snapshot.jellyfinPulse.seriesCount} shows"
                }
                val heroPill = when (activeSlide) {
                    "LIVE" -> "${snapshot.jellyfinPulse.activeStreams} stream${if (snapshot.jellyfinPulse.activeStreams == 1) "" else "s"} live"
                    "RESUME" -> "Resume in Jellyfin"
                    "UP_NEXT" -> firstUpcoming?.date?.take(10)?.let { "Airs $it" } ?: "Upcoming"
                    else -> "${onlineCount}/${configuredCount.coerceAtLeast(onlineCount)} online"
                }
                val matchedSeries = remember(heroTitle, seriesList) {
                    seriesList.firstOrNull { it.title.equals(heroTitle, ignoreCase = true) || heroTitle.contains(it.title, ignoreCase = true) }
                }
                val matchedMovie = remember(heroTitle, moviesList) {
                    moviesList.firstOrNull { it.title.equals(heroTitle, ignoreCase = true) || heroTitle.contains(it.title, ignoreCase = true) }
                }
                val heroPosterUrl = matchedSeries?.posterUrl ?: matchedMovie?.posterUrl
                val heroFallbackUrl = matchedSeries?.fallbackPosterUrl ?: matchedMovie?.fallbackPosterUrl
                val heroApiKey = if (matchedSeries != null) sonarrApiKey else radarrApiKey
                val heroTls = if (matchedSeries != null) sonarrAllowSelfSigned else radarrAllowSelfSigned

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(heroBg)
                        .clickable {
                            when {
                                slideCount.size > 1 -> heroIndex = (heroIndex + 1) % slideCount.size
                                activeSlide == "UP_NEXT" -> {
                                    onLoadMonthCalendar()
                                    showMonthCalendar = true
                                }
                                activeSlide == "RESUME" && firstResume != null -> {
                                    onOpenJellyfin(firstResume.id, firstResume.title, firstResume.type.equals("Movie", ignoreCase = true))
                                }
                                activeSlide == "LIVE" -> showJellyfinSheet = true
                            }
                        }
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = eyebrow,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 1.1.sp,
                                    color = ObsidianTokens.TextSecondary
                                )
                                Text(
                                    text = heroTitle,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ObsidianTokens.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (heroSub.isNotBlank()) {
                                    Text(
                                        text = heroSub,
                                        fontSize = 12.sp,
                                        color = ObsidianTokens.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(Modifier.height(2.dp))
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = Color(0x22FFFFFF),
                                    border = BorderStroke(0.7.dp, Color(0x26FFFFFF))
                                ) {
                                    Text(
                                        text = heroPill,
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = ObsidianTokens.TextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (posterLoader != null && !heroPosterUrl.isNullOrBlank()) {
                                Spacer(Modifier.width(12.dp))
                                PosterImage(
                                    loader = posterLoader,
                                    url = heroPosterUrl,
                                    fallbackUrl = heroFallbackUrl,
                                    title = heroTitle,
                                    apiKey = heroApiKey,
                                    allowSelfSignedTls = heroTls,
                                    cornerRadius = 14.dp,
                                    modifier = Modifier
                                        .width(68.dp)
                                        .height(98.dp)
                                )
                            }
                        }
                        if (slideCount.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                slideCount.indices.forEach { idx ->
                                    val isCurrent = idx == (heroIndex % slideCount.size)
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 2.dp)
                                            .width(if (isCurrent) 16.dp else 5.dp)
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (isCurrent) Color.White.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.28f))
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // OPTION B — 2. Ultra-Sleek Unified Dual-Metric Strip (Downloads + Circular Storage Ring)
            item(span = { GridItemSpan(maxLineSpan) }) {
                val altActive = snapshot.transfer.altSpeedEnabled
                val pauseAll = !snapshot.transfer.allPaused
                val slicedDown = remember(downHistory) {
                    downsampleSeries(downHistory.takeLast(24), 24)
                }
                val worstDisk = snapshot.disks.minByOrNull { it.freeFraction }
                val diskAccent = when (worstDisk?.warningLevel) {
                    DiskWarningLevel.CRITICAL -> ObsidianTokens.Rose
                    DiskWarningLevel.LOW -> ObsidianTokens.Amber
                    else -> ObsidianTokens.Cyan
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(ObsidianTokens.CardSurfaceSolid)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Left 58%: Downloads with edge-to-edge gradient wave
                        Box(
                            modifier = Modifier
                                .weight(0.58f)
                                .fillMaxHeight()
                                .background(if (altActive) Color(0xFF231D15) else Color(0xFF131F23))
                                .clickable { onOpenQueue() }
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 10.dp, top = 11.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Downloads",
                                            fontSize = 11.sp,
                                            color = ObsidianTokens.TextSecondary
                                        )
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val activeDl = snapshot.transfer.activeDownloading
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = Color(0x1CFFFFFF)
                                            ) {
                                                Text(
                                                    text = if (activeDl > 0) "$activeDl active" else "Idle",
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = if (activeDl > 0) ObsidianTokens.Emerald else ObsidianTokens.TextSecondary,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                            Surface(
                                                onClick = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    onTogglePauseAll()
                                                },
                                                shape = CircleShape,
                                                color = Color(0x1AFFFFFF),
                                                modifier = Modifier.size(22.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (pauseAll) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                        contentDescription = if (pauseAll) "Pause" else "Resume",
                                                        tint = if (pauseAll) ObsidianTokens.TextPrimary else ObsidianTokens.Emerald,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    TabularText(
                                        text = Formatters.speed(snapshot.transfer.dlSpeedBytesPerSec),
                                        style = TextStyle(
                                            fontSize = 21.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = ObsidianTokens.TextPrimary
                                        )
                                    )
                                }
                                MinimalWaveSparkline(
                                    samples = slicedDown,
                                    accentColor = if (altActive) ObsidianTokens.Amber else ObsidianTokens.Emerald,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp)
                                )
                            }
                        }

                        // Razor-thin vertical divider
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight()
                                .background(Color(0x14FFFFFF))
                        )

                        // Right 42%: Compact Circular Storage Gauge
                        Row(
                            modifier = Modifier
                                .weight(0.42f)
                                .fillMaxHeight()
                                .padding(horizontal = 11.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            CircularStorageGauge(
                                progress = worstDisk?.usedFraction ?: 0f,
                                label = worstDisk?.let { "${(it.usedFraction * 100).toInt()}%" } ?: "—",
                                accentColor = if (worstDisk != null) diskAccent else ObsidianTokens.TextMuted,
                                size = 50.dp,
                                strokeWidth = 5.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                TabularText(
                                    text = worstDisk?.let { Formatters.bytes(it.freeBytes) } ?: "—",
                                    style = TextStyle(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianTokens.TextPrimary
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = if (snapshot.disks.size > 1) "free • ${snapshot.disks.size} drives" else "free",
                                    fontSize = 9.5.sp,
                                    color = ObsidianTokens.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // OPTION B — 3. Compact Jellyfin Continue Watching Strip (above the fold!)
            if (snapshot.health[ServiceType.JELLYFIN]?.configured == true) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val jf = snapshot.jellyfinPulse
                    val resume = jf.resumeItems.firstOrNull()
                    val matchedResumeSeries = resume?.let { r ->
                        seriesList.firstOrNull { r.title.contains(it.title, ignoreCase = true) || it.title.contains(r.title, ignoreCase = true) }
                    }
                    val matchedResumeMovie = resume?.let { r ->
                        moviesList.firstOrNull { r.title.contains(it.title, ignoreCase = true) || it.title.contains(r.title, ignoreCase = true) }
                    }
                    BentoCard(
                        onClick = { showJellyfinSheet = true },
                        contentPadding = 10.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (posterLoader != null && (matchedResumeSeries != null || matchedResumeMovie != null)) {
                                PosterImage(
                                    loader = posterLoader,
                                    url = matchedResumeSeries?.posterUrl ?: matchedResumeMovie?.posterUrl,
                                    fallbackUrl = matchedResumeSeries?.fallbackPosterUrl ?: matchedResumeMovie?.fallbackPosterUrl,
                                    title = resume?.title ?: "Jellyfin",
                                    apiKey = if (matchedResumeSeries != null) sonarrApiKey else radarrApiKey,
                                    allowSelfSignedTls = if (matchedResumeSeries != null) sonarrAllowSelfSigned else radarrAllowSelfSigned,
                                    cornerRadius = 10.dp,
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(48.dp)
                                )
                            } else {
                                ServiceBrandBadge(service = ServiceType.JELLYFIN, size = 36.dp)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "JELLYFIN • ${jf.activeStreams} STREAM${if (jf.activeStreams == 1) "" else "S"}",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.7.sp,
                                    color = ObsidianTokens.Violet
                                )
                                Text(
                                    text = resume?.title ?: "${jf.movieCount} movies • ${jf.seriesCount} shows",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ObsidianTokens.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${jf.movieCount} movies • ${jf.seriesCount} shows",
                                    fontSize = 10.5.sp,
                                    color = ObsidianTokens.TextMuted,
                                    maxLines = 1
                                )
                            }
                            Surface(
                                onClick = {
                                    if (resume != null) {
                                        onOpenJellyfin(resume.id, resume.title, resume.type.equals("Movie", ignoreCase = true))
                                    } else {
                                        showJellyfinSheet = true
                                    }
                                },
                                shape = CircleShape,
                                color = ObsidianTokens.VioletDim,
                                modifier = Modifier.size(32.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = "Open Jellyfin",
                                        tint = ObsidianTokens.Violet,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // OPTION B — 4. Services 4-Tile Row with Real Custom Vector Brand Logos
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                        ServiceBrandBadge(service = type, size = 30.dp, dimmed = !configured)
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
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            StatusDot(color = dotColor, size = 4.5.dp)
                                            TabularText(
                                                text = when {
                                                    !configured -> "Off"
                                                    loading -> "…"
                                                    online && h?.latencyMs != null -> "${h.latencyMs}ms"
                                                    online -> "OK"
                                                    else -> "Err"
                                                },
                                                style = TextStyle(fontSize = 9.sp, color = ObsidianTokens.TextMuted)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    modifier = Modifier.width(80.dp),
                                    contentPadding = 10.dp,
                                    onClick = { onOpenServiceSetup(type) }
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        ServiceBrandBadge(service = type, size = 30.dp, dimmed = !configured)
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
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            StatusDot(color = dotColor, size = 4.5.dp)
                                            TabularText(
                                                text = when {
                                                    !configured -> "Off"
                                                    loading -> "…"
                                                    online && h?.latencyMs != null -> "${h.latencyMs}ms"
                                                    online -> "OK"
                                                    else -> "Err"
                                                },
                                                style = TextStyle(fontSize = 9.sp, color = ObsidianTokens.TextMuted)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // OPTION B — 5. Library Recently Added Poster Strip
            if (posterLoader != null && (seriesList.isNotEmpty() || moviesList.isNotEmpty())) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    val previewPosters = remember(seriesList, moviesList) {
                        buildList {
                            seriesList.take(3).forEach {
                                add(Triple(it.title, it.posterUrl to it.fallbackPosterUrl, sonarrApiKey to sonarrAllowSelfSigned))
                            }
                            moviesList.take(3).forEach {
                                add(Triple(it.title, it.posterUrl to it.fallbackPosterUrl, radarrApiKey to radarrAllowSelfSigned))
                            }
                        }.take(6)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
                                Text("Library", style = MaterialTheme.typography.titleMedium, color = ObsidianTokens.TextPrimary)
                                Text("Recently Added", fontSize = 12.sp, color = ObsidianTokens.TextMuted)
                            }
                            Text(
                                text = "View all",
                                fontSize = 11.sp,
                                color = ObsidianTokens.TextSecondary,
                                modifier = Modifier.clickable { onOpenLibrary() }
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(previewPosters, key = { it.first }) { (title, urls, auth) ->
                                PosterImage(
                                    loader = posterLoader,
                                    url = urls.first,
                                    fallbackUrl = urls.second,
                                    title = title,
                                    apiKey = auth.first,
                                    allowSelfSignedTls = auth.second,
                                    cornerRadius = 16.dp,
                                    modifier = Modifier
                                        .width(104.dp)
                                        .height(142.dp)
                                        .clickable { onOpenLibrary() }
                                )
                            }
                        }
                    }
                }
            }

            if (!hasAnyConfigured) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    BentoCard(accentGlow = ObsidianTokens.Cyan) {
                        Text("Connect your self-hosted stack", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Tap any service tile above to enter your Local URL, optional Tailscale/Remote URL, and API key. Everything stays encrypted on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextSecondary
                        )
                    }
                }
            }

            visibleCards.filterNot { it == CockpitCardId.HERO || it == CockpitCardId.JELLYFIN_STORAGE }.forEach { cardId ->
                when (cardId) {
                    CockpitCardId.HERO -> Unit
                    CockpitCardId.JELLYFIN_STORAGE -> Unit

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
                                        Text(
                                            "UPCOMING · 7 DAYS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.TextSecondary
                                        )
                                        Surface(
                                            onClick = {
                                                onLoadMonthCalendar()
                                                showMonthCalendar = true
                                            },
                                            shape = RoundedCornerShape(50),
                                            color = Color(0x16FFFFFF)
                                        ) {
                                            Text(
                                                text = "Month · .ics",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = ObsidianTokens.TextPrimary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    snapshot.calendar.forEachIndexed { idx, entry ->
                                        val calSeries = seriesList.firstOrNull { entry.title.equals(it.title, ignoreCase = true) || entry.title.contains(it.title, ignoreCase = true) }
                                        val calMovie = moviesList.firstOrNull { entry.title.equals(it.title, ignoreCase = true) || entry.title.contains(it.title, ignoreCase = true) }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            if (posterLoader != null && (calSeries != null || calMovie != null)) {
                                                PosterImage(
                                                    loader = posterLoader,
                                                    url = calSeries?.posterUrl ?: calMovie?.posterUrl,
                                                    fallbackUrl = calSeries?.fallbackPosterUrl ?: calMovie?.fallbackPosterUrl,
                                                    title = entry.title,
                                                    apiKey = if (calSeries != null) sonarrApiKey else radarrApiKey,
                                                    allowSelfSignedTls = if (calSeries != null) sonarrAllowSelfSigned else radarrAllowSelfSigned,
                                                    cornerRadius = 8.dp,
                                                    modifier = Modifier
                                                        .width(30.dp)
                                                        .height(40.dp)
                                                )
                                            } else {
                                                Box(
                                                    modifier = Modifier
                                                        .width(3.dp)
                                                        .height(28.dp)
                                                        .clip(RoundedCornerShape(50))
                                                        .background(
                                                            when {
                                                                entry.hasFile -> ObsidianTokens.Emerald
                                                                entry.source == ServiceType.SONARR -> ObsidianTokens.Cyan
                                                                else -> ObsidianTokens.Violet
                                                            }
                                                        )
                                                )
                                            }
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = entry.title,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = ObsidianTokens.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = entry.subtitle,
                                                    fontSize = 10.5.sp,
                                                    color = ObsidianTokens.TextMuted,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = Color(0x14FFFFFF)
                                            ) {
                                                TabularText(
                                                    text = entry.date.take(10),
                                                    style = TextStyle(fontSize = 9.5.sp, color = ObsidianTokens.TextSecondary),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                        if (idx < snapshot.calendar.lastIndex) Spacer(Modifier.height(8.dp))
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
