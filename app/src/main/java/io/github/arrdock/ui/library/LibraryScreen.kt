package io.github.arrdock.ui.library

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.design.BentoCard
import io.github.arrdock.core.design.BentoProgressBar
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.design.StatusDot
import io.github.arrdock.core.design.TabularText
import io.github.arrdock.core.media.PosterImage
import io.github.arrdock.core.media.PosterLoader
import io.github.arrdock.core.model.ArrTag
import io.github.arrdock.core.model.EpisodeState
import io.github.arrdock.core.model.FilesystemListing
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.LibraryMovie
import io.github.arrdock.core.model.LibrarySeries
import io.github.arrdock.core.model.LiveQueueItem
import io.github.arrdock.core.model.MediaSearchResult
import io.github.arrdock.core.model.QualityProfile
import io.github.arrdock.core.model.ReleaseCandidate
import io.github.arrdock.core.model.RootFolder
import io.github.arrdock.core.model.SeriesEpisode
import io.github.arrdock.core.model.SeriesMonitorMode
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.model.WantedItem
import io.github.arrdock.ui.search.SearchAddScreen

private enum class LibraryTab(val label: String) {
    SERIES("Series"),
    MOVIES("Movies"),
    WANTED("Wanted"),
    CLEANUP("Cleanup"),
    ADD("Add")
}

private enum class SeriesFilter(val label: String) {
    ALL("All"),
    CONTINUING("Continuing"),
    ENDED("Ended"),
    MISSING("Missing"),
    UNMONITORED("Unmonitored")
}

private enum class MovieFilter(val label: String) {
    ALL("All"),
    AVAILABLE("Available"),
    MISSING("Missing"),
    UNMONITORED("Unmonitored")
}

private enum class LibrarySort(val label: String) {
    TITLE("Title"),
    SIZE("Size"),
    COMPLETION("Progress")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    posterLoader: PosterLoader,
    sonarrConfig: ServiceConfig,
    radarrConfig: ServiceConfig,
    jellyfinBaseUrl: String = "",
    onOpenJellyfin: (itemId: String?, title: String?, isMovie: Boolean?) -> Unit = { _, _, _ -> },
    seriesList: List<LibrarySeries>,
    moviesList: List<LibraryMovie>,
    sonarrTags: List<ArrTag> = emptyList(),
    radarrTags: List<ArrTag> = emptyList(),
    onBulkEditSeries: (Set<Int>, Boolean?) -> Unit = { _, _ -> },
    onBulkEditMovies: (Set<Int>, Boolean?) -> Unit = { _, _ -> },
    liveQueue: List<LiveQueueItem> = emptyList(),
    wantedMissing: List<WantedItem> = emptyList(),
    wantedCutoff: List<WantedItem> = emptyList(),
    isLoadingWanted: Boolean = false,
    onRefreshWanted: () -> Unit = {},
    onBatchSearchWanted: (List<WantedItem>) -> Unit = {},
    isGridView: Boolean = false,
    onToggleGridView: () -> Unit = {},
    activities: List<io.github.arrdock.core.model.BackgroundActivity> = emptyList(),
    onDismissActivity: (Long) -> Unit = {},
    manualImports: List<io.github.arrdock.core.model.ManualImportCandidate> = emptyList(),
    isLoadingManualImports: Boolean = false,
    onScanManualImports: (ServiceType, String) -> Unit = { _, _ -> },
    onExecuteManualImport: (io.github.arrdock.core.model.ManualImportCandidate, String) -> Unit = { _, _ -> },
    onClearManualImports: () -> Unit = {},
    fsListing: FilesystemListing = FilesystemListing(),
    isLoadingFs: Boolean = false,
    fsError: String? = null,
    onBrowseFs: (ServiceType, String) -> Unit = { _, _ -> },
    onClearFs: () -> Unit = {},
    initialSubTab: String? = null,
    onConsumeSubTab: () -> Unit = {},
    isLoadingLibrary: Boolean,
    libraryStatus: String?,
    seasonEpisodes: Map<String, List<SeriesEpisode>> = emptyMap(),
    loadingSeasonKey: String? = null,
    onRefreshLibrary: () -> Unit,
    onToggleSeriesMonitored: (LibrarySeries) -> Unit,
    onSearchMissingSeries: (LibrarySeries) -> Unit,
    onSearchSeason: (LibrarySeries, Int) -> Unit,
    onLoadSeasonEpisodes: (Int, Int) -> Unit = { _, _ -> },
    onToggleEpisodeMonitored: (Int, SeriesEpisode) -> Unit = { _, _ -> },
    onSearchEpisode: (SeriesEpisode) -> Unit = {},
    onManualSearchEpisode: (SeriesEpisode) -> Unit = {},
    onManualSearchSeason: (LibrarySeries, Int) -> Unit = { _, _ -> },
    onUpdateSeriesDetails: (LibrarySeries, Boolean, Boolean, Int, String, String, Boolean) -> Unit = { _, _, _, _, _, _, _ -> },
    onRefreshSeries: (LibrarySeries) -> Unit,
    onDeleteSeries: (LibrarySeries, Boolean, Boolean) -> Unit,
    onToggleMovieMonitored: (LibraryMovie) -> Unit,
    onSearchMovie: (LibraryMovie) -> Unit,
    onManualSearchMovie: (LibraryMovie) -> Unit = {},
    onRefreshMovie: (LibraryMovie) -> Unit,
    onDeleteMovie: (LibraryMovie, Boolean, Boolean) -> Unit,
    onRssSync: (ServiceType) -> Unit = {},
    onRenameSeries: (LibrarySeries) -> Unit = {},
    onRenameMovie: (LibraryMovie) -> Unit = {},
    onRescanSeries: (LibrarySeries) -> Unit = {},
    onRescanMovie: (LibraryMovie) -> Unit = {},
    releasesTitle: String? = null,
    releases: List<ReleaseCandidate> = emptyList(),
    isLoadingReleases: Boolean = false,
    onGrabRelease: (ReleaseCandidate) -> Unit = {},
    onDismissReleases: () -> Unit = {},
    // Add tab pass-through
    searchType: ServiceType,
    searchResults: List<MediaSearchResult>,
    isSearching: Boolean,
    searchStatus: String?,
    addProfiles: List<QualityProfile>,
    addFolders: List<RootFolder>,
    preferredProfileId: Int?,
    preferredFolder: String?,
    isLoadingAddOptions: Boolean,
    onSelectSearchType: (ServiceType) -> Unit,
    onSearchMedia: (String) -> Unit,
    onRequestAddOptions: (ServiceType) -> Unit,
    onConfirmAdd: (MediaSearchResult, Int, String, SeriesMonitorMode, Boolean) -> Unit,
    onConfigureService: (ServiceType) -> Unit = {},
    onUpdateSeriesProfile: (LibrarySeries, Int) -> Unit = { _, _ -> },
    onUpdateMovieProfile: (LibraryMovie, Int) -> Unit = { _, _ -> },
    onUpdateSeriesMonitorMode: (LibrarySeries, SeriesMonitorMode) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    var tabName by rememberSaveable { mutableStateOf(LibraryTab.SERIES.name) }
    val tab = remember(tabName) { runCatching { LibraryTab.valueOf(tabName) }.getOrDefault(LibraryTab.SERIES) }
    var query by rememberSaveable { mutableStateOf("") }
    var seriesFilter by remember { mutableStateOf(SeriesFilter.ALL) }
    var movieFilter by remember { mutableStateOf(MovieFilter.ALL) }
    var selectedSeriesTagId by remember { mutableStateOf<Int?>(null) }
    var selectedMovieTagId by remember { mutableStateOf<Int?>(null) }
    var bulkMode by remember { mutableStateOf(false) }
    var selectedSeriesIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var selectedMovieIds by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var sort by remember { mutableStateOf(LibrarySort.TITLE) }
    var showFilters by rememberSaveable { mutableStateOf(false) }

    var selectedSeries by remember { mutableStateOf<LibrarySeries?>(null) }
    var selectedMovie by remember { mutableStateOf<LibraryMovie?>(null) }
    var showManualImport by remember { mutableStateOf(false) }

    val episodeQueueMap = remember(liveQueue) {
        liveQueue.filter { it.source == ServiceType.SONARR && it.episodeId != null }
            .associateBy { it.episodeId!! }
    }
    val movieQueueMap = remember(liveQueue) {
        liveQueue.filter { it.source == ServiceType.RADARR && it.movieId != null }
            .associateBy { it.movieId!! }
    }

    LaunchedEffect(initialSubTab) {
        if (!initialSubTab.isNullOrBlank()) {
            runCatching { LibraryTab.valueOf(initialSubTab) }.getOrNull()?.let { target ->
                tabName = target.name
            }
            onConsumeSubTab()
        }
    }

    LaunchedEffect(Unit) {
        if (seriesList.isEmpty() && moviesList.isEmpty()) {
            onRefreshLibrary()
        }
    }

    // Keep open details sheet synced with latest state (e.g. monitor toggle)
    val liveSelectedSeries = selectedSeries?.let { sel -> seriesList.firstOrNull { it.id == sel.id } }
    val liveSelectedMovie = selectedMovie?.let { sel -> moviesList.firstOrNull { it.id == sel.id } }

    Column(modifier = modifier.fillMaxSize()) {
        // Compact Header & Segmented Pills
        Column(modifier = Modifier.padding(horizontal = ObsidianTokens.ScreenPadding, vertical = 6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Library", style = MaterialTheme.typography.headlineSmall)
                if (tab == LibraryTab.SERIES || tab == LibraryTab.MOVIES) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Surface(
                            onClick = {
                                bulkMode = !bulkMode
                                if (!bulkMode) {
                                    selectedSeriesIds = emptySet()
                                    selectedMovieIds = emptySet()
                                }
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = if (bulkMode) ObsidianTokens.VioletDim else ObsidianTokens.CardSurfaceSolid,
                            border = BorderStroke(
                                1.dp,
                                if (bulkMode) ObsidianTokens.Violet.copy(alpha = 0.45f) else ObsidianTokens.CardBorder
                            )
                        ) {
                            Text(
                                text = if (bulkMode) "Done" else "Bulk",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (bulkMode) ObsidianTokens.Violet else ObsidianTokens.TextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(onClick = onToggleGridView, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                contentDescription = "Toggle Grid/List",
                                tint = ObsidianTokens.Cyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onRefreshLibrary, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Library",
                                tint = ObsidianTokens.Cyan,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                } else if (tab == LibraryTab.WANTED) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = { showManualImport = true },
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianTokens.CyanDim,
                            border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "Manual Import",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ObsidianTokens.Cyan,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            )
                        }
                        IconButton(onClick = onRefreshWanted, modifier = Modifier.size(36.dp)) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Wanted",
                                tint = ObsidianTokens.Amber,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(LibraryTab.entries) { t ->
                    val accent = when (t) {
                        LibraryTab.SERIES -> ObsidianTokens.Cyan
                        LibraryTab.MOVIES -> ObsidianTokens.Emerald
                        LibraryTab.WANTED -> ObsidianTokens.Amber
                        LibraryTab.CLEANUP -> ObsidianTokens.Rose
                        LibraryTab.ADD -> ObsidianTokens.Violet
                    }
                    Surface(
                        onClick = { tabName = t.name },
                        shape = RoundedCornerShape(10.dp),
                        color = if (tab == t) accent.copy(alpha = 0.16f) else ObsidianTokens.CardSurfaceSolid,
                        border = BorderStroke(
                            1.dp,
                            if (tab == t) accent.copy(alpha = 0.4f) else ObsidianTokens.CardBorder
                        )
                    ) {
                        Text(
                            text = when (t) {
                                LibraryTab.SERIES -> "Series (${seriesList.size})"
                                LibraryTab.MOVIES -> "Movies (${moviesList.size})"
                                LibraryTab.WANTED -> "Wanted (${wantedMissing.size + wantedCutoff.size})"
                                LibraryTab.CLEANUP -> "Cleanup"
                                LibraryTab.ADD -> "Add"
                            },
                            fontSize = 11.sp,
                            fontWeight = if (tab == t) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (tab == t) accent else ObsidianTokens.TextSecondary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            if (activities.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                io.github.arrdock.core.design.BackgroundActivityBanner(
                    activities = activities,
                    onDismiss = onDismissActivity
                )
            } else if (!libraryStatus.isNullOrBlank() && tab != LibraryTab.ADD) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = libraryStatus,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.Cyan,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        when (tab) {
            LibraryTab.ADD -> SearchAddScreen(
                selectedType = searchType,
                results = searchResults,
                isSearching = isSearching,
                statusMessage = searchStatus,
                addProfiles = addProfiles,
                addFolders = addFolders,
                preferredProfileId = preferredProfileId,
                preferredFolder = preferredFolder,
                isLoadingAddOptions = isLoadingAddOptions,
                posterLoader = posterLoader,
                onSelectType = onSelectSearchType,
                onSearch = onSearchMedia,
                onRequestAddOptions = onRequestAddOptions,
                onConfirmAdd = onConfirmAdd
            )

            LibraryTab.WANTED -> {
                WantedTabContent(
                    missing = wantedMissing,
                    cutoff = wantedCutoff,
                    isLoading = isLoadingWanted,
                    onRefresh = onRefreshWanted,
                    onBatchSearch = onBatchSearchWanted
                )
            }

            LibraryTab.CLEANUP -> {
                CleanupTabContent(
                    seriesList = seriesList,
                    moviesList = moviesList,
                    onOpenSeries = { selectedSeries = it },
                    onOpenMovie = { selectedMovie = it }
                )
            }

            LibraryTab.SERIES -> {
                val filtered = remember(seriesList, seriesFilter, selectedSeriesTagId, sort, query) {
                    val base = when (seriesFilter) {
                        SeriesFilter.ALL -> seriesList
                        SeriesFilter.CONTINUING -> seriesList.filter { it.status.equals("continuing", ignoreCase = true) }
                        SeriesFilter.ENDED -> seriesList.filter { it.status.equals("ended", ignoreCase = true) }
                        SeriesFilter.MISSING -> seriesList.filter { it.hasMissing }
                        SeriesFilter.UNMONITORED -> seriesList.filter { !it.monitored }
                    }
                    val tagged = selectedSeriesTagId?.let { tid -> base.filter { tid in it.tags } } ?: base
                    val searched = if (query.isBlank()) tagged else tagged.filter { it.title.contains(query.trim(), ignoreCase = true) }
                    when (sort) {
                        LibrarySort.TITLE -> searched.sortedBy { it.title.lowercase() }
                        LibrarySort.SIZE -> searched.sortedByDescending { it.sizeOnDisk }
                        LibrarySort.COMPLETION -> searched.sortedBy { it.completionFraction }
                    }
                }
                val selectedTagLabel = selectedSeriesTagId?.let { tid -> sonarrTags.firstOrNull { it.id == tid }?.label }

                LibraryControlsBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search series…",
                    activeFilterLabel = listOfNotNull(
                        seriesFilter.takeIf { it != SeriesFilter.ALL }?.label,
                        selectedTagLabel?.let { "#$it" },
                        sort.takeIf { it != LibrarySort.TITLE }?.label
                    ).joinToString(" • ").ifBlank { null },
                    showFilters = showFilters,
                    onToggleFilters = { showFilters = !showFilters },
                    sort = sort,
                    onSortChange = { sort = it },
                    filterContent = {
                        items(SeriesFilter.entries) { f ->
                            FilterChip(
                                selected = seriesFilter == f,
                                onClick = { seriesFilter = f },
                                label = { Text(f.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ObsidianTokens.CyanDim,
                                    selectedLabelColor = ObsidianTokens.Cyan,
                                    containerColor = ObsidianTokens.CardSurfaceSolid,
                                    labelColor = ObsidianTokens.TextSecondary
                                )
                            )
                        }
                    },
                    extraFilterContent = if (sonarrTags.isNotEmpty()) {
                        {
                            items(sonarrTags, key = { it.id }) { tag ->
                                val selected = selectedSeriesTagId == tag.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedSeriesTagId = if (selected) null else tag.id },
                                    label = { Text("#${tag.label}", fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ObsidianTokens.VioletDim,
                                        selectedLabelColor = ObsidianTokens.Violet,
                                        containerColor = ObsidianTokens.Surface,
                                        labelColor = ObsidianTokens.TextMuted
                                    )
                                )
                            }
                        }
                    } else null
                )

                if (bulkMode && selectedSeriesIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ObsidianTokens.ScreenPadding, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedSeriesIds.size} selected",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianTokens.Violet
                        )
                        Spacer(Modifier.weight(1f))
                        Surface(
                            onClick = {
                                onBulkEditSeries(selectedSeriesIds, true)
                                selectedSeriesIds = emptySet()
                                bulkMode = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianTokens.EmeraldDim,
                            border = BorderStroke(1.dp, ObsidianTokens.Emerald.copy(alpha = 0.4f))
                        ) {
                            Text("Monitor", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Emerald, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                        Surface(
                            onClick = {
                                onBulkEditSeries(selectedSeriesIds, false)
                                selectedSeriesIds = emptySet()
                                bulkMode = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianTokens.AmberDim,
                            border = BorderStroke(1.dp, ObsidianTokens.Amber.copy(alpha = 0.4f))
                        ) {
                            Text("Unmonitor", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Amber, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                    }
                }

                PullToRefreshBox(
                    isRefreshing = isLoadingLibrary,
                    onRefresh = onRefreshLibrary,
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (!sonarrConfig.isConfigured) {
                        EmptyLibraryCard(
                            message = "Sonarr is not configured yet. Set it up to browse your series.",
                            actionLabel = "Configure Sonarr",
                            onAction = { onConfigureService(ServiceType.SONARR) }
                        )
                    } else if (filtered.isEmpty()) {
                        EmptyLibraryCard("No series match your filter.")
                    } else if (isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (LocalConfiguration.current.screenWidthDp >= 600) 5 else 3),
                            contentPadding = PaddingValues(ObsidianTokens.ScreenPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { series ->
                                val isSelected = series.id in selectedSeriesIds
                                Box(
                                    modifier = if (isSelected) {
                                        Modifier.background(ObsidianTokens.Violet.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                    } else Modifier
                                ) {
                                    PosterGridTile(
                                        loader = posterLoader,
                                        url = series.posterUrl,
                                        fallbackUrl = series.fallbackPosterUrl,
                                        title = series.title,
                                        apiKey = sonarrConfig.apiKey,
                                        allowSelfSignedTls = sonarrConfig.allowSelfSignedTls,
                                        badge = if (isSelected) "Selected" else "${series.episodeFileCount}/${series.totalEpisodeCount}",
                                        accentColor = if (isSelected) ObsidianTokens.Violet else if (series.hasMissing) ObsidianTokens.Amber else ObsidianTokens.Cyan,
                                        onClick = {
                                            if (bulkMode) {
                                                selectedSeriesIds = if (isSelected) selectedSeriesIds - series.id else selectedSeriesIds + series.id
                                            } else {
                                                selectedSeries = series
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = ObsidianTokens.ScreenPadding,
                                end = ObsidianTokens.ScreenPadding,
                                bottom = ObsidianTokens.ScreenPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { series ->
                                val isSelected = series.id in selectedSeriesIds
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (bulkMode) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                selectedSeriesIds = if (checked) selectedSeriesIds + series.id else selectedSeriesIds - series.id
                                            }
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        SeriesBentoRow(
                                            series = series,
                                            loader = posterLoader,
                                            apiKey = sonarrConfig.apiKey,
                                            allowSelfSignedTls = sonarrConfig.allowSelfSignedTls,
                                            onToggleMonitored = { onToggleSeriesMonitored(series) },
                                            onClick = {
                                                if (bulkMode) {
                                                    selectedSeriesIds = if (isSelected) selectedSeriesIds - series.id else selectedSeriesIds + series.id
                                                } else {
                                                    selectedSeries = series
                                                }
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            LibraryTab.MOVIES -> {
                val filtered = remember(moviesList, movieFilter, selectedMovieTagId, sort, query) {
                    val base = when (movieFilter) {
                        MovieFilter.ALL -> moviesList
                        MovieFilter.AVAILABLE -> moviesList.filter { it.hasFile }
                        MovieFilter.MISSING -> moviesList.filter { it.monitored && !it.hasFile }
                        MovieFilter.UNMONITORED -> moviesList.filter { !it.monitored }
                    }
                    val tagged = selectedMovieTagId?.let { tid -> base.filter { tid in it.tags } } ?: base
                    val searched = if (query.isBlank()) tagged else tagged.filter { it.title.contains(query.trim(), ignoreCase = true) }
                    when (sort) {
                        LibrarySort.TITLE -> searched.sortedBy { it.title.lowercase() }
                        LibrarySort.SIZE -> searched.sortedByDescending { it.sizeOnDisk }
                        LibrarySort.COMPLETION -> searched.sortedBy { if (it.hasFile) 1f else 0f }
                    }
                }
                val selectedTagLabel = selectedMovieTagId?.let { tid -> radarrTags.firstOrNull { it.id == tid }?.label }

                LibraryControlsBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search movies…",
                    activeFilterLabel = listOfNotNull(
                        movieFilter.takeIf { it != MovieFilter.ALL }?.label,
                        selectedTagLabel?.let { "#$it" },
                        sort.takeIf { it != LibrarySort.TITLE }?.label
                    ).joinToString(" • ").ifBlank { null },
                    showFilters = showFilters,
                    onToggleFilters = { showFilters = !showFilters },
                    sort = sort,
                    onSortChange = { sort = it },
                    filterContent = {
                        items(MovieFilter.entries) { f ->
                            FilterChip(
                                selected = movieFilter == f,
                                onClick = { movieFilter = f },
                                label = { Text(f.label, fontSize = 11.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ObsidianTokens.EmeraldDim,
                                    selectedLabelColor = ObsidianTokens.Emerald,
                                    containerColor = ObsidianTokens.CardSurfaceSolid,
                                    labelColor = ObsidianTokens.TextSecondary
                                )
                            )
                        }
                    },
                    extraFilterContent = if (radarrTags.isNotEmpty()) {
                        {
                            items(radarrTags, key = { it.id }) { tag ->
                                val selected = selectedMovieTagId == tag.id
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedMovieTagId = if (selected) null else tag.id },
                                    label = { Text("#${tag.label}", fontSize = 10.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ObsidianTokens.VioletDim,
                                        selectedLabelColor = ObsidianTokens.Violet,
                                        containerColor = ObsidianTokens.Surface,
                                        labelColor = ObsidianTokens.TextMuted
                                    )
                                )
                            }
                        }
                    } else null
                )

                if (bulkMode && selectedMovieIds.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = ObsidianTokens.ScreenPadding, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${selectedMovieIds.size} selected",
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianTokens.Violet
                        )
                        Spacer(Modifier.weight(1f))
                        Surface(
                            onClick = {
                                onBulkEditMovies(selectedMovieIds, true)
                                selectedMovieIds = emptySet()
                                bulkMode = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianTokens.EmeraldDim,
                            border = BorderStroke(1.dp, ObsidianTokens.Emerald.copy(alpha = 0.4f))
                        ) {
                            Text("Monitor", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Emerald, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                        Surface(
                            onClick = {
                                onBulkEditMovies(selectedMovieIds, false)
                                selectedMovieIds = emptySet()
                                bulkMode = false
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianTokens.AmberDim,
                            border = BorderStroke(1.dp, ObsidianTokens.Amber.copy(alpha = 0.4f))
                        ) {
                            Text("Unmonitor", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Amber, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                        }
                    }
                }

                PullToRefreshBox(
                    isRefreshing = isLoadingLibrary,
                    onRefresh = onRefreshLibrary,
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (!radarrConfig.isConfigured) {
                        EmptyLibraryCard(
                            message = "Radarr is not configured yet. Set it up to browse your movies.",
                            actionLabel = "Configure Radarr",
                            onAction = { onConfigureService(ServiceType.RADARR) }
                        )
                    } else if (filtered.isEmpty()) {
                        EmptyLibraryCard("No movies match your filter.")
                    } else if (isGridView) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(if (LocalConfiguration.current.screenWidthDp >= 600) 5 else 3),
                            contentPadding = PaddingValues(ObsidianTokens.ScreenPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { movie ->
                                val qItem = movieQueueMap[movie.id]
                                val isSelected = movie.id in selectedMovieIds
                                Box(
                                    modifier = if (isSelected) {
                                        Modifier.background(ObsidianTokens.Violet.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
                                    } else Modifier
                                ) {
                                    PosterGridTile(
                                        loader = posterLoader,
                                        url = movie.posterUrl,
                                        fallbackUrl = movie.fallbackPosterUrl,
                                        title = movie.title,
                                        apiKey = radarrConfig.apiKey,
                                        allowSelfSignedTls = radarrConfig.allowSelfSignedTls,
                                        badge = when {
                                            isSelected -> "Selected"
                                            movie.hasFile -> Formatters.bytes(movie.sizeOnDisk)
                                            qItem != null -> qItem.displayLabel
                                            else -> "Missing"
                                        },
                                        accentColor = when {
                                            isSelected -> ObsidianTokens.Violet
                                            movie.hasFile -> ObsidianTokens.Emerald
                                            qItem != null -> ObsidianTokens.Cyan
                                            else -> ObsidianTokens.Amber
                                        },
                                        onClick = {
                                            if (bulkMode) {
                                                selectedMovieIds = if (isSelected) selectedMovieIds - movie.id else selectedMovieIds + movie.id
                                            } else {
                                                selectedMovie = movie
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = ObsidianTokens.ScreenPadding,
                                end = ObsidianTokens.ScreenPadding,
                                bottom = ObsidianTokens.ScreenPadding
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { movie ->
                                val isSelected = movie.id in selectedMovieIds
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (bulkMode) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                selectedMovieIds = if (checked) selectedMovieIds + movie.id else selectedMovieIds - movie.id
                                            }
                                        )
                                    }
                                    Box(modifier = Modifier.weight(1f)) {
                                        MovieBentoRow(
                                            movie = movie,
                                            queueItem = movieQueueMap[movie.id],
                                            loader = posterLoader,
                                            apiKey = radarrConfig.apiKey,
                                            allowSelfSignedTls = radarrConfig.allowSelfSignedTls,
                                            onToggleMonitored = { onToggleMovieMonitored(movie) },
                                            onClick = {
                                                if (bulkMode) {
                                                    selectedMovieIds = if (isSelected) selectedMovieIds - movie.id else selectedMovieIds + movie.id
                                                } else {
                                                    selectedMovie = movie
                                                }
                                            }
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

    liveSelectedSeries?.let { series ->
        SeriesDetailsSheet(
            series = series,
            loader = posterLoader,
            apiKey = sonarrConfig.apiKey,
            allowSelfSignedTls = sonarrConfig.allowSelfSignedTls,
            jellyfinBaseUrl = jellyfinBaseUrl,
            onOpenJellyfin = { onOpenJellyfin(null, series.title, false) },
            seasonEpisodes = seasonEpisodes,
            episodeQueueMap = episodeQueueMap,
            loadingSeasonKey = loadingSeasonKey,
            activities = activities,
            onDismissActivity = onDismissActivity,
            onDismiss = { selectedSeries = null },
            onToggleMonitored = { onToggleSeriesMonitored(series) },
            onSearchMissing = { onSearchMissingSeries(series) },
            onSearchSeason = { seasonNum -> onSearchSeason(series, seasonNum) },
            onLoadSeasonEpisodes = { seasonNum -> onLoadSeasonEpisodes(series.id, seasonNum) },
            onToggleEpisodeMonitored = { ep -> onToggleEpisodeMonitored(series.id, ep) },
            onSearchEpisode = onSearchEpisode,
            onManualSearchEpisode = onManualSearchEpisode,
            onManualSearchSeason = { seasonNum -> onManualSearchSeason(series, seasonNum) },
            qualityProfiles = addProfiles,
            rootFolders = addFolders,
            onRequestEditOptions = { onRequestAddOptions(ServiceType.SONARR) },
            fsListing = fsListing,
            isLoadingFs = isLoadingFs,
            fsError = fsError,
            onBrowseFs = { target -> onBrowseFs(ServiceType.SONARR, target) },
            onClearFs = onClearFs,
            onUpdateSeriesDetails = { monitored, seasonFolder, profileId, seriesType, path, moveFiles ->
                onUpdateSeriesDetails(series, monitored, seasonFolder, profileId, seriesType, path, moveFiles)
            },
            onUpdateMonitorMode = { mode -> onUpdateSeriesMonitorMode(series, mode) },
            onRefresh = { onRefreshSeries(series) },
            onRescan = { onRescanSeries(series) },
            onRename = { onRenameSeries(series) },
            onRssSync = { onRssSync(ServiceType.SONARR) },
            onDelete = { deleteFiles, addExclusion ->
                onDeleteSeries(series, deleteFiles, addExclusion)
                selectedSeries = null
            }
        )
    }

    liveSelectedMovie?.let { movie ->
        MovieDetailsSheet(
            movie = movie,
            queueItem = movieQueueMap[movie.id],
            loader = posterLoader,
            apiKey = radarrConfig.apiKey,
            allowSelfSignedTls = radarrConfig.allowSelfSignedTls,
            jellyfinBaseUrl = jellyfinBaseUrl,
            onOpenJellyfin = { onOpenJellyfin(null, movie.title, true) },
            activities = activities,
            onDismissActivity = onDismissActivity,
            onDismiss = { selectedMovie = null },
            onToggleMonitored = { onToggleMovieMonitored(movie) },
            onSearch = { onSearchMovie(movie) },
            onManualSearch = { onManualSearchMovie(movie) },
            onRefresh = { onRefreshMovie(movie) },
            onRescan = { onRescanMovie(movie) },
            onRename = { onRenameMovie(movie) },
            onRssSync = { onRssSync(ServiceType.RADARR) },
            onDelete = { deleteFiles, addExclusion ->
                onDeleteMovie(movie, deleteFiles, addExclusion)
                selectedMovie = null
            }
        )
    }

    if (releasesTitle != null) {
        ReleasesSheet(
            title = releasesTitle,
            releases = releases,
            isLoading = isLoadingReleases,
            onGrab = onGrabRelease,
            onDismiss = onDismissReleases
        )
    }

    if (showManualImport) {
        ManualImportSheet(
            candidates = manualImports,
            isLoading = isLoadingManualImports,
            seriesList = seriesList,
            moviesList = moviesList,
            seasonEpisodes = seasonEpisodes,
            loadingSeasonKey = loadingSeasonKey,
            onLoadSeasonEpisodes = onLoadSeasonEpisodes,
            defaultSonarrFolder = seriesList.firstOrNull()?.rootFolderPath.orEmpty(),
            defaultRadarrFolder = moviesList.firstOrNull()?.rootFolderPath.orEmpty(),
            fsListing = fsListing,
            isLoadingFs = isLoadingFs,
            fsError = fsError,
            onBrowseFs = onBrowseFs,
            onClearFs = onClearFs,
            onScan = onScanManualImports,
            onImport = onExecuteManualImport,
            onDismiss = {
                showManualImport = false
                onClearManualImports()
            }
        )
    }
}

@Composable
private fun LibraryControlsBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    activeFilterLabel: String?,
    showFilters: Boolean,
    onToggleFilters: () -> Unit,
    sort: LibrarySort,
    onSortChange: (LibrarySort) -> Unit,
    filterContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
    extraFilterContent: (androidx.compose.foundation.lazy.LazyListScope.() -> Unit)? = null
) {
    Column(modifier = Modifier.padding(horizontal = ObsidianTokens.ScreenPadding, vertical = 2.dp)) {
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
                        if (query.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianTokens.TextMuted,
                                maxLines = 1
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(fontSize = 13.sp, color = ObsidianTokens.TextPrimary),
                            cursorBrush = SolidColor(ObsidianTokens.Cyan),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(24.dp)) {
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
                onClick = onToggleFilters,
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), content = filterContent)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(LibrarySort.entries) { s ->
                    FilterChip(
                        selected = sort == s,
                        onClick = { onSortChange(s) },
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
            if (extraFilterContent != null) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), content = extraFilterContent)
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WantedTabContent(
    missing: List<WantedItem>,
    cutoff: List<WantedItem>,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onBatchSearch: (List<WantedItem>) -> Unit
) {
    var showCutoff by rememberSaveable { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(Unit) {
        if (missing.isEmpty() && cutoff.isEmpty()) {
            onRefresh()
        }
    }

    val activeItems = if (showCutoff) cutoff else missing

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = ObsidianTokens.ScreenPadding, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = {
                        showCutoff = false
                        selectedKeys = emptySet()
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = if (!showCutoff) ObsidianTokens.AmberDim else ObsidianTokens.CardSurfaceSolid,
                    border = BorderStroke(1.dp, if (!showCutoff) ObsidianTokens.Amber.copy(alpha = 0.4f) else ObsidianTokens.CardBorder)
                ) {
                    Text(
                        text = "Missing (${missing.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (!showCutoff) ObsidianTokens.Amber else ObsidianTokens.TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Surface(
                    onClick = {
                        showCutoff = true
                        selectedKeys = emptySet()
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = if (showCutoff) ObsidianTokens.VioletDim else ObsidianTokens.CardSurfaceSolid,
                    border = BorderStroke(1.dp, if (showCutoff) ObsidianTokens.Violet.copy(alpha = 0.4f) else ObsidianTokens.CardBorder)
                ) {
                    Text(
                        text = "Cutoff Unmet (${cutoff.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (showCutoff) ObsidianTokens.Violet else ObsidianTokens.TextSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            if (selectedKeys.isNotEmpty()) {
                Surface(
                    onClick = {
                        val chosen = activeItems.filter { "${it.source.name}:${it.id}" in selectedKeys }
                        onBatchSearch(chosen)
                        selectedKeys = emptySet()
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianTokens.CyanDim,
                    border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "Search (${selectedKeys.size})",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ObsidianTokens.Cyan,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isLoading,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            if (activeItems.isEmpty()) {
                EmptyLibraryCard(
                    if (showCutoff) "No cutoff-unmet upgrades waiting right now."
                    else "No missing episodes or movies reported."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = ObsidianTokens.ScreenPadding,
                        end = ObsidianTokens.ScreenPadding,
                        bottom = ObsidianTokens.ScreenPadding
                    ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(activeItems, key = { "${it.source.name}:${it.id}" }) { item ->
                        val key = "${item.source.name}:${item.id}"
                        val checked = key in selectedKeys
                        val accent = if (item.source == ServiceType.SONARR) ObsidianTokens.Cyan else ObsidianTokens.Emerald
                        BentoCard(
                            contentPadding = 10.dp,
                            onClick = {
                                selectedKeys = if (checked) selectedKeys - key else selectedKeys + key
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        selectedKeys = if (it) selectedKeys + key else selectedKeys - key
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ObsidianTokens.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ObsidianTokens.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TabularText(
                                        text = "${item.source.label}${if (item.airDate.isNotBlank()) " • ${item.airDate}" else ""}",
                                        style = TextStyle(fontSize = 10.sp, color = accent)
                                    )
                                }
                                IconButton(
                                    onClick = { onBatchSearch(listOf(item)) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = "Search", tint = accent, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    BentoCard(modifier = Modifier.padding(ObsidianTokens.ScreenPadding)) {
        Text(text = message, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextSecondary)
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                color = ObsidianTokens.CyanDim,
                border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.35f))
            ) {
                Text(
                    text = actionLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ObsidianTokens.Cyan,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun PosterGridTile(
    loader: PosterLoader,
    url: String?,
    fallbackUrl: String? = null,
    title: String,
    apiKey: String?,
    allowSelfSignedTls: Boolean,
    badge: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(2f / 3f)
            .clickable(onClick = onClick)
    ) {
        PosterImage(
            loader = loader,
            url = url,
            fallbackUrl = fallbackUrl,
            title = title,
            apiKey = apiKey,
            allowSelfSignedTls = allowSelfSignedTls,
            cornerRadius = 12.dp,
            accentColor = accentColor,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xDD07090F))
                    ),
                    shape = RoundedCornerShape(bottomStart = 12.dp, bottomEnd = 12.dp)
                )
                .padding(6.dp)
        ) {
            Column {
                Text(
                    text = title,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ObsidianTokens.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TabularText(
                    text = badge,
                    style = TextStyle(fontSize = 9.sp, color = accentColor)
                )
            }
        }
    }
}

@Composable
private fun SeriesBentoRow(
    series: LibrarySeries,
    loader: PosterLoader,
    apiKey: String?,
    allowSelfSignedTls: Boolean,
    onToggleMonitored: () -> Unit,
    onClick: () -> Unit
) {
    val accent = when {
        !series.monitored -> ObsidianTokens.TextMuted
        series.hasMissing -> ObsidianTokens.Amber
        series.completionFraction >= 1f -> ObsidianTokens.Emerald
        else -> ObsidianTokens.Cyan
    }
    BentoCard(onClick = onClick, contentPadding = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PosterImage(
                loader = loader,
                url = series.posterUrl,
                fallbackUrl = series.fallbackPosterUrl,
                title = series.title,
                apiKey = apiKey,
                allowSelfSignedTls = allowSelfSignedTls,
                cornerRadius = 10.dp,
                accentColor = accent,
                modifier = Modifier.width(56.dp).height(84.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(color = accent, size = 7.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = ObsidianTokens.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(4.dp))
                TabularText(
                    text = buildString {
                        if (series.year != null) append("${series.year} • ")
                        append("${series.episodeFileCount}/${series.totalEpisodeCount} eps • ${Formatters.bytes(series.sizeOnDisk)}")
                    },
                    style = TextStyle(fontSize = 11.sp, color = ObsidianTokens.TextSecondary)
                )
                Spacer(Modifier.height(6.dp))
                BentoProgressBar(progress = series.completionFraction, color = accent, height = 5.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = listOfNotNull(series.status.ifBlank { null }, series.network).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianTokens.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleMonitored, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (series.monitored) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = "Toggle monitored",
                    tint = if (series.monitored) ObsidianTokens.Cyan else ObsidianTokens.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun MovieBentoRow(
    movie: LibraryMovie,
    queueItem: LiveQueueItem? = null,
    loader: PosterLoader,
    apiKey: String?,
    allowSelfSignedTls: Boolean,
    onToggleMonitored: () -> Unit,
    onClick: () -> Unit
) {
    val accent = when {
        !movie.monitored -> ObsidianTokens.TextMuted
        movie.hasFile -> ObsidianTokens.Emerald
        queueItem != null -> ObsidianTokens.Cyan
        else -> ObsidianTokens.Amber
    }
    BentoCard(onClick = onClick, contentPadding = 10.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PosterImage(
                loader = loader,
                url = movie.posterUrl,
                fallbackUrl = movie.fallbackPosterUrl,
                title = movie.title,
                apiKey = apiKey,
                allowSelfSignedTls = allowSelfSignedTls,
                cornerRadius = 10.dp,
                accentColor = accent,
                modifier = Modifier.width(56.dp).height(84.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusDot(color = accent, size = 7.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = movie.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = ObsidianTokens.TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(4.dp))
                TabularText(
                    text = buildString {
                        if (movie.year != null) append("${movie.year} • ")
                        append(
                            when {
                                movie.hasFile -> "Downloaded • ${Formatters.bytes(movie.sizeOnDisk)}"
                                queueItem != null -> queueItem.displayLabel
                                else -> "Missing"
                            }
                        )
                    },
                    style = TextStyle(fontSize = 11.sp, color = accent)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = listOfNotNull(movie.status.ifBlank { null }, movie.studio).joinToString(" • "),
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianTokens.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onToggleMonitored, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (movie.monitored) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = "Toggle monitored",
                    tint = if (movie.monitored) ObsidianTokens.Emerald else ObsidianTokens.TextMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeriesDetailsSheet(
    series: LibrarySeries,
    loader: PosterLoader,
    apiKey: String?,
    allowSelfSignedTls: Boolean,
    jellyfinBaseUrl: String = "",
    onOpenJellyfin: () -> Unit = {},
    seasonEpisodes: Map<String, List<SeriesEpisode>>,
    episodeQueueMap: Map<Int, LiveQueueItem> = emptyMap(),
    loadingSeasonKey: String?,
    activities: List<io.github.arrdock.core.model.BackgroundActivity> = emptyList(),
    onDismissActivity: (Long) -> Unit = {},
    onDismiss: () -> Unit,
    onToggleMonitored: () -> Unit,
    onSearchMissing: () -> Unit,
    onSearchSeason: (Int) -> Unit,
    onLoadSeasonEpisodes: (Int) -> Unit,
    onToggleEpisodeMonitored: (SeriesEpisode) -> Unit,
    onSearchEpisode: (SeriesEpisode) -> Unit,
    onManualSearchEpisode: (SeriesEpisode) -> Unit,
    onManualSearchSeason: (Int) -> Unit = {},
    qualityProfiles: List<QualityProfile> = emptyList(),
    rootFolders: List<RootFolder> = emptyList(),
    onRequestEditOptions: () -> Unit = {},
    fsListing: FilesystemListing = FilesystemListing(),
    isLoadingFs: Boolean = false,
    fsError: String? = null,
    onBrowseFs: (String) -> Unit = {},
    onClearFs: () -> Unit = {},
    onUpdateSeriesDetails: (Boolean, Boolean, Int, String, String, Boolean) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateMonitorMode: (SeriesMonitorMode) -> Unit = {},
    onRefresh: () -> Unit,
    onRescan: () -> Unit = {},
    onRename: () -> Unit = {},
    onRssSync: () -> Unit = {},
    onDelete: (Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val normalizedJf = remember(jellyfinBaseUrl) { jellyfinBaseUrl.trim().trimEnd('/') }
    var dominantColor by remember(series.id) { mutableStateOf<Color?>(null) }
    LaunchedEffect(series.id, series.posterUrl, series.fallbackPosterUrl) {
        dominantColor = loader.loadDominantColor(
            url = series.posterUrl,
            fallbackUrl = series.fallbackPosterUrl,
            apiKey = apiKey,
            allowSelfSignedTls = allowSelfSignedTls
        )?.let { Color(it) }
    }
    val heroTint = dominantColor ?: ObsidianTokens.Cyan
    var confirmDelete by remember { mutableStateOf(false) }
    var showEditSheet by remember { mutableStateOf(false) }
    var expandedSeason by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianTokens.CardSurfaceSolid) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(heroTint.copy(alpha = 0.24f), Color.Transparent),
                        endY = 380f
                    )
                ),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PosterImage(
                        loader = loader,
                        url = series.posterUrl,
                        fallbackUrl = series.fallbackPosterUrl,
                        title = series.title,
                        apiKey = apiKey,
                        allowSelfSignedTls = allowSelfSignedTls,
                        cornerRadius = 12.dp,
                        accentColor = heroTint,
                        modifier = Modifier.width(72.dp).height(108.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = series.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = ObsidianTokens.TextPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        TabularText(
                            text = "${series.year ?: ""} • ${series.episodeFileCount}/${series.totalEpisodeCount} eps • ${Formatters.bytes(series.sizeOnDisk)}",
                            style = TextStyle(fontSize = 11.sp, color = ObsidianTokens.TextSecondary)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = series.rootFolderPath,
                            style = MaterialTheme.typography.labelSmall,
                            color = ObsidianTokens.TextMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 4-pill Bento action bar
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailActionPill("Search", Icons.Rounded.Search, ObsidianTokens.Cyan, Modifier.weight(1f), onSearchMissing)
                    DetailActionPill("Refresh", Icons.Rounded.Refresh, ObsidianTokens.Emerald, Modifier.weight(1f), onRefresh)
                    DetailActionPill(
                        if (series.monitored) "Monitored" else "Paused",
                        if (series.monitored) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                        if (series.monitored) ObsidianTokens.Violet else ObsidianTokens.TextMuted,
                        Modifier.weight(1f),
                        onToggleMonitored
                    )
                    DetailActionPill("Delete", Icons.Rounded.Delete, ObsidianTokens.Rose, Modifier.weight(1f)) {
                        confirmDelete = true
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickCommandChip("Edit", ObsidianTokens.Amber, Modifier.weight(1f)) {
                        if (qualityProfiles.isEmpty() || rootFolders.isEmpty()) {
                            onRequestEditOptions()
                        }
                        showEditSheet = true
                    }
                    QuickCommandChip("Rescan", ObsidianTokens.Cyan, Modifier.weight(1f), onRescan)
                    QuickCommandChip("Rename", ObsidianTokens.Emerald, Modifier.weight(1f), onRename)
                    QuickCommandChip("RSS Sync", ObsidianTokens.Violet, Modifier.weight(1f), onRssSync)
                }
            }

            if (normalizedJf.isNotBlank()) {
                item {
                    Surface(
                        onClick = onOpenJellyfin,
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianTokens.VioletDim,
                        border = BorderStroke(1.dp, ObsidianTokens.Violet.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = ObsidianTokens.Violet, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open in Jellyfin", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Violet)
                        }
                    }
                }
            }

            if (activities.isNotEmpty()) {
                item {
                    io.github.arrdock.core.design.BackgroundActivityBanner(
                        activities = activities,
                        onDismiss = onDismissActivity
                    )
                }
            }

            if (!series.overview.isNullOrBlank()) {
                item {
                    Text(
                        text = series.overview,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextSecondary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("MONITOR MODE", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Violet)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(SeriesMonitorMode.entries) { mode ->
                            FilterChip(
                                selected = false,
                                onClick = { onUpdateMonitorMode(mode) },
                                label = { Text(mode.label, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianTokens.Surface,
                                    labelColor = ObsidianTokens.TextSecondary
                                )
                            )
                        }
                    }
                }
            }

            if (series.seasons.isNotEmpty()) {
                item {
                    Text("SEASONS (TAP TO VIEW EPISODES)", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                }
                items(series.seasons, key = { it.seasonNumber }) { season ->
                    val frac = if (season.totalEpisodeCount > 0) {
                        season.episodeFileCount.toFloat() / season.totalEpisodeCount.toFloat()
                    } else 0f
                    val color = if (frac >= 1f) ObsidianTokens.Emerald else ObsidianTokens.Cyan
                    val isExpanded = expandedSeason == season.seasonNumber
                    val key = "${series.id}:${season.seasonNumber}"
                    val episodes = seasonEpisodes[key].orEmpty()
                    val isLoadingEps = loadingSeasonKey == key

                    LaunchedEffect(isExpanded, season.episodeFileCount) {
                        if (isExpanded) {
                            onLoadSeasonEpisodes(season.seasonNumber)
                        }
                    }

                    BentoCard(
                        contentPadding = 12.dp,
                        onClick = {
                            expandedSeason = if (isExpanded) null else season.seasonNumber
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Season ${season.seasonNumber}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = ObsidianTokens.TextPrimary
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = if (isExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = if (isExpanded) "Collapse" else "Expand",
                                        tint = ObsidianTokens.TextMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                TabularText(
                                    text = if (season.totalEpisodeCount == 0) {
                                        "No episodes"
                                    } else {
                                        "${season.episodeFileCount}/${season.totalEpisodeCount} eps • ${Formatters.bytes(season.sizeOnDisk)}"
                                    },
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        color = if (season.totalEpisodeCount == 0) ObsidianTokens.TextMuted else ObsidianTokens.TextSecondary
                                    )
                                )
                                Spacer(Modifier.height(6.dp))
                                BentoProgressBar(progress = frac, color = color, height = 4.dp)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onSearchSeason(season.seasonNumber) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.Search, contentDescription = "Auto Search Season", tint = ObsidianTokens.Cyan, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onManualSearchSeason(season.seasonNumber) },
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = "Interactive Search Season", tint = ObsidianTokens.Emerald, modifier = Modifier.size(18.dp))
                                }
                            }
                        }

                        if (isExpanded) {
                            Spacer(Modifier.height(10.dp))
                            if (isLoadingEps && episodes.isEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = ObsidianTokens.Cyan,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            } else if (episodes.isEmpty()) {
                                Text(
                                    text = "No episodes reported for Season ${season.seasonNumber}.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ObsidianTokens.TextMuted
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    episodes.forEach { ep ->
                                        val liveEpQueue = episodeQueueMap[ep.id]
                                        val dotColor = when {
                                            liveEpQueue != null && !ep.hasFile -> ObsidianTokens.Cyan
                                            ep.state == EpisodeState.DOWNLOADED -> ObsidianTokens.Emerald
                                            ep.state == EpisodeState.MISSING -> ObsidianTokens.Amber
                                            ep.state == EpisodeState.UNAIRED -> ObsidianTokens.Cyan
                                            else -> ObsidianTokens.TextMuted
                                        }
                                        val labelColor = dotColor
                                        val statusLabel = if (liveEpQueue != null && !ep.hasFile) {
                                            liveEpQueue.displayLabel
                                        } else {
                                            ep.statusText
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            StatusDot(color = dotColor, size = 6.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "E${ep.episodeNumber.toString().padStart(2, '0')} • ${ep.title}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = ObsidianTokens.TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = statusLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = labelColor
                                                )
                                            }
                                            IconButton(
                                                onClick = { onToggleEpisodeMonitored(ep) },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (ep.monitored) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                                    contentDescription = "Toggle episode monitored",
                                                    tint = if (ep.monitored) ObsidianTokens.Cyan else ObsidianTokens.TextMuted,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onSearchEpisode(ep) },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Search,
                                                    contentDescription = "Auto search episode",
                                                    tint = ObsidianTokens.Cyan,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onManualSearchEpisode(ep) },
                                                modifier = Modifier.size(30.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Download,
                                                    contentDescription = "Manual release search",
                                                    tint = ObsidianTokens.Emerald,
                                                    modifier = Modifier.size(16.dp)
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

    if (showEditSheet) {
        EditSeriesSheet(
            series = series,
            qualityProfiles = qualityProfiles,
            rootFolders = rootFolders,
            fsListing = fsListing,
            isLoadingFs = isLoadingFs,
            fsError = fsError,
            onBrowseFs = onBrowseFs,
            onClearFs = onClearFs,
            onDismiss = { showEditSheet = false },
            onSave = { monitored, seasonFolder, profileId, seriesType, path, moveFiles ->
                onUpdateSeriesDetails(monitored, seasonFolder, profileId, seriesType, path, moveFiles)
                showEditSheet = false
            }
        )
    }

    if (confirmDelete) {
        SafeDeleteDialog(
            title = series.title,
            sizeOnDisk = series.sizeOnDisk,
            exclusionLabel = "Add to Sonarr import list exclusion",
            onDismiss = { confirmDelete = false },
            onConfirm = { deleteFiles, addExclusion ->
                confirmDelete = false
                onDelete(deleteFiles, addExclusion)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSeriesSheet(
    series: LibrarySeries,
    qualityProfiles: List<QualityProfile>,
    rootFolders: List<RootFolder>,
    fsListing: FilesystemListing = FilesystemListing(),
    isLoadingFs: Boolean = false,
    fsError: String? = null,
    onBrowseFs: (String) -> Unit = {},
    onClearFs: () -> Unit = {},
    onDismiss: () -> Unit,
    onSave: (monitored: Boolean, seasonFolder: Boolean, qualityProfileId: Int, seriesType: String, path: String, moveFiles: Boolean) -> Unit
) {
    var monitored by remember(series.id) { mutableStateOf(series.monitored) }
    var seasonFolder by remember(series.id) { mutableStateOf(series.seasonFolder) }
    var profileId by remember(series.id) { mutableStateOf(series.qualityProfileId) }
    var seriesType by remember(series.id) { mutableStateOf(series.seriesType.ifBlank { "standard" }) }
    val initialPath = remember(series.id) {
        series.path.ifBlank {
            val root = series.rootFolderPath.trimEnd('/')
            if (root.isNotBlank()) "$root/${series.title}" else ""
        }
    }
    var path by remember(series.id) { mutableStateOf(initialPath) }
    var moveFiles by remember(series.id) { mutableStateOf(false) }
    var showFolderBrowser by remember { mutableStateOf(false) }
    val pathChanged = path.trim() != initialPath.trim() && path.isNotBlank()

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianTokens.CardSurfaceSolid) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("EDIT SERIES", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Amber)
            Text(
                text = series.title,
                style = MaterialTheme.typography.headlineSmall,
                color = ObsidianTokens.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Monitored", style = MaterialTheme.typography.bodyMedium, color = ObsidianTokens.TextPrimary)
                    Text("Download monitored episodes in this series", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                }
                Switch(checked = monitored, onCheckedChange = { monitored = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Use Season Folder", style = MaterialTheme.typography.bodyMedium, color = ObsidianTokens.TextPrimary)
                    Text("Sort episodes into season folders", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                }
                Switch(checked = seasonFolder, onCheckedChange = { seasonFolder = it })
            }

            if (qualityProfiles.isNotEmpty()) {
                Text("QUALITY PROFILE", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(qualityProfiles, key = { it.id }) { prof ->
                        FilterChip(
                            selected = profileId == prof.id,
                            onClick = { profileId = prof.id },
                            label = { Text(prof.name, fontSize = 11.sp) },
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

            Text("SERIES TYPE", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Violet)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("standard" to "Standard", "daily" to "Daily", "anime" to "Anime").forEach { (value, label) ->
                    FilterChip(
                        selected = seriesType.equals(value, ignoreCase = true),
                        onClick = { seriesType = value },
                        label = { Text(label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ObsidianTokens.VioletDim,
                            selectedLabelColor = ObsidianTokens.Violet,
                            containerColor = ObsidianTokens.Surface,
                            labelColor = ObsidianTokens.TextSecondary
                        )
                    )
                }
            }

            Text("PATH", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Emerald)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = path,
                    onValueChange = { path = it },
                    label = { Text("Series folder path") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showFolderBrowser = true }) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "Browse server folders",
                        tint = ObsidianTokens.Emerald
                    )
                }
            }
            if (rootFolders.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(rootFolders, key = { it.path }) { rf ->
                        val folderName = initialPath.substringAfterLast('/').ifBlank { series.title }
                        FilterChip(
                            selected = path.startsWith(rf.path.trimEnd('/')),
                            onClick = { path = "${rf.path.trimEnd('/')}/$folderName" },
                            label = { Text(rf.path, fontSize = 10.sp, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ObsidianTokens.EmeraldDim,
                                selectedLabelColor = ObsidianTokens.Emerald,
                                containerColor = ObsidianTokens.Surface,
                                labelColor = ObsidianTokens.TextSecondary
                            )
                        )
                    }
                }
            }

            if (pathChanged) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Move files to new folder?", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.Amber)
                        Text("Ask Sonarr to move existing episode files", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                    }
                    Switch(checked = moveFiles, onCheckedChange = { moveFiles = it })
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = ObsidianTokens.Surface,
                        contentColor = ObsidianTokens.TextSecondary
                    )
                ) {
                    Text("Cancel", fontSize = 13.sp)
                }
                FilledTonalButton(
                    onClick = { onSave(monitored, seasonFolder, profileId, seriesType, path.trim(), pathChanged && moveFiles) },
                    enabled = path.isNotBlank(),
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
        }
    }

    if (showFolderBrowser) {
        ServerFileBrowserSheet(
            title = "Browse Series Folder",
            initialPath = path,
            listing = fsListing,
            isLoading = isLoadingFs,
            error = fsError,
            onBrowse = onBrowseFs,
            onSelect = { selected ->
                path = selected
                showFolderBrowser = false
                onClearFs()
            },
            onDismiss = {
                showFolderBrowser = false
                onClearFs()
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MovieDetailsSheet(
    movie: LibraryMovie,
    queueItem: LiveQueueItem? = null,
    loader: PosterLoader,
    apiKey: String?,
    allowSelfSignedTls: Boolean,
    jellyfinBaseUrl: String = "",
    onOpenJellyfin: () -> Unit = {},
    activities: List<io.github.arrdock.core.model.BackgroundActivity> = emptyList(),
    onDismissActivity: (Long) -> Unit = {},
    onDismiss: () -> Unit,
    onToggleMonitored: () -> Unit,
    onSearch: () -> Unit,
    onManualSearch: () -> Unit,
    onRefresh: () -> Unit,
    onRescan: () -> Unit = {},
    onRename: () -> Unit = {},
    onRssSync: () -> Unit = {},
    onDelete: (Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val normalizedJf = remember(jellyfinBaseUrl) { jellyfinBaseUrl.trim().trimEnd('/') }
    var dominantColor by remember(movie.id) { mutableStateOf<Color?>(null) }
    LaunchedEffect(movie.id, movie.posterUrl, movie.fallbackPosterUrl) {
        dominantColor = loader.loadDominantColor(
            url = movie.posterUrl,
            fallbackUrl = movie.fallbackPosterUrl,
            apiKey = apiKey,
            allowSelfSignedTls = allowSelfSignedTls
        )?.let { Color(it) }
    }
    val heroTint = dominantColor ?: ObsidianTokens.Emerald
    var confirmDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianTokens.CardSurfaceSolid) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(heroTint.copy(alpha = 0.24f), Color.Transparent),
                        endY = 380f
                    )
                )
                .padding(start = 20.dp, end = 20.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PosterImage(
                    loader = loader,
                    url = movie.posterUrl,
                    fallbackUrl = movie.fallbackPosterUrl,
                    title = movie.title,
                    apiKey = apiKey,
                    allowSelfSignedTls = allowSelfSignedTls,
                    cornerRadius = 12.dp,
                    accentColor = heroTint,
                    modifier = Modifier.width(72.dp).height(108.dp)
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(movie.title, style = MaterialTheme.typography.titleMedium, color = ObsidianTokens.TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    val statusColor = when {
                        movie.hasFile -> ObsidianTokens.Emerald
                        queueItem != null -> ObsidianTokens.Cyan
                        else -> ObsidianTokens.Amber
                    }
                    val statusText = when {
                        movie.hasFile -> Formatters.bytes(movie.sizeOnDisk)
                        queueItem != null -> queueItem.displayLabel
                        else -> "Missing"
                    }
                    TabularText(
                        text = "${movie.year ?: ""} • $statusText",
                        style = TextStyle(fontSize = 11.sp, color = statusColor)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = movie.rootFolderPath,
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianTokens.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailActionPill("Search", Icons.Rounded.Search, ObsidianTokens.Cyan, Modifier.weight(1f), onSearch)
                DetailActionPill("Releases", Icons.Rounded.Download, ObsidianTokens.Emerald, Modifier.weight(1f), onManualSearch)
                DetailActionPill("Refresh", Icons.Rounded.Refresh, ObsidianTokens.Cyan, Modifier.weight(1f), onRefresh)
                DetailActionPill("Delete", Icons.Rounded.Delete, ObsidianTokens.Rose, Modifier.weight(1f)) {
                    confirmDelete = true
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                QuickCommandChip("Rescan Files", ObsidianTokens.Cyan, Modifier.weight(1f), onRescan)
                QuickCommandChip("Rename", ObsidianTokens.Emerald, Modifier.weight(1f), onRename)
                QuickCommandChip("RSS Sync", ObsidianTokens.Violet, Modifier.weight(1f), onRssSync)
            }

            if (normalizedJf.isNotBlank()) {
                Surface(
                    onClick = onOpenJellyfin,
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianTokens.VioletDim,
                    border = BorderStroke(1.dp, ObsidianTokens.Violet.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = null, tint = ObsidianTokens.Violet, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open in Jellyfin", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = ObsidianTokens.Violet)
                    }
                }
            }

            if (activities.isNotEmpty()) {
                io.github.arrdock.core.design.BackgroundActivityBanner(
                    activities = activities,
                    onDismiss = onDismissActivity
                )
            }

            if (!movie.overview.isNullOrBlank()) {
                Text(
                    text = movie.overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
            }
        }
    }

    if (confirmDelete) {
        SafeDeleteDialog(
            title = movie.title,
            sizeOnDisk = movie.sizeOnDisk,
            exclusionLabel = "Add to Radarr import list exclusion",
            onDismiss = { confirmDelete = false },
            onConfirm = { deleteFiles, addExclusion ->
                confirmDelete = false
                onDelete(deleteFiles, addExclusion)
            }
        )
    }
}

@Composable
private fun QuickCommandChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(32.dp),
        shape = RoundedCornerShape(9.dp),
        color = color.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.28f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun DetailActionPill(
    label: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(54.dp),
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.3f))
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = color, maxLines = 1)
        }
    }
}

@Composable
private fun SafeDeleteDialog(
    title: String,
    sizeOnDisk: Long,
    exclusionLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (deleteFiles: Boolean, addExclusion: Boolean) -> Unit
) {
    var deleteFiles by remember { mutableStateOf(false) }
    var addExclusion by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianTokens.CardSurfaceSolid,
        title = { Text("Remove \"$title\"?", color = ObsidianTokens.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (sizeOnDisk > 0L) "Currently using ${Formatters.bytes(sizeOnDisk)} on disk."
                    else "No media files reported on disk.",
                    style = MaterialTheme.typography.bodySmall,
                    color = ObsidianTokens.TextSecondary
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { deleteFiles = !deleteFiles }
                ) {
                    Checkbox(checked = deleteFiles, onCheckedChange = { deleteFiles = it })
                    Text(
                        text = "Delete all files from disk",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (deleteFiles) ObsidianTokens.Rose else ObsidianTokens.TextPrimary
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { addExclusion = !addExclusion }
                ) {
                    Checkbox(checked = addExclusion, onCheckedChange = { addExclusion = it })
                    Text(
                        text = exclusionLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextPrimary
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(deleteFiles, addExclusion) }) {
                Text(
                    text = if (deleteFiles) "Delete Files" else "Remove",
                    color = if (deleteFiles) ObsidianTokens.Rose else ObsidianTokens.Cyan,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = ObsidianTokens.TextSecondary)
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReleasesSheet(
    title: String,
    releases: List<ReleaseCandidate>,
    isLoading: Boolean,
    onGrab: (ReleaseCandidate) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianTokens.CardSurfaceSolid) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Interactive Search", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianTokens.Cyan,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = ObsidianTokens.Cyan)
                }
            } else if (releases.isEmpty()) {
                BentoCard {
                    Text(
                        "No releases returned by indexers.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextMuted
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().height(380.dp)
                ) {
                    items(releases, key = { "${it.indexerId}_${it.guid}" }) { rel ->
                        val scoreColor = when {
                            rel.customFormatScore > 0 -> ObsidianTokens.Emerald
                            rel.customFormatScore < 0 -> ObsidianTokens.Rose
                            else -> ObsidianTokens.TextMuted
                        }
                        BentoCard(
                            contentPadding = 10.dp,
                            accentGlow = if (!rel.rejected && rel.customFormatScore > 0) ObsidianTokens.Emerald else null
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rel.title,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (rel.rejected) ObsidianTokens.TextMuted else ObsidianTokens.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    TabularText(
                                        text = "${rel.quality} • ${Formatters.bytes(rel.sizeBytes)} • ${rel.indexer}" +
                                            if (rel.seeders != null) " • ${rel.seeders} S" else "",
                                        style = TextStyle(
                                            fontSize = 10.sp,
                                            color = if (rel.rejected) ObsidianTokens.Amber else ObsidianTokens.Emerald
                                        )
                                    )
                                    if (rel.customFormatScore != 0 || rel.customFormats.isNotEmpty()) {
                                        Spacer(Modifier.height(4.dp))
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            item {
                                                val sign = if (rel.customFormatScore > 0) "+" else ""
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = scoreColor.copy(alpha = 0.16f),
                                                    border = BorderStroke(1.dp, scoreColor.copy(alpha = 0.35f))
                                                ) {
                                                    TabularText(
                                                        text = "CF $sign${rel.customFormatScore}",
                                                        style = TextStyle(
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = scoreColor
                                                        ),
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            items(rel.customFormats.take(5)) { cfName ->
                                                Surface(
                                                    shape = RoundedCornerShape(6.dp),
                                                    color = ObsidianTokens.VioletDim,
                                                    border = BorderStroke(1.dp, ObsidianTokens.Violet.copy(alpha = 0.3f))
                                                ) {
                                                    Text(
                                                        text = cfName,
                                                        fontSize = 9.sp,
                                                        color = ObsidianTokens.Violet,
                                                        maxLines = 1,
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    if (rel.rejected && rel.rejections.isNotEmpty()) {
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = rel.rejections.first(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.Rose,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Surface(
                                    onClick = { onGrab(rel) },
                                    shape = RoundedCornerShape(10.dp),
                                    color = ObsidianTokens.CyanDim,
                                    border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = "Grab",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ObsidianTokens.Cyan,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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

private enum class CleanupFilter(val label: String) {
    ALL("All"),
    ENDED("Ended Shows"),
    UNMONITORED("Unmonitored"),
    SERIES("Series"),
    MOVIES("Movies")
}

private data class CleanupCandidate(
    val key: String,
    val title: String,
    val reason: String,
    val sizeBytes: Long,
    val isSeries: Boolean,
    val series: LibrarySeries? = null,
    val movie: LibraryMovie? = null
)

@Composable
private fun CleanupTabContent(
    seriesList: List<LibrarySeries>,
    moviesList: List<LibraryMovie>,
    onOpenSeries: (LibrarySeries) -> Unit,
    onOpenMovie: (LibraryMovie) -> Unit
) {
    var filter by remember { mutableStateOf(CleanupFilter.ALL) }

    val candidates = remember(seriesList, moviesList, filter) {
        val all = buildList {
            seriesList.forEach { s ->
                if (s.sizeOnDisk <= 0L) return@forEach
                val isEnded = s.status.equals("ended", ignoreCase = true)
                val isUnmon = !s.monitored
                if (isEnded || isUnmon || s.completionFraction >= 1f) {
                    val reason = buildString {
                        if (isEnded) append("Ended")
                        if (isUnmon) {
                            if (isNotEmpty()) append(" • ")
                            append("Unmonitored")
                        }
                        if (isEmpty() && s.completionFraction >= 1f) append("Completed")
                    }
                    add(
                        CleanupCandidate(
                            key = "s_${s.id}",
                            title = s.title,
                            reason = "$reason • ${s.episodeFileCount}/${s.totalEpisodeCount} eps",
                            sizeBytes = s.sizeOnDisk,
                            isSeries = true,
                            series = s
                        )
                    )
                }
            }
            moviesList.forEach { m ->
                if (!m.hasFile || m.sizeOnDisk <= 0L) return@forEach
                val reason = if (!m.monitored) "Unmonitored Movie" else "On Disk (${m.year ?: ""})"
                add(
                    CleanupCandidate(
                        key = "m_${m.id}",
                        title = m.title,
                        reason = reason.trim(),
                        sizeBytes = m.sizeOnDisk,
                        isSeries = false,
                        movie = m
                    )
                )
            }
        }
        val filtered = when (filter) {
            CleanupFilter.ALL -> all
            CleanupFilter.ENDED -> all.filter { it.isSeries && it.series?.status.equals("ended", ignoreCase = true) }
            CleanupFilter.UNMONITORED -> all.filter { (it.isSeries && it.series?.monitored == false) || (!it.isSeries && it.movie?.monitored == false) }
            CleanupFilter.SERIES -> all.filter { it.isSeries }
            CleanupFilter.MOVIES -> all.filter { !it.isSeries }
        }
        filtered.sortedByDescending { it.sizeBytes }
    }

    val totalBytes = remember(candidates) { candidates.sumOf { it.sizeBytes } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = ObsidianTokens.ScreenPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BentoCard(accentGlow = ObsidianTokens.Rose, contentPadding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("STORAGE CLEANUP ASSISTANT", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Rose)
                    Spacer(Modifier.height(2.dp))
                    TabularText(
                        text = Formatters.bytes(totalBytes),
                        style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ObsidianTokens.TextPrimary)
                    )
                }
                TabularText(
                    text = "${candidates.size} item(s)",
                    style = TextStyle(fontSize = 11.sp, color = ObsidianTokens.TextSecondary)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Tap any item to inspect details or safely remove files from disk.",
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianTokens.TextMuted
            )
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CleanupFilter.entries) { f ->
                FilterChip(
                    selected = filter == f,
                    onClick = { filter = f },
                    label = { Text(f.label, fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ObsidianTokens.RoseDim,
                        selectedLabelColor = ObsidianTokens.Rose,
                        containerColor = ObsidianTokens.CardSurfaceSolid,
                        labelColor = ObsidianTokens.TextSecondary
                    )
                )
            }
        }

        if (candidates.isEmpty()) {
            EmptyLibraryCard("No cleanup candidates found for this filter.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(candidates, key = { it.key }) { item ->
                    val accent = if (item.isSeries) ObsidianTokens.Cyan else ObsidianTokens.Emerald
                    BentoCard(
                        contentPadding = 12.dp,
                        onClick = {
                            if (item.isSeries) item.series?.let(onOpenSeries)
                            else item.movie?.let(onOpenMovie)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = ObsidianTokens.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.reason,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accent,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = ObsidianTokens.RoseDim,
                                border = BorderStroke(1.dp, ObsidianTokens.Rose.copy(alpha = 0.35f))
                            ) {
                                TabularText(
                                    text = Formatters.bytes(item.sizeBytes),
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = ObsidianTokens.Rose
                                    ),
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

