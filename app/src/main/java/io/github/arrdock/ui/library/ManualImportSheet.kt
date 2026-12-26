package io.github.arrdock.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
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
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.design.TabularText
import io.github.arrdock.core.model.FilesystemListing
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.LibraryMovie
import io.github.arrdock.core.model.LibrarySeries
import io.github.arrdock.core.model.ManualImportCandidate
import io.github.arrdock.core.model.SeriesEpisode
import io.github.arrdock.core.model.ServiceType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualImportSheet(
    candidates: List<ManualImportCandidate>,
    isLoading: Boolean,
    seriesList: List<LibrarySeries> = emptyList(),
    moviesList: List<LibraryMovie> = emptyList(),
    seasonEpisodes: Map<String, List<SeriesEpisode>> = emptyMap(),
    loadingSeasonKey: String? = null,
    onLoadSeasonEpisodes: (Int, Int) -> Unit = { _, _ -> },
    defaultSonarrFolder: String = "",
    defaultRadarrFolder: String = "",
    fsListing: FilesystemListing = FilesystemListing(),
    isLoadingFs: Boolean = false,
    fsError: String? = null,
    onBrowseFs: (ServiceType, String) -> Unit = { _, _ -> },
    onClearFs: () -> Unit = {},
    onScan: (ServiceType, String) -> Unit,
    onImport: (ManualImportCandidate, String) -> Unit,
    onDismiss: () -> Unit
) {
    var source by remember { mutableStateOf(ServiceType.SONARR) }
    var folder by remember(source) {
        mutableStateOf(if (source == ServiceType.SONARR) defaultSonarrFolder else defaultRadarrFolder)
    }
    var importMode by remember { mutableStateOf("move") }
    var showFolderBrowser by remember { mutableStateOf(false) }
    val matchOverrides = remember { mutableStateMapOf<String, Pair<Int, String>>() }
    val episodeOverrides = remember { mutableStateMapOf<String, List<Int>>() }
    val episodeLabels = remember { mutableStateMapOf<String, String>() }
    var pickingFor by remember { mutableStateOf<ManualImportCandidate?>(null) }
    var pickingEpisodesFor by remember { mutableStateOf<Pair<ManualImportCandidate, LibrarySeries>?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianTokens.CardSurfaceSolid) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Manual Import Browser", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(ServiceType.SONARR, ServiceType.RADARR).forEach { svc ->
                    val accent = if (svc == ServiceType.SONARR) ObsidianTokens.Cyan else ObsidianTokens.Emerald
                    FilterChip(
                        selected = source == svc,
                        onClick = { source = svc },
                        label = { Text(svc.label, fontSize = 11.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.18f),
                            selectedLabelColor = accent,
                            containerColor = ObsidianTokens.Surface,
                            labelColor = ObsidianTokens.TextSecondary
                        )
                    )
                }
                Spacer(Modifier.weight(1f))
                listOf("move" to "Move", "copy" to "Copy").forEach { (mode, label) ->
                    FilterChip(
                        selected = importMode == mode,
                        onClick = { importMode = mode },
                        label = { Text(label, fontSize = 10.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ObsidianTokens.VioletDim,
                            selectedLabelColor = ObsidianTokens.Violet,
                            containerColor = ObsidianTokens.Surface,
                            labelColor = ObsidianTokens.TextMuted
                        )
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = folder,
                    onValueChange = { folder = it },
                    label = { Text("Folder path (e.g. /downloads)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showFolderBrowser = true }) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = "Browse server folders",
                        tint = ObsidianTokens.Cyan
                    )
                }
                Surface(
                    onClick = { onScan(source, folder) },
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianTokens.CyanDim,
                    border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "Scan",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ObsidianTokens.Cyan,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }

            if (isLoading) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = ObsidianTokens.Cyan)
                }
            } else if (candidates.isEmpty()) {
                BentoCard {
                    Text(
                        text = "Enter a downloads folder and tap Scan to inspect mismatched or pending files.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.TextMuted
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().height(340.dp)
                ) {
                    items(candidates, key = { it.path }) { item ->
                        val override = matchOverrides[item.path]
                        val epOverride = episodeOverrides[item.path]
                        val resolved = item.copy(
                            seriesId = if (override != null && item.source == ServiceType.SONARR) override.first else item.seriesId,
                            movieId = if (override != null && item.source == ServiceType.RADARR) override.first else item.movieId,
                            episodeIds = epOverride ?: item.episodeIds,
                            targetLabel = buildString {
                                val base = override?.second ?: item.targetLabel.ifBlank { "Unmatched" }
                                append(base)
                                val epLbl = episodeLabels[item.path]
                                if (!epLbl.isNullOrBlank()) append(" • $epLbl")
                            }
                        )
                        val hasMatch = resolved.seriesId != null || resolved.movieId != null
                        val canPick = (item.source == ServiceType.SONARR && seriesList.isNotEmpty()) ||
                            (item.source == ServiceType.RADARR && moviesList.isNotEmpty())
                        val matchedSeries = if (item.source == ServiceType.SONARR && resolved.seriesId != null) {
                            seriesList.firstOrNull { it.id == resolved.seriesId }
                        } else null

                        BentoCard(contentPadding = 10.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = resolved.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ObsidianTokens.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TabularText(
                                        text = "${resolved.quality} • ${Formatters.bytes(resolved.sizeBytes)} • ${resolved.targetLabel}",
                                        style = TextStyle(
                                            fontSize = 10.sp,
                                            color = if (hasMatch) ObsidianTokens.Emerald else ObsidianTokens.Amber
                                        )
                                    )
                                    if (resolved.episodeIds.isNotEmpty()) {
                                        Text(
                                            text = "${resolved.episodeIds.size} episode(s) mapped",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.Cyan
                                        )
                                    }
                                    if (resolved.rejections.isNotEmpty()) {
                                        Text(
                                            text = resolved.rejections.first(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.Rose,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    if (canPick) {
                                        Surface(
                                            onClick = { pickingFor = item },
                                            shape = RoundedCornerShape(8.dp),
                                            color = ObsidianTokens.CyanDim,
                                            border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = if (hasMatch) "Change" else "Match",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ObsidianTokens.Cyan,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (matchedSeries != null && matchedSeries.seasons.isNotEmpty()) {
                                        Surface(
                                            onClick = { pickingEpisodesFor = item to matchedSeries },
                                            shape = RoundedCornerShape(8.dp),
                                            color = ObsidianTokens.VioletDim,
                                            border = BorderStroke(1.dp, ObsidianTokens.Violet.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = if (resolved.episodeIds.isNotEmpty()) "Eps (${resolved.episodeIds.size})" else "Episodes",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ObsidianTokens.Violet,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    if (hasMatch) {
                                        Surface(
                                            onClick = { onImport(resolved, importMode) },
                                            shape = RoundedCornerShape(8.dp),
                                            color = ObsidianTokens.EmeraldDim,
                                            border = BorderStroke(1.dp, ObsidianTokens.Emerald.copy(alpha = 0.4f))
                                        ) {
                                            Text(
                                                text = "Import",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = ObsidianTokens.Emerald,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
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

    if (showFolderBrowser) {
        ServerFileBrowserSheet(
            title = "Browse ${source.label} Folder",
            initialPath = folder,
            listing = fsListing,
            isLoading = isLoadingFs,
            error = fsError,
            onBrowse = { target -> onBrowseFs(source, target) },
            onSelect = { selected ->
                folder = selected
                showFolderBrowser = false
                onClearFs()
            },
            onDismiss = {
                showFolderBrowser = false
                onClearFs()
            }
        )
    }

    pickingFor?.let { targetCandidate ->
        val isSonarr = targetCandidate.source == ServiceType.SONARR
        var filterText by remember(targetCandidate.path) { mutableStateOf("") }
        val choices = remember(isSonarr, filterText, seriesList, moviesList) {
            val q = filterText.trim()
            if (isSonarr) {
                seriesList
                    .filter { q.isBlank() || it.title.contains(q, ignoreCase = true) }
                    .sortedBy { it.title.lowercase() }
                    .map { it.id to it.title }
            } else {
                moviesList
                    .filter { q.isBlank() || it.title.contains(q, ignoreCase = true) }
                    .sortedBy { it.title.lowercase() }
                    .map { it.id to "${it.title} (${it.year})" }
            }
        }
        AlertDialog(
            onDismissRequest = { pickingFor = null },
            containerColor = ObsidianTokens.CardSurfaceSolid,
            title = { Text(if (isSonarr) "Pick Series" else "Pick Movie", color = ObsidianTokens.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = filterText,
                        onValueChange = { filterText = it },
                        label = { Text("Filter title…") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyColumn(modifier = Modifier.fillMaxWidth().height(260.dp)) {
                        items(choices, key = { it.first }) { (id, label) ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodySmall,
                                color = ObsidianTokens.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        matchOverrides[targetCandidate.path] = id to label
                                        episodeOverrides.remove(targetCandidate.path)
                                        episodeLabels.remove(targetCandidate.path)
                                        pickingFor = null
                                        if (isSonarr) {
                                            seriesList.firstOrNull { it.id == id }?.let { picked ->
                                                if (picked.seasons.isNotEmpty()) {
                                                    pickingEpisodesFor = targetCandidate to picked
                                                }
                                            }
                                        }
                                    }
                                    .padding(vertical = 10.dp, horizontal = 4.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { pickingFor = null }) {
                    Text("Close", color = ObsidianTokens.TextSecondary)
                }
            }
        )
    }

    pickingEpisodesFor?.let { (targetCandidate, series) ->
        val defaultSeason = series.seasons.firstOrNull { it.seasonNumber > 0 }?.seasonNumber
            ?: series.seasons.first().seasonNumber
        var selectedSeason by remember(series.id) { mutableStateOf(defaultSeason) }
        val key = "${series.id}:$selectedSeason"
        val episodes = seasonEpisodes[key].orEmpty()
        var chosenIds by remember(targetCandidate.path) {
            mutableStateOf((episodeOverrides[targetCandidate.path] ?: targetCandidate.episodeIds).toSet())
        }

        LaunchedEffect(series.id, selectedSeason) {
            if (seasonEpisodes[key] == null) {
                onLoadSeasonEpisodes(series.id, selectedSeason)
            }
        }

        AlertDialog(
            onDismissRequest = { pickingEpisodesFor = null },
            containerColor = ObsidianTokens.CardSurfaceSolid,
            title = {
                Column {
                    Text("Map Episodes", color = ObsidianTokens.TextPrimary)
                    Text(
                        text = series.title,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.Cyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(series.seasons, key = { it.seasonNumber }) { s ->
                            val lbl = if (s.seasonNumber == 0) "Specials" else "S${s.seasonNumber.toString().padStart(2, '0')}"
                            FilterChip(
                                selected = selectedSeason == s.seasonNumber,
                                onClick = { selectedSeason = s.seasonNumber },
                                label = { Text(lbl, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ObsidianTokens.VioletDim,
                                    selectedLabelColor = ObsidianTokens.Violet,
                                    containerColor = ObsidianTokens.Surface,
                                    labelColor = ObsidianTokens.TextSecondary
                                )
                            )
                        }
                    }
                    if (loadingSeasonKey == key) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(color = ObsidianTokens.Violet)
                        }
                    } else if (episodes.isEmpty()) {
                        Text(
                            text = "No episodes loaded for this season.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextMuted
                        )
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().height(240.dp)) {
                            items(episodes, key = { it.id }) { ep ->
                                val checked = ep.id in chosenIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            chosenIds = if (checked) chosenIds - ep.id else chosenIds + ep.id
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { isOn ->
                                            chosenIds = if (isOn) chosenIds + ep.id else chosenIds - ep.id
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        TabularText(
                                            text = "S${ep.seasonNumber}E${ep.episodeNumber.toString().padStart(2, '0')} • ${ep.title}",
                                            style = TextStyle(fontSize = 12.sp, color = ObsidianTokens.TextPrimary),
                                            maxLines = 1
                                        )
                                        Text(
                                            text = ep.statusText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (ep.hasFile) ObsidianTokens.Emerald else ObsidianTokens.TextMuted,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val sortedIds = chosenIds.toList().sorted()
                    if (sortedIds.isNotEmpty()) {
                        episodeOverrides[targetCandidate.path] = sortedIds
                        val pickedLabels = episodes
                            .filter { it.id in chosenIds }
                            .sortedBy { it.episodeNumber }
                            .joinToString(", ") { "E${it.episodeNumber.toString().padStart(2, '0')}" }
                        episodeLabels[targetCandidate.path] = if (pickedLabels.isNotBlank()) {
                            "S${selectedSeason.toString().padStart(2, '0')} $pickedLabels"
                        } else {
                            "${sortedIds.size} eps"
                        }
                    }
                    pickingEpisodesFor = null
                }) {
                    Text("Apply (${chosenIds.size})", color = ObsidianTokens.Emerald, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { pickingEpisodesFor = null }) {
                    Text("Cancel", color = ObsidianTokens.TextSecondary)
                }
            }
        )
    }
}
