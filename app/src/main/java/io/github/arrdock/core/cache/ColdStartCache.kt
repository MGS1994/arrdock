package io.github.arrdock.core.cache

import android.content.Context
import io.github.arrdock.core.model.DiskInfo
import io.github.arrdock.core.model.JellyfinPulse
import io.github.arrdock.core.model.ProwlarrHealth
import io.github.arrdock.core.model.ServiceConfig
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.model.TorrentItem
import io.github.arrdock.core.model.TransferSummary
import io.github.arrdock.data.aggregate.CockpitSnapshot
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
private data class CachedDisk(
    val source: String,
    val path: String,
    val label: String,
    val freeBytes: Long,
    val totalBytes: Long
)

@Serializable
private data class CachedTorrent(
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
    val category: String = ""
)

@Serializable
private data class CachedSnapshot(
    val dlSpeedBytesPerSec: Long = 0L,
    val ulSpeedBytesPerSec: Long = 0L,
    val altSpeedEnabled: Boolean = false,
    val activeDownloading: Int = 0,
    val activeSeeding: Int = 0,
    val pausedCount: Int = 0,
    val stalledCount: Int = 0,
    val allPaused: Boolean = false,
    val disks: List<CachedDisk> = emptyList(),
    val torrents: List<CachedTorrent> = emptyList(),
    val jellyfinActiveStreams: Int = 0,
    val jellyfinMovieCount: Int = 0,
    val jellyfinSeriesCount: Int = 0,
    val jellyfinEpisodeCount: Int = 0,
    val prowlarrTotal: Int = 0,
    val prowlarrHealthy: Int = 0,
    val lastUpdatedMs: Long = 0L
)

/**
 * Lightweight, strictly non-secret UI snapshot cache for instant 0ms cold start.
 * Never stores API keys, passwords, hostnames, or URLs.
 */
object ColdStartCache {
    private const val PREFS_NAME = "arrdock_ui_cache"
    private const val KEY_SNAPSHOT = "last_snapshot_v1"
    private const val MAX_CACHED_TORRENTS = 8

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun load(context: Context, configs: Map<ServiceType, ServiceConfig>): CockpitSnapshot {
        val baseHealth = ServiceType.entries.associateWith { type ->
            val configured = configs[type]?.isConfigured == true
            ServiceHealth(
                type = type,
                configured = configured,
                online = false,
                loading = configured
            )
        }
        val raw = runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SNAPSHOT, null)
        }.getOrNull() ?: return CockpitSnapshot(health = baseHealth)

        val cached = runCatching {
            json.decodeFromString<CachedSnapshot>(raw)
        }.getOrNull() ?: return CockpitSnapshot(health = baseHealth)

        return CockpitSnapshot(
            health = baseHealth,
            disks = cached.disks.mapNotNull { d ->
                val src = runCatching { ServiceType.valueOf(d.source) }.getOrNull() ?: return@mapNotNull null
                DiskInfo(
                    source = src,
                    path = d.path,
                    label = d.label,
                    freeBytes = d.freeBytes,
                    totalBytes = d.totalBytes
                )
            },
            torrents = cached.torrents.map { t ->
                TorrentItem(
                    hash = t.hash,
                    name = t.name,
                    state = t.state,
                    progress = t.progress,
                    dlSpeed = t.dlSpeed,
                    ulSpeed = t.ulSpeed,
                    etaSeconds = t.etaSeconds,
                    sizeBytes = t.sizeBytes,
                    ratio = t.ratio,
                    seeds = t.seeds,
                    leechers = t.leechers,
                    category = t.category
                )
            },
            transfer = TransferSummary(
                dlSpeedBytesPerSec = cached.dlSpeedBytesPerSec,
                ulSpeedBytesPerSec = cached.ulSpeedBytesPerSec,
                altSpeedEnabled = cached.altSpeedEnabled,
                activeDownloading = cached.activeDownloading,
                activeSeeding = cached.activeSeeding,
                pausedCount = cached.pausedCount,
                stalledCount = cached.stalledCount,
                allPaused = cached.allPaused
            ),
            jellyfinPulse = JellyfinPulse(
                activeStreams = cached.jellyfinActiveStreams,
                movieCount = cached.jellyfinMovieCount,
                seriesCount = cached.jellyfinSeriesCount,
                episodeCount = cached.jellyfinEpisodeCount
            ),
            prowlarrHealth = ProwlarrHealth(
                totalIndexers = cached.prowlarrTotal,
                healthyIndexers = cached.prowlarrHealthy
            ),
            lastUpdatedMs = cached.lastUpdatedMs
        )
    }

    fun save(context: Context, snapshot: CockpitSnapshot) {
        val payload = CachedSnapshot(
            dlSpeedBytesPerSec = snapshot.transfer.dlSpeedBytesPerSec,
            ulSpeedBytesPerSec = snapshot.transfer.ulSpeedBytesPerSec,
            altSpeedEnabled = snapshot.transfer.altSpeedEnabled,
            activeDownloading = snapshot.transfer.activeDownloading,
            activeSeeding = snapshot.transfer.activeSeeding,
            pausedCount = snapshot.transfer.pausedCount,
            stalledCount = snapshot.transfer.stalledCount,
            allPaused = snapshot.transfer.allPaused,
            disks = snapshot.disks.take(8).map { d ->
                CachedDisk(
                    source = d.source.name,
                    path = d.path,
                    label = d.label,
                    freeBytes = d.freeBytes,
                    totalBytes = d.totalBytes
                )
            },
            torrents = snapshot.torrents
                .sortedByDescending { it.dlSpeed + it.ulSpeed }
                .take(MAX_CACHED_TORRENTS)
                .map { t ->
                    CachedTorrent(
                        hash = t.hash,
                        name = t.name,
                        state = t.state,
                        progress = t.progress,
                        dlSpeed = t.dlSpeed,
                        ulSpeed = t.ulSpeed,
                        etaSeconds = t.etaSeconds,
                        sizeBytes = t.sizeBytes,
                        ratio = t.ratio,
                        seeds = t.seeds,
                        leechers = t.leechers,
                        category = t.category
                    )
                },
            jellyfinActiveStreams = snapshot.jellyfinPulse.activeStreams,
            jellyfinMovieCount = snapshot.jellyfinPulse.movieCount,
            jellyfinSeriesCount = snapshot.jellyfinPulse.seriesCount,
            jellyfinEpisodeCount = snapshot.jellyfinPulse.episodeCount,
            prowlarrTotal = snapshot.prowlarrHealth.totalIndexers,
            prowlarrHealthy = snapshot.prowlarrHealth.healthyIndexers,
            lastUpdatedMs = snapshot.lastUpdatedMs
        )
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SNAPSHOT, json.encodeToString(payload))
                .apply()
        }
    }

    fun clear(context: Context) {
        runCatching {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .remove(KEY_SNAPSHOT)
                .apply()
        }
    }
}
