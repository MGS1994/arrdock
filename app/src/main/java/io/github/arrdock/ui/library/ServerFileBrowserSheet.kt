package io.github.arrdock.ui.library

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
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.model.FilesystemListing

/**
 * Obsidian Bento server-side folder browser backed by Sonarr/Radarr's /api/v3/filesystem endpoint.
 * Handles empty/root Linux & Windows paths and displays clean inline errors for unreadable folders.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerFileBrowserSheet(
    title: String = "Server Folder Browser",
    initialPath: String,
    listing: FilesystemListing,
    isLoading: Boolean,
    error: String?,
    onBrowse: (String) -> Unit,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var pathInput by remember(initialPath) { mutableStateOf(initialPath) }

    LaunchedEffect(initialPath) {
        onBrowse(initialPath)
    }

    LaunchedEffect(listing.currentPath) {
        if (listing.currentPath.isNotBlank()) {
            pathInput = listing.currentPath
        }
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("FILE BROWSER", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.Cyan)
                Text(title, style = MaterialTheme.typography.headlineSmall, color = ObsidianTokens.TextPrimary)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = pathInput,
                    onValueChange = { pathInput = it },
                    placeholder = { Text("/ or C:\\") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { onBrowse(pathInput.trim()) }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Go to path",
                        tint = ObsidianTokens.Cyan
                    )
                }
            }

            if (!error.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianTokens.RoseDim,
                    border = BorderStroke(1.dp, ObsidianTokens.Rose.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error,
                        style = MaterialTheme.typography.bodySmall,
                        color = ObsidianTokens.Rose,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianTokens.Surface,
                border = BorderStroke(1.dp, ObsidianTokens.CardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = 340.dp)
            ) {
                if (isLoading) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = ObsidianTokens.Cyan,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Loading folders…", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextSecondary)
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        val parentPath = listing.parent
                        if (!parentPath.isNullOrBlank()) {
                            item(key = "__parent__") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            pathInput = parentPath
                                            onBrowse(parentPath)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Parent folder",
                                        tint = ObsidianTokens.Cyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "..",
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ObsidianTokens.Cyan
                                    )
                                }
                                HorizontalDivider(color = ObsidianTokens.CardBorder.copy(alpha = 0.6f))
                            }
                        } else if (pathInput.isNotBlank() && pathInput != "/") {
                            // Allows jumping back to root listing (Linux "/" or Windows drives "")
                            item(key = "__root__") {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            pathInput = ""
                                            onBrowse("")
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Root folders",
                                        tint = ObsidianTokens.Cyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = ".. (Root)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = ObsidianTokens.Cyan
                                    )
                                }
                                HorizontalDivider(color = ObsidianTokens.CardBorder.copy(alpha = 0.6f))
                            }
                        }

                        if (listing.directories.isEmpty()) {
                            item(key = "__empty__") {
                                Text(
                                    text = "No subfolders found in this directory.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ObsidianTokens.TextMuted,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 18.dp)
                                )
                            }
                        } else {
                            items(listing.directories, key = { it.path }) { dir ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            pathInput = dir.path
                                            onBrowse(dir.path)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = ObsidianTokens.Amber,
                                        modifier = Modifier.size(19.dp)
                                    )
                                    Text(
                                        text = dir.name,
                                        fontSize = 13.5.sp,
                                        color = ObsidianTokens.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                HorizontalDivider(color = ObsidianTokens.CardBorder.copy(alpha = 0.45f))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(2.dp))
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
                    onClick = { onSelect(pathInput.trim()) },
                    enabled = pathInput.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = ObsidianTokens.CyanDim,
                        contentColor = ObsidianTokens.Cyan
                    )
                ) {
                    Text("Select", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
