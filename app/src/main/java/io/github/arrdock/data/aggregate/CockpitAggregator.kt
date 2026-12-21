package io.github.arrdock.data.aggregate

import io.github.arrdock.core.model.ArrQueueWarning
import io.github.arrdock.core.model.BazarrStatus
import io.github.arrdock.core.model.CalendarEntry
import io.github.arrdock.core.model.DiskInfo
import io.github.arrdock.core.model.HistoryEvent
import io.github.arrdock.core.model.JellyfinPulse
import io.github.arrdock.core.model.JellyseerrRequest
import io.github.arrdock.core.model.LiveQueueItem
import io.github.arrdock.core.model.ProwlarrHealth
import io.github.arrdock.core.model.ServiceHealth
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.model.SystemHealthCheck
import io.github.arrdock.core.model.TorrentItem
import io.github.arrdock.core.model.TransferSummary
import io.github.arrdock.core.security.CredentialStore
import io.github.arrdock.data.arr.ArrRepository
import io.github.arrdock.data.bazarr.BazarrRepository
import io.github.arrdock.data.jellyfin.JellyfinRepository
import io.github.arrdock.data.jellyseerr.JellyseerrRepository
import io.github.arrdock.data.prowlarr.ProwlarrRepository
import io.github.arrdock.data.qbittorrent.QBittorrentRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class CockpitSnapshot(
    val health: Map<ServiceType, ServiceHealth> = ServiceType.entries.associateWith {
        ServiceHealth(it, configured = false, online = false)
    },
    val disks: List<DiskInfo> = emptyList(),
    val torrents: List<TorrentItem> = emptyList(),
    val transfer: TransferSummary = TransferSummary(),
    val queueWarnings: List<ArrQueueWarning> = emptyList(),
    val liveQueue: List<LiveQueueItem> = emptyList(),
    val healthChecks: List<SystemHealthCheck> = emptyList(),
    val calendar: List<CalendarEntry> = emptyList(),
    val history: List<HistoryEvent> = emptyList(),
    val jellyfinPulse: JellyfinPulse = JellyfinPulse(),
    val prowlarrHealth: ProwlarrHealth = ProwlarrHealth(),
    val pendingRequests: List<JellyseerrRequest> = emptyList(),
    val bazarrStatus: BazarrStatus = BazarrStatus(),
    val lastUpdatedMs: Long = 0L
)

class CockpitAggregator(
    private val credentialStore: CredentialStore,
    private val sonarr: ArrRepository,
    private val radarr: ArrRepository,
    private val qbittorrent: QBittorrentRepository,
    private val jellyfin: JellyfinRepository,
    private val prowlarr: ProwlarrRepository,
    private val jellyseerr: JellyseerrRepository,
    private val bazarr: BazarrRepository
) {
    suspend fun refresh(): CockpitSnapshot = coroutineScope {
        val sonarrCfg = credentialStore.getConfig(ServiceType.SONARR)
        val radarrCfg = credentialStore.getConfig(ServiceType.RADARR)
        val qbitCfg = credentialStore.getConfig(ServiceType.QBITTORRENT)
        val jfCfg = credentialStore.getConfig(ServiceType.JELLYFIN)
        val prCfg = credentialStore.getConfig(ServiceType.PROWLARR)
        val jsCfg = credentialStore.getConfig(ServiceType.JELLYSEERR)
        val bzCfg = credentialStore.getConfig(ServiceType.BAZARR)

        val sonarrHealthDef = async { sonarr.ping(sonarrCfg) }
        val radarrHealthDef = async { radarr.ping(radarrCfg) }
        val qbitHealthDef = async { qbittorrent.ping(qbitCfg) }
        val jfHealthDef = async { jellyfin.ping(jfCfg) }
        val prHealthDef = async { prowlarr.ping(prCfg) }
        val prStatusDef = async { prowlarr.getHealth(prCfg) }
        val jsHealthDef = async { jellyseerr.ping(jsCfg) }
        val jsPendingDef = async { jellyseerr.getPendingRequests(jsCfg) }
        val bzHealthDef = async { bazarr.ping(bzCfg) }
        val bzStatusDef = async { bazarr.getStatus(bzCfg) }

        val sonarrDisksDef = async { sonarr.getDiskSpace(sonarrCfg) }
        val radarrDisksDef = async { radarr.getDiskSpace(radarrCfg) }

        val sonarrQueueDef = async { sonarr.getQueueItems(sonarrCfg) }
        val radarrQueueDef = async { radarr.getQueueItems(radarrCfg) }
        val sonarrWarningsDef = async { sonarr.getQueueWarnings(sonarrCfg) }
        val radarrWarningsDef = async { radarr.getQueueWarnings(radarrCfg) }

        val sonarrChecksDef = async { sonarr.getSystemHealthChecks(sonarrCfg) }
        val radarrChecksDef = async { radarr.getSystemHealthChecks(radarrCfg) }
        val prChecksDef = async { prowlarr.getSystemHealthChecks(prCfg) }

        val sonarrCalendarDef = async { sonarr.getUpcomingCalendar(sonarrCfg, 7) }
        val radarrCalendarDef = async { radarr.getUpcomingCalendar(radarrCfg, 7) }

        val sonarrHistoryDef = async { sonarr.getRecentHistory(sonarrCfg, 4) }
        val radarrHistoryDef = async { radarr.getRecentHistory(radarrCfg, 4) }

        val torrentsDef = async { qbittorrent.getTorrents(qbitCfg) }
        val jfPulseDef = async { jellyfin.getPulse(jfCfg) }

        val torrents = torrentsDef.await()
        val transfer = qbittorrent.getTransferSummary(qbitCfg, torrents)

        // Deduplicate identical mount paths reported by both Sonarr and Radarr
        val disks = (sonarrDisksDef.await() + radarrDisksDef.await())
            .distinctBy { "${it.path}|${it.totalBytes}" }
            .sortedBy { it.freeFraction }

        val healthMap = mapOf(
            ServiceType.SONARR to sonarrHealthDef.await(),
            ServiceType.RADARR to radarrHealthDef.await(),
            ServiceType.QBITTORRENT to qbitHealthDef.await(),
            ServiceType.JELLYFIN to jfHealthDef.await(),
            ServiceType.PROWLARR to prHealthDef.await(),
            ServiceType.JELLYSEERR to jsHealthDef.await(),
            ServiceType.BAZARR to bzHealthDef.await()
        )

        val checks = (sonarrChecksDef.await() + radarrChecksDef.await() + prChecksDef.await())
            .sortedBy { if (it.type.equals("error", ignoreCase = true)) 0 else 1 }

        CockpitSnapshot(
            health = healthMap,
            disks = disks,
            torrents = torrents,
            transfer = transfer,
            queueWarnings = sonarrWarningsDef.await() + radarrWarningsDef.await(),
            liveQueue = sonarrQueueDef.await() + radarrQueueDef.await(),
            healthChecks = checks,
            calendar = (sonarrCalendarDef.await() + radarrCalendarDef.await())
                .sortedBy { it.date }
                .take(8),
            history = (sonarrHistoryDef.await() + radarrHistoryDef.await())
                .sortedByDescending { it.date }
                .take(6),
            jellyfinPulse = jfPulseDef.await(),
            prowlarrHealth = prStatusDef.await(),
            pendingRequests = jsPendingDef.await(),
            bazarrStatus = bzStatusDef.await(),
            lastUpdatedMs = System.currentTimeMillis()
        )
    }
}
