package io.github.arrdock.ui.queue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import io.github.arrdock.core.design.TabularText
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.TorrentItem

private enum class QueueFilter(val label: String) {
    ALL("All"),
    DOWNLOADING("Downloading"),
    SEEDING("Seeding"),
    PAUSED("Paused"),
    STALLED("Stalled")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueScreen(
    torrents: List<TorrentItem>,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onTogglePause: (TorrentItem) -> Unit,
    onReannounce: (TorrentItem) -> Unit,
    onDelete: (TorrentItem, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(QueueFilter.ALL) }
    var pendingDelete by remember { mutableStateOf<TorrentItem?>(null) }

    val filtered = remember(torrents, filter) {
        when (filter) {
            QueueFilter.ALL -> torrents
            QueueFilter.DOWNLOADING -> torrents.filter { it.isDownloading }
            QueueFilter.SEEDING -> torrents.filter { it.isSeeding }
            QueueFilter.PAUSED -> torrents.filter { it.isPaused }
            QueueFilter.STALLED -> torrents.filter { it.isStalled }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = ObsidianTokens.ScreenPadding, vertical = 12.dp)) {
            Text("Download Queue", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(QueueFilter.entries) { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ObsidianTokens.CyanDim,
                            selectedLabelColor = ObsidianTokens.Cyan,
                            containerColor = ObsidianTokens.CardSurfaceSolid,
                            labelColor = ObsidianTokens.TextSecondary
                        )
                    )
                }
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            if (filtered.isEmpty()) {
                BentoCard(modifier = Modifier.padding(horizontal = ObsidianTokens.ScreenPadding)) {
                    Text(
                        text = "No torrents match \"${filter.label}\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = ObsidianTokens.TextSecondary
                    )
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
                        BentoCard {
                            Text(
                                text = torrent.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = ObsidianTokens.TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            BentoProgressBar(progress = torrent.progress, color = barColor)
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    TabularText(
                                        text = "${(torrent.progress * 100).toInt()}% • ${Formatters.bytes(torrent.sizeBytes)} • ETA ${Formatters.eta(torrent.etaSeconds)}",
                                        style = TextStyle(fontSize = 11.sp, color = ObsidianTokens.TextSecondary)
                                    )
                                    TabularText(
                                        text = "↓ ${Formatters.speed(torrent.dlSpeed)}  ↑ ${Formatters.speed(torrent.ulSpeed)}  Ratio ${String.format("%.2f", torrent.ratio)}",
                                        style = TextStyle(fontSize = 10.sp, color = ObsidianTokens.TextMuted)
                                    )
                                }
                                Row {
                                    IconButton(onClick = { onTogglePause(torrent) }, modifier = Modifier.size(34.dp)) {
                                        Icon(
                                            imageVector = if (torrent.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                            contentDescription = if (torrent.isPaused) "Resume" else "Pause",
                                            tint = barColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { onReannounce(torrent) }, modifier = Modifier.size(34.dp)) {
                                        Icon(
                                            Icons.Rounded.Refresh,
                                            contentDescription = "Reannounce",
                                            tint = ObsidianTokens.TextSecondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = { pendingDelete = torrent }, modifier = Modifier.size(34.dp)) {
                                        Icon(
                                            Icons.Rounded.Delete,
                                            contentDescription = "Remove",
                                            tint = ObsidianTokens.Rose,
                                            modifier = Modifier.size(18.dp)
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
                    onDelete(item, false)
                    pendingDelete = null
                }) {
                    Text("Keep Files", color = ObsidianTokens.Cyan)
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    onDelete(item, true)
                    pendingDelete = null
                }) {
                    Text("Delete Files", color = ObsidianTokens.Rose)
                }
            }
        )
    }
}
