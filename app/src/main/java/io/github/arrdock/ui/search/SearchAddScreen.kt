package io.github.arrdock.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.design.BentoCard
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.media.PosterImage
import io.github.arrdock.core.media.PosterLoader
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.MediaSearchResult
import io.github.arrdock.core.model.QualityProfile
import io.github.arrdock.core.model.RootFolder
import io.github.arrdock.core.model.SeriesMonitorMode
import io.github.arrdock.core.model.ServiceType

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchAddScreen(
    selectedType: ServiceType,
    results: List<MediaSearchResult>,
    isSearching: Boolean,
    statusMessage: String?,
    addProfiles: List<QualityProfile>,
    addFolders: List<RootFolder>,
    preferredProfileId: Int? = null,
    preferredFolder: String? = null,
    isLoadingAddOptions: Boolean,
    posterLoader: PosterLoader? = null,
    onSelectType: (ServiceType) -> Unit,
    onSearch: (String) -> Unit,
    onRequestAddOptions: (ServiceType) -> Unit,
    onConfirmAdd: (MediaSearchResult, Int, String, SeriesMonitorMode, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    var query by remember { mutableStateOf("") }
    var pendingItem by remember { mutableStateOf<MediaSearchResult?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = ObsidianTokens.ScreenPadding)
    ) {
        Spacer(Modifier.height(12.dp))
        Text("Quick Search & Add", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(ServiceType.RADARR to "Movies", ServiceType.SONARR to "Series").forEach { (type, label) ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = { onSelectType(type) },
                    label = { Text(label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = if (type == ServiceType.SONARR) ObsidianTokens.CyanDim else ObsidianTokens.EmeraldDim,
                        selectedLabelColor = if (type == ServiceType.SONARR) ObsidianTokens.Cyan else ObsidianTokens.Emerald,
                        containerColor = ObsidianTokens.CardSurfaceSolid,
                        labelColor = ObsidianTokens.TextSecondary
                    )
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = {
                Text(
                    if (selectedType == ServiceType.SONARR) "Search TV series…" else "Search movies…",
                    color = ObsidianTokens.TextMuted
                )
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ObsidianTokens.Cyan) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { if (query.isNotBlank()) onSearch(query) }),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(8.dp))
        if (!statusMessage.isNullOrBlank()) {
            Text(
                text = statusMessage,
                style = MaterialTheme.typography.bodySmall,
                color = ObsidianTokens.Amber
            )
            Spacer(Modifier.height(6.dp))
        }

        if (isSearching) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                CircularProgressIndicator(color = ObsidianTokens.Cyan)
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(results, key = { "${it.type.name}_${it.externalId}" }) { item ->
                    BentoCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            if (posterLoader != null) {
                                PosterImage(
                                    loader = posterLoader,
                                    url = item.posterUrl,
                                    title = item.title,
                                    cornerRadius = 10.dp,
                                    accentColor = if (item.type == ServiceType.SONARR) ObsidianTokens.Cyan else ObsidianTokens.Emerald,
                                    modifier = Modifier.width(48.dp).height(72.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        append(item.title)
                                        if (item.year != null) append(" (${item.year})")
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = ObsidianTokens.TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!item.overview.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = item.overview,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ObsidianTokens.TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            FilledTonalButton(
                                onClick = {
                                    if (!item.alreadyAdded) {
                                        pendingItem = item
                                        onRequestAddOptions(item.type)
                                    }
                                },
                                enabled = !item.alreadyAdded,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = if (item.alreadyAdded) ObsidianTokens.EmeraldDim else ObsidianTokens.CyanDim,
                                    contentColor = if (item.alreadyAdded) ObsidianTokens.Emerald else ObsidianTokens.Cyan
                                )
                            ) {
                                Icon(
                                    imageVector = if (item.alreadyAdded) Icons.Rounded.Check else Icons.Rounded.Add,
                                    contentDescription = null
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(if (item.alreadyAdded) "Added" else "Add", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingItem?.let { item ->
        var selectedProfileId by remember(addProfiles, preferredProfileId) {
            mutableStateOf(
                addProfiles.firstOrNull { it.id == preferredProfileId }?.id
                    ?: addProfiles.firstOrNull()?.id
            )
        }
        var selectedFolder by remember(addFolders, preferredFolder) {
            mutableStateOf(
                addFolders.firstOrNull { it.path == preferredFolder }?.path
                    ?: addFolders.firstOrNull()?.path
            )
        }
        var selectedMonitorMode by remember { mutableStateOf(SeriesMonitorMode.ALL) }
        var searchOnAdd by remember { mutableStateOf(true) }

        ModalBottomSheet(
            onDismissRequest = { pendingItem = null },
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
                    text = "Add to ${item.type.label}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = ObsidianTokens.TextPrimary
                )
                Text(
                    text = buildString {
                        append(item.title)
                        if (item.year != null) append(" (${item.year})")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = ObsidianTokens.Cyan
                )

                if (isLoadingAddOptions) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = ObsidianTokens.Cyan)
                    }
                } else {
                    Text("QUALITY PROFILE", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        addProfiles.forEach { profile ->
                            FilterChip(
                                selected = selectedProfileId == profile.id,
                                onClick = { selectedProfileId = profile.id },
                                label = { Text(profile.name, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ObsidianTokens.CyanDim,
                                    selectedLabelColor = ObsidianTokens.Cyan,
                                    containerColor = ObsidianTokens.Surface,
                                    labelColor = ObsidianTokens.TextSecondary
                                )
                            )
                        }
                    }

                    Text("ROOT FOLDER", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        addFolders.forEach { folder ->
                            FilterChip(
                                selected = selectedFolder == folder.path,
                                onClick = { selectedFolder = folder.path },
                                label = {
                                    Text(
                                        "${folder.path} (${Formatters.bytes(folder.freeSpaceBytes)})",
                                        fontSize = 11.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ObsidianTokens.EmeraldDim,
                                    selectedLabelColor = ObsidianTokens.Emerald,
                                    containerColor = ObsidianTokens.Surface,
                                    labelColor = ObsidianTokens.TextSecondary
                                )
                            )
                        }
                    }

                    if (item.type == ServiceType.SONARR) {
                        Text("MONITOR MODE", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SeriesMonitorMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = selectedMonitorMode == mode,
                                    onClick = { selectedMonitorMode = mode },
                                    label = { Text(mode.label, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ObsidianTokens.VioletDim,
                                        selectedLabelColor = ObsidianTokens.Violet,
                                        containerColor = ObsidianTokens.Surface,
                                        labelColor = ObsidianTokens.TextSecondary
                                    )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Start search immediately on add",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextPrimary
                        )
                        Switch(checked = searchOnAdd, onCheckedChange = { searchOnAdd = it })
                    }

                    FilledTonalButton(
                        onClick = {
                            val pid = selectedProfileId
                            val path = selectedFolder
                            if (pid != null && path != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onConfirmAdd(item, pid, path, selectedMonitorMode, searchOnAdd)
                                pendingItem = null
                            }
                        },
                        enabled = selectedProfileId != null && selectedFolder != null,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ObsidianTokens.CyanDim,
                            contentColor = ObsidianTokens.Cyan
                        )
                    ) {
                        Text("Add & Start Search", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
