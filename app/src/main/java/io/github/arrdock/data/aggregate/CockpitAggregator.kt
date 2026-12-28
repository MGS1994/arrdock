package io.github.arrdock.data.aggregate

import io.github.arrdock.core.model.ArrQueueWarning
import io.github.arrdock.core.model.BazarrStatus
import io.github.arrdock.core.model.CalendarEntry
import io.github.arrdock.core.model.DiskInfo
import io.github.arrdock.core.model.HistoryEvent
import io.github.arrdock.core.model.JellyfinPulse
import io.github.arrdock.core.model.JellyseerrRequest
import io.github.arrdock.core.model.LiveQueueItem
import io.github.arrdock.core.model.MediaArrSummary
import io.github.arrdock.core.model.ProwlarrHealth
import io.github.arrdock.core.model.RomarrStatus
import io.github.arrdock.core.model.SeerrCounts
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
import io.github.arrdock.data.mediaarr.MediaArrRepository
import io.github.arrdock.data.prowlarr.ProwlarrRepository
import io.github.arrdock.data.qbittorrent.QBittorrentRepository
import io.github.arrdock.data.romarr.RomarrRepository
import io.github.arrdock.data.sabnzbd.SabnzbdRepository
import io.github.arrdock.data.transmission.TransmissionRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
    val seerrCounts: SeerrCounts = SeerrCounts(),
    val bazarrStatus: BazarrStatus = BazarrStatus(),
    val romarrStatus: RomarrStatus = RomarrStatus(),
    val lidarrSummary: MediaArrSummary = MediaArrSummary(service = ServiceType.LIDARR),
    val readarrSummary: MediaArrSummary = MediaArrSummary(service = ServiceType.READARR),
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
    private val bazarr: BazarrRepository,
    private val sabnzbd: SabnzbdRepository = SabnzbdRepository(),
    private val transmission: TransmissionRepository = TransmissionRepository(),
    private val romarr: RomarrRepository = RomarrRepository(),
    private val lidarr: MediaArrRepository = MediaArrRepository(ServiceType.LIDARR),
    private val readarr: MediaArrRepository = MediaArrRepository(ServiceType.READARR)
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
        val sabCfg = credentialStore.getConfig(ServiceType.SABNZBD)
        val trCfg = credentialStore.getConfig(ServiceType.TRANSMISSION)
        val romCfg = credentialStore.getConfig(ServiceType.ROMARR)
        val lidCfg = credentialStore.getConfig(ServiceType.LIDARR)
        val rdCfg = credentialStore.getConfig(ServiceType.READARR)

        // Aggregate extra named Sonarr / Radarr instances cleanly behind the scenes
        val extraSonarr = credentialStore.extraInstances.value.filter { it.type == ServiceType.SONARR && it.isConfigured }
        val extraRadarr = credentialStore.extraInstances.value.filter { it.type == ServiceType.RADARR && it.isConfigured }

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
        val sabHealthDef = async { sabnzbd.ping(sabCfg).also { updateHealth(ServiceType.SABNZBD, it) } }
        val trHealthDef = async { transmission.ping(trCfg).also { updateHealth(ServiceType.TRANSMISSION, it) } }
        val romHealthDef = async { romarr.ping(romCfg).also { updateHealth(ServiceType.ROMARR, it) } }
        val lidHealthDef = async { lidarr.ping(lidCfg).also { updateHealth(ServiceType.LIDARR, it) } }
        val rdHealthDef = async { readarr.ping(rdCfg).also { updateHealth(ServiceType.READARR, it) } }

        val sabSpeedDef = async { if (sabCfg.isConfigured) sabnzbd.getSpeedBytesPerSec(sabCfg) else 0L }
        val trSpeedDef = async { if (trCfg.isConfigured) transmission.getTransferSpeeds(trCfg) else (0L to 0L) }

        val prStatusDef = async { prowlarr.getHealth(prCfg).also { v -> emit { it.copy(prowlarrHealth = v) } } }
        val jsPendingDef = async { jellyseerr.getPendingRequests(jsCfg).also { v -> emit { it.copy(pendingRequests = v) } } }
        val jsCountsDef = async { jellyseerr.getRequestCounts(jsCfg).also { v -> emit { it.copy(seerrCounts = v) } } }
        val bzStatusDef = async { bazarr.getStatus(bzCfg).also { v -> emit { it.copy(bazarrStatus = v) } } }
        val jfPulseDef = async { jellyfin.getPulse(jfCfg).also { v -> emit { it.copy(jellyfinPulse = v) } } }
        val romStatusDef = async { romarr.getStatus(romCfg).also { v -> emit { it.copy(romarrStatus = v) } } }
        val lidSummaryDef = async { lidarr.getSummary(lidCfg).also { v -> emit { it.copy(lidarrSummary = v) } } }
        val rdSummaryDef = async { readarr.getSummary(rdCfg).also { v -> emit { it.copy(readarrSummary = v) } } }

        val sonarrDisksDef = async {
            (listOf(sonarrCfg) + extraSonarr).map { cfg -> async { sonarr.getDiskSpace(cfg) } }.awaitAll().flatten()
        }
        val radarrDisksDef = async {
            (listOf(radarrCfg) + extraRadarr).map { cfg -> async { radarr.getDiskSpace(cfg) } }.awaitAll().flatten()
        }

        val sonarrQueueDef = async {
            (listOf(sonarrCfg) + extraSonarr).map { cfg -> async { sonarr.getQueueItems(cfg) } }.awaitAll().flatten()
        }
        val radarrQueueDef = async {
            (listOf(radarrCfg) + extraRadarr).map { cfg -> async { radarr.getQueueItems(cfg) } }.awaitAll().flatten()
        }
        val sonarrWarningsDef = async {
            (listOf(sonarrCfg) + extraSonarr).map { cfg -> async { sonarr.getQueueWarnings(cfg) } }.awaitAll().flatten()
        }
        val radarrWarningsDef = async {
            (listOf(radarrCfg) + extraRadarr).map { cfg -> async { radarr.getQueueWarnings(cfg) } }.awaitAll().flatten()
        }

        val sonarrChecksDef = async {
            (listOf(sonarrCfg) + extraSonarr).map { cfg -> async { sonarr.getSystemHealthChecks(cfg) } }.awaitAll().flatten()
        }
        val radarrChecksDef = async {
            (listOf(radarrCfg) + extraRadarr).map { cfg -> async { radarr.getSystemHealthChecks(cfg) } }.awaitAll().flatten()
        }
        val prChecksDef = async { prowlarr.getSystemHealthChecks(prCfg) }

        val sonarrCalendarDef = async {
            (listOf(sonarrCfg) + extraSonarr).map { cfg -> async { sonarr.getUpcomingCalendar(cfg, 7) } }.awaitAll().flatten()
        }
        val radarrCalendarDef = async {
            (listOf(radarrCfg) + extraRadarr).map { cfg -> async { radarr.getUpcomingCalendar(cfg, 7) } }.awaitAll().flatten()
        }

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

        val (torrents, qbitTransfer) = qbitJob.await()
        val extraSabDl = sabSpeedDef.await()
        val (extraTrDl, extraTrUl) = trSpeedDef.await()
        val romStatus = romStatusDef.await()
        val transfer = qbitTransfer.copy(
            dlSpeedBytesPerSec = qbitTransfer.dlSpeedBytesPerSec + extraSabDl + extraTrDl,
            ulSpeedBytesPerSec = qbitTransfer.ulSpeedBytesPerSec + extraTrUl
        )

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
            ServiceType.BAZARR to bzHealthDef.await().copy(loading = false),
            ServiceType.SABNZBD to sabHealthDef.await().copy(loading = false),
            ServiceType.TRANSMISSION to trHealthDef.await().copy(loading = false),
            ServiceType.ROMARR to romHealthDef.await().copy(loading = false),
            ServiceType.LIDARR to lidHealthDef.await().copy(loading = false),
            ServiceType.READARR to rdHealthDef.await().copy(loading = false)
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
            seerrCounts = jsCountsDef.await(),
            bazarrStatus = bzStatusDef.await(),
            romarrStatus = romStatus,
            lidarrSummary = lidSummaryDef.await(),
            readarrSummary = rdSummaryDef.await(),
            lastUpdatedMs = System.currentTimeMillis()
        )
        onUpdate(finalSnap)
        finalSnap
    }
}
