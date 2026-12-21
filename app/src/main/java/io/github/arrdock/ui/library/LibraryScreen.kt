package io.github.arrdock.ui.library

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import io.github.arrdock.core.model.EpisodeState
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.LibraryMovie
import io.github.arrdock.core.model.LibrarySeries
import io.github.arrdock.core.model.MediaSearchResult
import io.github.arrdock.core.model.QualityProfile
import io.github.arrdock.core.model.ReleaseCandidate
import io.github.arrdock.core.model.RootFolder
import io.github.arrdock.core.model.SeriesEpisode
import io.github.arrdock.core.model.SeriesMonitorMode
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.ui.search.SearchAddScreen

private enum class LibraryTab(val label: String) {
    SERIES("Series"),
    MOVIES("Movies"),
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
    seriesList: List<LibrarySeries>,
    moviesList: List<LibraryMovie>,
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
    onRefreshSeries: (LibrarySeries) -> Unit,
    onDeleteSeries: (LibrarySeries, Boolean, Boolean) -> Unit,
    onToggleMovieMonitored: (LibraryMovie) -> Unit,
    onSearchMovie: (LibraryMovie) -> Unit,
    onManualSearchMovie: (LibraryMovie) -> Unit = {},
    onRefreshMovie: (LibraryMovie) -> Unit,
    onDeleteMovie: (LibraryMovie, Boolean, Boolean) -> Unit,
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
    var tab by remember { mutableStateOf(LibraryTab.SERIES) }
    var isGridView by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var seriesFilter by remember { mutableStateOf(SeriesFilter.ALL) }
    var movieFilter by remember { mutableStateOf(MovieFilter.ALL) }
    var sort by remember { mutableStateOf(LibrarySort.TITLE) }

    var selectedSeries by remember { mutableStateOf<LibrarySeries?>(null) }
    var selectedMovie by remember { mutableStateOf<LibraryMovie?>(null) }

    LaunchedEffect(Unit) {
        if (seriesList.isEmpty() && moviesList.isEmpty()) {
            onRefreshLibrary()
        }
    }

    // Keep open details sheet synced with latest state (e.g. monitor toggle)
    val liveSelectedSeries = selectedSeries?.let { sel -> seriesList.firstOrNull { it.id == sel.id } }
    val liveSelectedMovie = selectedMovie?.let { sel -> moviesList.firstOrNull { it.id == sel.id } }

    Column(modifier = modifier.fillMaxSize()) {
        // Header & Top Segmented Pills
        Column(modifier = Modifier.padding(horizontal = ObsidianTokens.ScreenPadding, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Library", style = MaterialTheme.typography.headlineSmall)
                if (tab != LibraryTab.ADD) {
                    Row {
                        IconButton(onClick = { isGridView = !isGridView }) {
                            Icon(
                                imageVector = if (isGridView) Icons.Rounded.ViewAgenda else Icons.Rounded.GridView,
                                contentDescription = "Toggle Grid/List",
                                tint = ObsidianTokens.Cyan
                            )
                        }
                        IconButton(onClick = onRefreshLibrary) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Library",
                                tint = ObsidianTokens.Cyan
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LibraryTab.entries.forEach { t ->
                    val accent = when (t) {
                        LibraryTab.SERIES -> ObsidianTokens.Cyan
                        LibraryTab.MOVIES -> ObsidianTokens.Emerald
                        LibraryTab.ADD -> ObsidianTokens.Violet
                    }
                    FilterChip(
                        selected = tab == t,
                        onClick = { tab = t },
                        label = {
                            Text(
                                text = when (t) {
                                    LibraryTab.SERIES -> "Series (${seriesList.size})"
                                    LibraryTab.MOVIES -> "Movies (${moviesList.size})"
                                    LibraryTab.ADD -> "Add"
                                },
                                fontSize = 12.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.16f),
                            selectedLabelColor = accent,
                            containerColor = ObsidianTokens.CardSurfaceSolid,
                            labelColor = ObsidianTokens.TextSecondary
                        )
                    )
                }
            }

            if (!libraryStatus.isNullOrBlank() && tab != LibraryTab.ADD) {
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

            LibraryTab.SERIES -> {
                val filtered = remember(seriesList, seriesFilter, sort, query) {
                    val base = when (seriesFilter) {
                        SeriesFilter.ALL -> seriesList
                        SeriesFilter.CONTINUING -> seriesList.filter { it.status.equals("continuing", ignoreCase = true) }
                        SeriesFilter.ENDED -> seriesList.filter { it.status.equals("ended", ignoreCase = true) }
                        SeriesFilter.MISSING -> seriesList.filter { it.hasMissing }
                        SeriesFilter.UNMONITORED -> seriesList.filter { !it.monitored }
                    }
                    val searched = if (query.isBlank()) base else base.filter { it.title.contains(query.trim(), ignoreCase = true) }
                    when (sort) {
                        LibrarySort.TITLE -> searched.sortedBy { it.title.lowercase() }
                        LibrarySort.SIZE -> searched.sortedByDescending { it.sizeOnDisk }
                        LibrarySort.COMPLETION -> searched.sortedBy { it.completionFraction }
                    }
                }

                LibraryControlsBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Filter series…",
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
                    }
                )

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
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(ObsidianTokens.ScreenPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { series ->
                                PosterGridTile(
                                    loader = posterLoader,
                                    url = series.posterUrl,
                                    fallbackUrl = series.fallbackPosterUrl,
                                    title = series.title,
                                    apiKey = sonarrConfig.apiKey,
                                    allowSelfSignedTls = sonarrConfig.allowSelfSignedTls,
                                    badge = "${series.episodeFileCount}/${series.totalEpisodeCount}",
                                    accentColor = if (series.hasMissing) ObsidianTokens.Amber else ObsidianTokens.Cyan,
                                    onClick = { selectedSeries = series }
                                )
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
                                SeriesBentoRow(
                                    series = series,
                                    loader = posterLoader,
                                    apiKey = sonarrConfig.apiKey,
                                    allowSelfSignedTls = sonarrConfig.allowSelfSignedTls,
                                    onToggleMonitored = { onToggleSeriesMonitored(series) },
                                    onClick = { selectedSeries = series }
                                )
                            }
                        }
                    }
                }
            }

            LibraryTab.MOVIES -> {
                val filtered = remember(moviesList, movieFilter, sort, query) {
                    val base = when (movieFilter) {
                        MovieFilter.ALL -> moviesList
                        MovieFilter.AVAILABLE -> moviesList.filter { it.hasFile }
                        MovieFilter.MISSING -> moviesList.filter { it.monitored && !it.hasFile }
                        MovieFilter.UNMONITORED -> moviesList.filter { !it.monitored }
                    }
                    val searched = if (query.isBlank()) base else base.filter { it.title.contains(query.trim(), ignoreCase = true) }
                    when (sort) {
                        LibrarySort.TITLE -> searched.sortedBy { it.title.lowercase() }
                        LibrarySort.SIZE -> searched.sortedByDescending { it.sizeOnDisk }
                        LibrarySort.COMPLETION -> searched.sortedBy { if (it.hasFile) 1f else 0f }
                    }
                }

                LibraryControlsBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Filter movies…",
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
                    }
                )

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
                            columns = GridCells.Fixed(3),
                            contentPadding = PaddingValues(ObsidianTokens.ScreenPadding),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.id }) { movie ->
                                PosterGridTile(
                                    loader = posterLoader,
                                    url = movie.posterUrl,
                                    fallbackUrl = movie.fallbackPosterUrl,
                                    title = movie.title,
                                    apiKey = radarrConfig.apiKey,
                                    allowSelfSignedTls = radarrConfig.allowSelfSignedTls,
                                    badge = if (movie.hasFile) Formatters.bytes(movie.sizeOnDisk) else "Missing",
                                    accentColor = if (movie.hasFile) ObsidianTokens.Emerald else ObsidianTokens.Amber,
                                    onClick = { selectedMovie = movie }
                                )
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
                                MovieBentoRow(
                                    movie = movie,
                                    loader = posterLoader,
                                    apiKey = radarrConfig.apiKey,
                                    allowSelfSignedTls = radarrConfig.allowSelfSignedTls,
                                    onToggleMonitored = { onToggleMovieMonitored(movie) },
                                    onClick = { selectedMovie = movie }
                                )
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
            seasonEpisodes = seasonEpisodes,
            loadingSeasonKey = loadingSeasonKey,
            onDismiss = { selectedSeries = null },
            onToggleMonitored = { onToggleSeriesMonitored(series) },
            onSearchMissing = { onSearchMissingSeries(series) },
            onSearchSeason = { seasonNum -> onSearchSeason(series, seasonNum) },
            onLoadSeasonEpisodes = { seasonNum -> onLoadSeasonEpisodes(series.id, seasonNum) },
            onToggleEpisodeMonitored = { ep -> onToggleEpisodeMonitored(series.id, ep) },
            onSearchEpisode = onSearchEpisode,
            onManualSearchEpisode = onManualSearchEpisode,
            onUpdateMonitorMode = { mode -> onUpdateSeriesMonitorMode(series, mode) },
            onRefresh = { onRefreshSeries(series) },
            onDelete = { deleteFiles, addExclusion ->
                onDeleteSeries(series, deleteFiles, addExclusion)
                selectedSeries = null
            }
        )
    }

    liveSelectedMovie?.let { movie ->
        MovieDetailsSheet(
            movie = movie,
            loader = posterLoader,
            apiKey = radarrConfig.apiKey,
            allowSelfSignedTls = radarrConfig.allowSelfSignedTls,
            onDismiss = { selectedMovie = null },
            onToggleMonitored = { onToggleMovieMonitored(movie) },
            onSearch = { onSearchMovie(movie) },
            onManualSearch = { onManualSearchMovie(movie) },
            onRefresh = { onRefreshMovie(movie) },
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
}

@Composable
private fun LibraryControlsBar(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    sort: LibrarySort,
    onSortChange: (LibrarySort) -> Unit,
    filterContent: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = ObsidianTokens.ScreenPadding)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text(placeholder, color = ObsidianTokens.TextMuted) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ObsidianTokens.Cyan) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(6.dp))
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
        Spacer(Modifier.height(4.dp))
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
    loader: PosterLoader,
    apiKey: String?,
    allowSelfSignedTls: Boolean,
    onToggleMonitored: () -> Unit,
    onClick: () -> Unit
) {
    val accent = when {
        !movie.monitored -> ObsidianTokens.TextMuted
        movie.hasFile -> ObsidianTokens.Emerald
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
                        append(if (movie.hasFile) "Downloaded • ${Formatters.bytes(movie.sizeOnDisk)}" else "Missing")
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
    seasonEpisodes: Map<String, List<SeriesEpisode>>,
    loadingSeasonKey: String?,
    onDismiss: () -> Unit,
    onToggleMonitored: () -> Unit,
    onSearchMissing: () -> Unit,
    onSearchSeason: (Int) -> Unit,
    onLoadSeasonEpisodes: (Int) -> Unit,
    onToggleEpisodeMonitored: (SeriesEpisode) -> Unit,
    onSearchEpisode: (SeriesEpisode) -> Unit,
    onManualSearchEpisode: (SeriesEpisode) -> Unit,
    onUpdateMonitorMode: (SeriesMonitorMode) -> Unit = {},
    onRefresh: () -> Unit,
    onDelete: (Boolean, Boolean) -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }
    var expandedSeason by remember { mutableStateOf<Int?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianTokens.CardSurfaceSolid) {
        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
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
                        accentColor = ObsidianTokens.Cyan,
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

                    BentoCard(
                        contentPadding = 12.dp,
                        onClick = {
                            if (isExpanded) {
                                expandedSeason = null
                            } else {
                                expandedSeason = season.seasonNumber
                                if (episodes.isEmpty()) {
                                    onLoadSeasonEpisodes(season.seasonNumber)
                                }
                            }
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
                            IconButton(onClick = { onSearchSeason(season.seasonNumber) }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Search Season", tint = ObsidianTokens.Cyan)
                            }
                        }

                        if (isExpanded) {
                            Spacer(Modifier.height(10.dp))
                            if (isLoadingEps) {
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
                                        val dotColor = when (ep.state) {
                                            EpisodeState.DOWNLOADED -> ObsidianTokens.Emerald
                                            EpisodeState.MISSING -> ObsidianTokens.Amber
                                            EpisodeState.UNAIRED -> ObsidianTokens.Cyan
                                            EpisodeState.TBA, EpisodeState.UNMONITORED -> ObsidianTokens.TextMuted
                                        }
                                        val labelColor = when (ep.state) {
                                            EpisodeState.DOWNLOADED -> ObsidianTokens.Emerald
                                            EpisodeState.MISSING -> ObsidianTokens.Amber
                                            EpisodeState.UNAIRED -> ObsidianTokens.Cyan
                                            EpisodeState.TBA, EpisodeState.UNMONITORED -> ObsidianTokens.TextMuted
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
                                                    text = ep.statusText,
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
private fun MovieDetailsSheet(
    movie: LibraryMovie,
    loader: PosterLoader,
    apiKey: String?,
    allowSelfSignedTls: Boolean,
    onDismiss: () -> Unit,
    onToggleMonitored: () -> Unit,
    onSearch: () -> Unit,
    onManualSearch: () -> Unit,
    onRefresh: () -> Unit,
    onDelete: (Boolean, Boolean) -> Unit
) {
    var confirmDelete by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianTokens.CardSurfaceSolid) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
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
                    accentColor = ObsidianTokens.Emerald,
                    modifier = Modifier.width(72.dp).height(108.dp)
                )
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(movie.title, style = MaterialTheme.typography.titleMedium, color = ObsidianTokens.TextPrimary)
                    Spacer(Modifier.height(4.dp))
                    TabularText(
                        text = "${movie.year ?: ""} • ${if (movie.hasFile) Formatters.bytes(movie.sizeOnDisk) else "Missing"}",
                        style = TextStyle(fontSize = 11.sp, color = if (movie.hasFile) ObsidianTokens.Emerald else ObsidianTokens.Amber)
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
                    modifier = Modifier.fillMaxWidth().height(360.dp)
                ) {
                    items(releases, key = { "${it.indexerId}_${it.guid}" }) { rel ->
                        BentoCard(contentPadding = 10.dp) {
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
