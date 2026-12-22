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
    suspend fun refresh(): CockpitSnapshot {
        var latest = CockpitSnapshot()
        return refreshProgressive(latest) { latest = it }
    }

    suspend fun refreshProgressive(
        initial: CockpitSnapshot,
        onUpdate: (CockpitSnapshot) -> Unit
    ): CockpitSnapshot = coroutineScope {
        val lock = Any()
        var current = initial

        fun emit(transform: (CockpitSnapshot) -> CockpitSnapshot) {
            val next = synchronized(lock) {
                current = transform(current)
                current
            }
            onUpdate(next)
        }

        val sonarrCfg = credentialStore.getConfig(ServiceType.SONARR)
        val radarrCfg = credentialStore.getConfig(ServiceType.RADARR)
        val qbitCfg = credentialStore.getConfig(ServiceType.QBITTORRENT)
        val jfCfg = credentialStore.getConfig(ServiceType.JELLYFIN)
        val prCfg = credentialStore.getConfig(ServiceType.PROWLARR)
        val jsCfg = credentialStore.getConfig(ServiceType.JELLYSEERR)
        val bzCfg = credentialStore.getConfig(ServiceType.BAZARR)

        fun updateHealth(type: ServiceType, h: ServiceHealth) {
            emit { snap ->
                snap.copy(health = snap.health.toMutableMap().apply { put(type, h.copy(loading = false)) })
            }
        }

        val sonarrHealthDef = async { sonarr.ping(sonarrCfg).also { updateHealth(ServiceType.SONARR, it) } }
        val radarrHealthDef = async { radarr.ping(radarrCfg).also { updateHealth(ServiceType.RADARR, it) } }
        val qbitHealthDef = async { qbittorrent.ping(qbitCfg).also { updateHealth(ServiceType.QBITTORRENT, it) } }
        val jfHealthDef = async { jellyfin.ping(jfCfg).also { updateHealth(ServiceType.JELLYFIN, it) } }
        val prHealthDef = async { prowlarr.ping(prCfg).also { updateHealth(ServiceType.PROWLARR, it) } }
        val jsHealthDef = async { jellyseerr.ping(jsCfg).also { updateHealth(ServiceType.JELLYSEERR, it) } }
        val bzHealthDef = async { bazarr.ping(bzCfg).also { updateHealth(ServiceType.BAZARR, it) } }

        val prStatusDef = async { prowlarr.getHealth(prCfg).also { v -> emit { it.copy(prowlarrHealth = v) } } }
        val jsPendingDef = async { jellyseerr.getPendingRequests(jsCfg).also { v -> emit { it.copy(pendingRequests = v) } } }
        val bzStatusDef = async { bazarr.getStatus(bzCfg).also { v -> emit { it.copy(bazarrStatus = v) } } }
        val jfPulseDef = async { jellyfin.getPulse(jfCfg).also { v -> emit { it.copy(jellyfinPulse = v) } } }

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

        // Stream qBittorrent torrents & transfer summary immediately when available
        val qbitJob = async {
            val torrents = qbittorrent.getTorrents(qbitCfg)
            if (torrents.isNotEmpty() || !qbitCfg.isConfigured) {
                emit { it.copy(torrents = torrents) }
            }
            val transfer = qbittorrent.getTransferSummary(qbitCfg, torrents)
            emit { it.copy(torrents = torrents, transfer = transfer) }
            torrents to transfer
        }

        val (torrents, transfer) = qbitJob.await()

        // Deduplicate identical mount paths reported by both Sonarr and Radarr
        val disks = (sonarrDisksDef.await() + radarrDisksDef.await())
            .distinctBy { "${it.path}|${it.totalBytes}" }
            .sortedBy { it.freeFraction }

        val healthMap = mapOf(
            ServiceType.SONARR to sonarrHealthDef.await().copy(loading = false),
            ServiceType.RADARR to radarrHealthDef.await().copy(loading = false),
            ServiceType.QBITTORRENT to qbitHealthDef.await().copy(loading = false),
            ServiceType.JELLYFIN to jfHealthDef.await().copy(loading = false),
            ServiceType.PROWLARR to prHealthDef.await().copy(loading = false),
            ServiceType.JELLYSEERR to jsHealthDef.await().copy(loading = false),
            ServiceType.BAZARR to bzHealthDef.await().copy(loading = false)
        )

        val checks = (sonarrChecksDef.await() + radarrChecksDef.await() + prChecksDef.await())
            .sortedBy { if (it.type.equals("error", ignoreCase = true)) 0 else 1 }

        val finalSnap = CockpitSnapshot(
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
        onUpdate(finalSnap)
        finalSnap
    }
}
