package io.github.arrdock.ui.cockpit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arrdock.core.design.BentoCard
import io.github.arrdock.core.design.ObsidianTokens
import io.github.arrdock.core.design.StatusDot
import io.github.arrdock.core.model.CalendarEntry
import io.github.arrdock.core.model.ServiceType
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

fun buildCalendarIcs(entries: List<CalendarEntry>): String = buildString {
    appendLine("BEGIN:VCALENDAR")
    appendLine("VERSION:2.0")
    appendLine("PRODID:-//ArrDock//Upcoming Releases//EN")
    appendLine("CALSCALE:GREGORIAN")
    entries.forEachIndexed { idx, entry ->
        val dateCompact = entry.date.replace("-", "").take(8)
        if (dateCompact.length == 8) {
            appendLine("BEGIN:VEVENT")
            appendLine("UID:arrdock-$idx-$dateCompact@arrdock.local")
            appendLine("DTSTART;VALUE=DATE:$dateCompact")
            appendLine("SUMMARY:${entry.title} - ${entry.subtitle}".replace(",", "\\,"))
            appendLine("DESCRIPTION:${entry.source.label} upcoming release")
            appendLine("END:VEVENT")
        }
    }
    appendLine("END:VCALENDAR")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CalendarMonthSheet(
    entries: List<CalendarEntry>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf<LocalDate?>(LocalDate.now()) }

    val exportIcsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/calendar")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(buildCalendarIcs(entries).toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val entriesByDate = remember(entries) { entries.groupBy { it.date.take(10) } }
    val firstOfMonth = currentMonth.atDay(1)
    val startOffset = (firstOfMonth.dayOfWeek.value - 1) // Mon=0..Sun=6
    val daysInMonth = currentMonth.lengthOfMonth()
    val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7
    val selectedList = selectedDate?.toString()?.let { entriesByDate[it] }.orEmpty()

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = ObsidianTokens.CardSurfaceSolid) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { currentMonth = currentMonth.minusMonths(1) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month", tint = ObsidianTokens.Cyan)
                    }
                    Text(
                        text = "${currentMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${currentMonth.year}",
                        style = MaterialTheme.typography.titleMedium,
                        color = ObsidianTokens.TextPrimary
                    )
                    IconButton(onClick = { currentMonth = currentMonth.plusMonths(1) }, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month", tint = ObsidianTokens.Cyan)
                    }
                }
                Surface(
                    onClick = { exportIcsLauncher.launch("arrdock-calendar.ics") },
                    shape = RoundedCornerShape(8.dp),
                    color = ObsidianTokens.EmeraldDim,
                    border = BorderStroke(1.dp, ObsidianTokens.Emerald.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = "Export .ics",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = ObsidianTokens.Emerald,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Day headers
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(d, fontSize = 10.sp, color = ObsidianTokens.TextMuted, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Month grid
            val rows = totalCells / 7
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                for (r in 0 until rows) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (c in 0 until 7) {
                            val cellIdx = r * 7 + c
                            val dayNum = cellIdx - startOffset + 1
                            if (dayNum in 1..daysInMonth) {
                                val date = currentMonth.atDay(dayNum)
                                val dayEvents = entriesByDate[date.toString()].orEmpty()
                                val isSelected = selectedDate == date
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(
                                            if (isSelected) ObsidianTokens.CyanDim else ObsidianTokens.Surface
                                        )
                                        .clickable { selectedDate = date },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "$dayNum",
                                            fontSize = 11.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) ObsidianTokens.Cyan else ObsidianTokens.TextPrimary
                                        )
                                        if (dayEvents.isNotEmpty()) {
                                            Spacer(Modifier.height(2.dp))
                                            StatusDot(
                                                color = if (dayEvents.any { it.source == ServiceType.SONARR }) ObsidianTokens.Cyan else ObsidianTokens.Violet,
                                                size = 5.dp
                                            )
                                        }
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            Text(
                text = selectedDate?.toString() ?: "Select a day",
                style = MaterialTheme.typography.labelSmall,
                color = ObsidianTokens.Cyan
            )
            if (selectedList.isEmpty()) {
                Text("No premieres scheduled for this date.", style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextMuted)
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().height(160.dp)
                ) {
                    items(selectedList) { ev ->
                        BentoCard(contentPadding = 10.dp) {
                            Text(ev.title, style = MaterialTheme.typography.bodySmall, color = ObsidianTokens.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${ev.source.label} • ${ev.subtitle}", style = MaterialTheme.typography.labelSmall, color = ObsidianTokens.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}
