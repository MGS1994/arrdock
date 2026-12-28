package io.github.arrdock.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ServiceType(val label: String, val defaultPort: Int) {
    SONARR("Sonarr", 8989),
    RADARR("Radarr", 7878),
    QBITTORRENT("qBittorrent", 8080),
    JELLYFIN("Jellyfin", 8096),
    PROWLARR("Prowlarr", 9696),
    JELLYSEERR("Seerr", 5055),
    BAZARR("Bazarr", 6767),
    SABNZBD("SABnzbd", 8080),
    TRANSMISSION("Transmission", 9091),
    ROMARR("ROMarr", 6868),
    LIDARR("Lidarr", 8686),
    READARR("Readarr", 8787)
}

@Serializable
enum class AccentTheme(val label: String, val colorHex: Long) {
    CYAN("Cyan", 0xFF22D3EE),
    EMERALD("Emerald", 0xFF10B981),
    VIOLET("Violet", 0xFFA78BFA),
    AMBER("Amber", 0xFFF59E0B)
}

@Serializable
enum class CockpitCardId(val label: String) {
    HERO("Hero Command Card"),
    JELLYFIN_STORAGE("Jellyfin & Storage"),
    HEALTH_CHECKS("System Health"),
    QUEUE_WARNINGS("Queue Warnings"),
    CALENDAR("Upcoming Calendar"),
    PROWLARR("Prowlarr Indexers"),
    JELLYSEERR("Seerr Requests"),
    BAZARR("Bazarr Subtitles"),
    ROMARR("ROMarr (Beta)"),
    LIDARR_READARR("Music & Books"),
    HISTORY("Recent Activity"),
    LIVE_QUEUE("Live Queue")
}

@Serializable
data class ArrTag(
    val id: Int,
    val label: String
)

data class ManualImportCandidate(
    val id: Int,
    val source: ServiceType,
    val path: String,
    val relativePath: String,
    val name: String,
    val quality: String,
    val sizeBytes: Long,
    val rejections: List<String> = emptyList(),
    val seriesId: Int? = null,
    val movieId: Int? = null,
    val episodeIds: List<Int> = emptyList(),
    val targetLabel: String = ""
)

data class GlobalSpeedLimits(
    val dlLimitBytesPerSec: Long = 0L,
    val ulLimitBytesPerSec: Long = 0L
)

data class CategoryRatioSummary(
    val category: String,
    val count: Int,
    val avgRatio: Double,
    val totalSizeBytes: Long
)

@Serializable
enum class QueueSwipeAction(val label: String) {
    PAUSE_RESUME("Pause/Play"),
    DELETE("Delete"),
    REANNOUNCE("Reannounce"),
    NONE("Off")
}

enum class ActivityStatus { RUNNING, DONE, ERROR }

data class BackgroundActivity(
    val id: Long,
    val label: String,
    val detail: String = "",
    val status: ActivityStatus = ActivityStatus.RUNNING,
    val service: ServiceType? = null
)

data class ArrCommandStatus(
    val id: Int,
    val status: String,
    val message: String? = null
) {
    val isCompleted: Boolean get() = status.equals("completed", ignoreCase = true)
    val isFailed: Boolean
        get() = status.equals("failed", ignoreCase = true) ||
            status.equals("aborted", ignoreCase = true) ||
            status.equals("orphaned", ignoreCase = true)
}

enum class SeriesMonitorMode(val apiValue: String, val label: String) {
    ALL("all", "All Episodes"),
    FUTURE("future", "Future Episodes"),
    MISSING("missing", "Missing Episodes"),
    EXISTING("existing", "Existing Episodes"),
    RECENT("recent", "Recent Episodes"),
    PILOT("pilot", "Pilot Episode"),
    FIRST_SEASON("firstSeason", "First Season"),
    LAST_SEASON("lastSeason", "Last Season"),
    MONITOR_SPECIALS("monitorSpecials", "Monitor Specials"),
    UNMONITOR_SPECIALS("unmonitorSpecials", "Unmonitor Specials"),
    NONE("none", "None")
}

@Serializable
data class ServiceConfig(
    val type: ServiceType,
    val baseUrl: String = "",
    val remoteBaseUrl: String = "",
    val apiKey: String = "",
    val username: String = "",
    val password: String = "",
    val enabled: Boolean = true,
    val allowSelfSignedTls: Boolean = false,
    val instanceId: String = "default",
    val displayName: String = ""
) {
    val effectiveLabel: String
        get() = displayName.trim().ifBlank { type.label }

    val isConfigured: Boolean
        get() = enabled && (baseUrl.isNotBlank() || remoteBaseUrl.isNotBlank()) && when (type) {
            ServiceType.QBITTORRENT, ServiceType.TRANSMISSION -> true
            else -> apiKey.isNotBlank()
        }

    private fun normalize(raw: String): String {
        val trimmed = raw.trim().trimEnd('/')
        if (trimmed.isBlank()) return ""
        return if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "http://$trimmed"
        }
    }

    fun normalizedBaseUrl(): String = normalize(baseUrl).ifBlank { normalize(remoteBaseUrl) }

    fun normalizedRemoteUrl(): String = normalize(remoteBaseUrl)

    fun candidateUrls(): List<String> = listOf(normalize(baseUrl), normalize(remoteBaseUrl))
        .filter { it.isNotBlank() }
        .distinct()
}

data class ServiceHealth(
    val type: ServiceType,
    val configured: Boolean,
    val online: Boolean,
    val latencyMs: Long? = null,
    val version: String? = null,
    val error: String? = null,
    val loading: Boolean = false
)

data class DiskInfo(
    val source: ServiceType,
    val path: String,
    val label: String,
    val freeBytes: Long,
    val totalBytes: Long
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) ((totalBytes - freeBytes).toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val freeFraction: Float
        get() = (1f - usedFraction).coerceIn(0f, 1f)

    val warningLevel: DiskWarningLevel
        get() = when {
            freeFraction < 0.05f -> DiskWarningLevel.CRITICAL
            freeFraction < 0.15f -> DiskWarningLevel.LOW
            else -> DiskWarningLevel.OK
        }
}

enum class DiskWarningLevel { OK, LOW, CRITICAL }

data class TorrentItem(
    val hash: String,
    val name: String,
    val state: String,
    val progress: Float,
    val dlSpeed: Long,
    val ulSpeed: Long,
    val etaSeconds: Long,
    val sizeBytes: Long,
    val ratio: Double,
    val seeds: Int,
    val leechers: Int,
    val category: String = "",
    val savePath: String = ""
) {
    val isPaused: Boolean
        get() = state.contains("paused", ignoreCase = true) || state.contains("stopped", ignoreCase = true)

    val isDownloading: Boolean
        get() = state in setOf("downloading", "metaDL", "stalledDL", "queuedDL", "checkingDL", "allocating", "forcedDL")

    val isActivelyDownloading: Boolean
        get() = !isPaused && (dlSpeed > 0L || state in setOf("downloading", "forcedDL", "metaDL", "allocating", "checkingDL"))

    val isStalled: Boolean
        get() = state.contains("stalled", ignoreCase = true) || state.equals("error", ignoreCase = true) || state.equals("missingFiles", ignoreCase = true)

    val isSeeding: Boolean
        get() = state in setOf("uploading", "stalledUP", "queuedUP", "forcedUP", "checkingUP")
}

/**
 * Orders torrents for the Cockpit Live Queue preview so actively downloading items
 * always appear above queued/waiting, seeding, and paused items.
 */
fun prioritizeCockpitQueue(torrents: List<TorrentItem>, limit: Int = 4): List<TorrentItem> {
    return torrents.sortedWith(
        compareBy<TorrentItem> { t ->
            when {
                t.isActivelyDownloading && t.dlSpeed > 0L -> 0
                t.isActivelyDownloading -> 1
                t.isDownloading && !t.isPaused -> 2
                t.isSeeding && t.ulSpeed > 0L -> 3
                t.isPaused -> 5
                else -> 4
            }
        }
            .thenByDescending { it.dlSpeed }
            .thenByDescending { it.ulSpeed }
            .thenByDescending { it.progress }
    ).take(limit)
}

data class TransferSummary(
    val dlSpeedBytesPerSec: Long = 0L,
    val ulSpeedBytesPerSec: Long = 0L,
    val altSpeedEnabled: Boolean = false,
    val activeDownloading: Int = 0,
    val activeSeeding: Int = 0,
    val pausedCount: Int = 0,
    val stalledCount: Int = 0,
    val allPaused: Boolean = false
)

data class ArrQueueWarning(
    val id: Int = 0,
    val source: ServiceType,
    val title: String,
    val status: String,
    val trackedStatus: String,
    val message: String?,
    val downloadId: String? = null,
    val outputPath: String? = null
)

data class LiveQueueItem(
    val id: Int = 0,
    val source: ServiceType,
    val seriesId: Int? = null,
    val episodeId: Int? = null,
    val movieId: Int? = null,
    val title: String = "",
    val status: String = "",
    val trackedStatus: String = "",
    val trackedState: String = "",
    val sizeBytes: Long = 0L,
    val sizeLeftBytes: Long = 0L
) {
    val progressPercent: Int?
        get() = if (sizeBytes > 0L) {
            (((sizeBytes - sizeLeftBytes).coerceAtLeast(0L).toDouble() / sizeBytes.toDouble()) * 100.0)
                .toInt().coerceIn(0, 100)
        } else null

    val displayLabel: String
        get() {
            val state = trackedState.lowercase()
            val st = status.lowercase()
            return when {
                state == "importpending" -> "Waiting to Import"
                state == "importblocked" -> "Import Blocked"
                state == "importing" -> "Importing"
                state == "imported" -> "Imported"
                st == "downloading" -> progressPercent?.let { "Downloading $it%" } ?: "Downloading"
                st == "queued" -> "Queued"
                st == "paused" -> "Paused"
                st == "warning" -> "Warning"
                st == "failed" -> "Failed"
                st == "completed" -> "Completed"
                st.isNotBlank() -> st.replaceFirstChar { it.uppercase() }
                else -> "In Queue"
            }
        }
}

data class SystemHealthCheck(
    val source: ServiceType,
    val type: String, // "error", "warning", "notice"
    val message: String,
    val wikiUrl: String? = null
)

data class WantedItem(
    val id: Int,
    val source: ServiceType,
    val title: String,
    val subtitle: String,
    val airDate: String = "",
    val isCutoffUnmet: Boolean = false,
    val seriesId: Int? = null,
    val seasonNumber: Int? = null
)

data class CalendarEntry(
    val source: ServiceType,
    val title: String,
    val subtitle: String,
    val date: String,
    val hasFile: Boolean
)

data class ReleaseCandidate(
    val guid: String,
    val indexerId: Int,
    val title: String,
    val quality: String,
    val indexer: String,
    val sizeBytes: Long,
    val seeders: Int?,
    val leechers: Int?,
    val rejected: Boolean,
    val customFormats: List<String> = emptyList(),
    val customFormatScore: Int = 0,
    val rejections: List<String> = emptyList()
)

data class JellyfinSessionInfo(
    val id: String = "",
    val userName: String,
    val title: String,
    val deviceName: String,
    val client: String,
    val progress: Float?,
    val isPaused: Boolean,
    val playMethod: String? = null
)

data class ProwlarrHealth(
    val totalIndexers: Int = 0,
    val healthyIndexers: Int = 0,
    val failingNames: List<String> = emptyList()
)

data class ProwlarrSearchResult(
    val guid: String,
    val title: String,
    val indexer: String,
    val sizeBytes: Long = 0L,
    val seeders: Int? = null,
    val downloadUrl: String? = null
)

data class JellyseerrRequest(
    val id: Int,
    val title: String,
    val mediaType: String,
    val requestedBy: String,
    val status: Int
)

data class BazarrStatus(
    val missingEpisodes: Int = 0,
    val missingMovies: Int = 0
)

data class SeerrCounts(
    val pending: Int = 0,
    val approved: Int = 0,
    val available: Int = 0,
    val completed: Int = 0
)

data class RomarrStatus(
    val activeDownloads: Int = 0,
    val queueCount: Int = 0,
    val wantedCount: Int = 0,
    val dlSpeedBytesPerSec: Long = 0L,
    val gamesCount: Int = 0
)

data class MediaArrSummary(
    val service: ServiceType,
    val totalItems: Int = 0,
    val wantedCount: Int = 0,
    val queueCount: Int = 0,
    val diskFreeBytes: Long = 0L
)

data class HistoryEvent(
    val source: ServiceType,
    val title: String,
    val eventType: String,
    val date: String
)

data class TorrentTrackerInfo(
    val url: String,
    val status: String,
    val peers: Int
)

data class TorrentDetails(
    val hash: String,
    val dlLimitBytesPerSec: Long,
    val ulLimitBytesPerSec: Long,
    val sequentialDownload: Boolean,
    val trackers: List<TorrentTrackerInfo>
)

data class JellyfinRecentItem(
    val id: String? = null,
    val name: String,
    val type: String,
    val year: Int?
)

data class JellyfinResumeItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val type: String,
    val progress: Float? = null,
    val isNextUp: Boolean = false
)

data class JellyfinPulse(
    val activeStreams: Int = 0,
    val movieCount: Int = 0,
    val seriesCount: Int = 0,
    val episodeCount: Int = 0,
    val nowPlaying: List<String> = emptyList(),
    val sessions: List<JellyfinSessionInfo> = emptyList(),
    val recentlyAdded: List<JellyfinRecentItem> = emptyList(),
    val resumeItems: List<JellyfinResumeItem> = emptyList()
)

data class MediaSearchResult(
    val type: ServiceType, // SONARR or RADARR
    val externalId: Int, // tvdbId for Sonarr, tmdbId for Radarr
    val title: String,
    val year: Int?,
    val overview: String?,
    val status: String?,
    val alreadyAdded: Boolean,
    val posterUrl: String? = null
)

data class SeasonSummary(
    val seasonNumber: Int,
    val monitored: Boolean,
    val episodeFileCount: Int,
    val totalEpisodeCount: Int,
    val sizeOnDisk: Long
)

enum class EpisodeState { DOWNLOADED, MISSING, UNAIRED, TBA, UNMONITORED }

data class SeriesEpisode(
    val id: Int,
    val seasonNumber: Int,
    val episodeNumber: Int,
    val title: String,
    val airDate: String?,
    val hasFile: Boolean,
    val monitored: Boolean,
    val overview: String?
) {
    val state: EpisodeState
        get() {
            if (hasFile) return EpisodeState.DOWNLOADED
            if (airDate.isNullOrBlank()) return EpisodeState.TBA
            val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
                .format(java.util.Date())
            if (airDate > today) return EpisodeState.UNAIRED
            return if (monitored) EpisodeState.MISSING else EpisodeState.UNMONITORED
        }

    val statusText: String
        get() = when (state) {
            EpisodeState.DOWNLOADED -> "Downloaded"
            EpisodeState.MISSING -> "Missing • ${airDate.orEmpty()}"
            EpisodeState.UNAIRED -> "Airs ${airDate.orEmpty()}"
            EpisodeState.TBA -> "TBA"
            EpisodeState.UNMONITORED -> "Unmonitored"
        }
}

data class LibrarySeries(
    val id: Int,
    val title: String,
    val year: Int?,
    val status: String,
    val network: String?,
    val overview: String?,
    val monitored: Boolean,
    val qualityProfileId: Int,
    val rootFolderPath: String,
    val episodeFileCount: Int,
    val totalEpisodeCount: Int,
    val sizeOnDisk: Long,
    val posterUrl: String?,
    val fallbackPosterUrl: String? = null,
    val seasons: List<SeasonSummary>,
    val tags: List<Int> = emptyList(),
    val path: String = "",
    val seasonFolder: Boolean = true,
    val seriesType: String = "standard"
) {
    val completionFraction: Float
        get() = if (totalEpisodeCount > 0) (episodeFileCount.toFloat() / totalEpisodeCount.toFloat()).coerceIn(0f, 1f) else 0f

    val hasMissing: Boolean
        get() = monitored && totalEpisodeCount > episodeFileCount
}

data class LibraryMovie(
    val id: Int,
    val title: String,
    val year: Int?,
    val status: String,
    val studio: String?,
    val overview: String?,
    val monitored: Boolean,
    val hasFile: Boolean,
    val qualityProfileId: Int,
    val rootFolderPath: String,
    val sizeOnDisk: Long,
    val posterUrl: String?,
    val fallbackPosterUrl: String? = null,
    val tags: List<Int> = emptyList()
)

data class QualityProfile(
    val id: Int,
    val name: String
)

data class RootFolder(
    val path: String,
    val freeSpaceBytes: Long
)

data class FilesystemDir(
    val name: String,
    val path: String
)

data class FilesystemListing(
    val currentPath: String = "",
    val parent: String? = null,
    val directories: List<FilesystemDir> = emptyList()
)

object Formatters {
    fun bytes(value: Long): String {
        if (value <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
        var v = value.toDouble()
        var idx = 0
        while (v >= 1024.0 && idx < units.lastIndex) {
            v /= 1024.0
            idx++
        }
        return if (idx <= 1) String.format("%.0f %s", v, units[idx])
        else String.format("%.1f %s", v, units[idx])
    }

    fun speed(bytesPerSec: Long): String = "${bytes(bytesPerSec)}/s"

    fun eta(seconds: Long): String {
        if (seconds < 0L || seconds >= 8_640_000L) return "∞"
        if (seconds == 0L) return "Done"
        val h = seconds / 3600
        val m = (seconds % 3600) / 60
        val s = seconds % 60
        return when {
            h > 0 -> "${h}h ${m}m"
            m > 0 -> "${m}m ${s}s"
            else -> "${s}s"
        }
    }
}
