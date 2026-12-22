package io.github.arrdock.ui.library

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.ManualImportCandidate
import io.github.arrdock.core.model.ServiceType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualImportSheet(
    candidates: List<ManualImportCandidate>,
    isLoading: Boolean,
    defaultSonarrFolder: String = "",
    defaultRadarrFolder: String = "",
    onScan: (ServiceType, String) -> Unit,
    onImport: (ManualImportCandidate, String) -> Unit,
    onDismiss: () -> Unit
) {
    var source by remember { mutableStateOf(ServiceType.SONARR) }
    var folder by remember(source) {
        mutableStateOf(if (source == ServiceType.SONARR) defaultSonarrFolder else defaultRadarrFolder)
    }
    var importMode by remember { mutableStateOf("move") }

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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = folder,
                    onValueChange = { folder = it },
                    label = { Text("Folder path (e.g. /downloads)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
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
                    modifier = Modifier.fillMaxWidth().height(320.dp)
                ) {
                    items(candidates, key = { it.path }) { item ->
                        val hasMatch = item.seriesId != null || item.movieId != null
                        BentoCard(contentPadding = 10.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ObsidianTokens.TextPrimary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TabularText(
                                        text = "${item.quality} • ${Formatters.bytes(item.sizeBytes)} • ${item.targetLabel}",
                                        style = TextStyle(
                                            fontSize = 10.sp,
                                            color = if (hasMatch) ObsidianTokens.Emerald else ObsidianTokens.Amber
                                        )
                                    )
                                    if (item.rejections.isNotEmpty()) {
                                        Text(
                                            text = item.rejections.first(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ObsidianTokens.Rose,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                if (hasMatch) {
                                    Surface(
                                        onClick = { onImport(item, importMode) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = ObsidianTokens.EmeraldDim,
                                        border = BorderStroke(1.dp, ObsidianTokens.Emerald.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "Import",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = ObsidianTokens.Emerald,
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
}
