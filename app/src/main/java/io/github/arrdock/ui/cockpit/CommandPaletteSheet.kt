package io.github.arrdock.ui.cockpit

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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.design.TabularText
import io.github.arrdock.core.model.CalendarEntry
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.LibraryMovie
import io.github.arrdock.core.model.LibrarySeries
import io.github.arrdock.core.model.ProwlarrSearchResult
import io.github.arrdock.core.model.TorrentItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandPaletteSheet(
    seriesList: List<LibrarySeries>,
    moviesList: List<LibraryMovie>,
    torrents: List<TorrentItem>,
    calendar: List<CalendarEntry>,
    prowlarrConfigured: Boolean,
    prowlarrResults: List<ProwlarrSearchResult>,
    isSearchingProwlarr: Boolean,
    onSearchProwlarr: (String) -> Unit,
    onSendProwlarrToQbit: (ProwlarrSearchResult) -> Unit,
    onJumpToLibrary: (String) -> Unit,
    onJumpToQueue: () -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()

    val matchedSeries = remember(seriesList, q) {
        if (q.isBlank()) seriesList.take(3)
        else seriesList.filter { it.title.contains(q, ignoreCase = true) }.take(6)
    }
    val matchedMovies = remember(moviesList, q) {
        if (q.isBlank()) moviesList.take(3)
        else moviesList.filter { it.title.contains(q, ignoreCase = true) }.take(6)
    }
    val matchedTorrents = remember(torrents, q) {
        if (q.isBlank()) torrents.take(3)
        else torrents.filter { it.name.contains(q, ignoreCase = true) }.take(6)
    }
    val matchedCalendar = remember(calendar, q) {
        if (q.isBlank()) calendar.take(3)
        else calendar.filter {
            it.title.contains(q, ignoreCase = true) || it.subtitle.contains(q, ignoreCase = true)
        }.take(5)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = ObsidianTokens.CardSurfaceSolid
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(7.dp),
                        color = ObsidianTokens.CyanDim,
                        border = BorderStroke(1.dp, ObsidianTokens.Cyan.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "⌘",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ObsidianTokens.Cyan,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Text("Quick Search", style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = ObsidianTokens.TextMuted)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search shows, movies, torrents, calendar…", fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = ObsidianTokens.Cyan, modifier = Modifier.size(18.dp)) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                if (prowlarrConfigured && q.isNotBlank()) {
                    Surface(
                        onClick = { onSearchProwlarr(q) },
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianTokens.VioletDim,
                        border = BorderStroke(1.dp, ObsidianTokens.Violet.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "Indexers",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ObsidianTokens.Violet,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 14.dp)
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isSearchingProwlarr) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(color = ObsidianTokens.Violet, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Searching Prowlarr indexers…", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.Violet)
                        }
                    }
                }

                if (prowlarrResults.isNotEmpty()) {
                    item {
                        Text("PROWLARR INDEXERS", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Violet)
                    }
                    items(prowlarrResults, key = { "pr_${it.guid}" }) { rel ->
                        BentoCard(contentPadding = 10.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(rel.title, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    TabularText(
                                        text = "${rel.indexer} • ${Formatters.bytes(rel.sizeBytes)}" + (rel.seeders?.let { " • $it S" } ?: ""),
                                        style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.Emerald)
                                    )
                                }
                                if (!rel.downloadUrl.isNullOrBlank()) {
                                    Spacer(Modifier.width(8.dp))
                                    Surface(
                                        onClick = { onSendProwlarrToQbit(rel) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = ObsidianTokens.EmeraldDim,
                                        border = BorderStroke(1.dp, ObsidianTokens.Emerald.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "Send",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ObsidianTokens.Emerald,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (matchedTorrents.isNotEmpty()) {
                    item {
                        Text("ACTIVE TORRENTS", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                    }
                    items(matchedTorrents, key = { "t_${it.hash}" }) { t ->
                        BentoCard(contentPadding = 10.dp, onClick = {
                            onDismiss()
                            onJumpToQueue()
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Download, contentDescription = null, tint = ObsidianTokens.Cyan, modifier = Modifier.size(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(t.name, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    TabularText(
                                        text = "${(t.progress * 100).toInt()}% • ${Formatters.speed(t.dlSpeed)} • ETA ${Formatters.eta(t.etaSeconds)}",
                                        style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextSecondary)
                                    )
                                }
                            }
                        }
                    }
                }

                if (matchedSeries.isNotEmpty()) {
                    item {
                        Text("SERIES", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                    }
                    items(matchedSeries, key = { "s_${it.id}" }) { s ->
                        BentoCard(contentPadding = 10.dp, onClick = {
                            onDismiss()
                            onJumpToLibrary("SERIES")
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Tv, contentDescription = null, tint = ObsidianTokens.Cyan, modifier = Modifier.size(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.title, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    TabularText(
                                        text = "${s.episodeFileCount}/${s.totalEpisodeCount} eps • ${Formatters.bytes(s.sizeOnDisk)}",
                                        style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextMuted)
                                    )
                                }
                            }
                        }
                    }
                }

                if (matchedMovies.isNotEmpty()) {
                    item {
                        Text("MOVIES", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Emerald)
                    }
                    items(matchedMovies, key = { "m_${it.id}" }) { m ->
                        BentoCard(contentPadding = 10.dp, onClick = {
                            onDismiss()
                            onJumpToLibrary("MOVIES")
                        }) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Movie, contentDescription = null, tint = ObsidianTokens.Emerald, modifier = Modifier.size(16.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${m.title}${m.year?.let { " ($it)" } ?: ""}", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    TabularText(
                                        text = if (m.hasFile) Formatters.bytes(m.sizeOnDisk) else "Missing",
                                        style = TextStyle(fontSize = 10.sp, color = if (m.hasFile) ObsidianTokens.Emerald else ObsidianTokens.Amber)
                                    )
                                }
                            }
                        }
                    }
                }

                if (matchedCalendar.isNotEmpty()) {
                    item {
                        Text("CALENDAR", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Amber)
                    }
                    items(matchedCalendar, key = { "c_${it.source.name}_${it.title}_${it.date}_${it.subtitle}" }) { c ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onDismiss() }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = ObsidianTokens.Amber, modifier = Modifier.size(15.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(c.title, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${c.date} • ${c.subtitle}", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                if (matchedSeries.isEmpty() && matchedMovies.isEmpty() && matchedTorrents.isEmpty() && matchedCalendar.isEmpty() && prowlarrResults.isEmpty() && !isSearchingProwlarr) {
                    item {
                        Text(
                            text = "No local matches for \"$q\"." + if (prowlarrConfigured) " Tap Indexers to search Prowlarr." else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianTokens.TextMuted,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }
}
