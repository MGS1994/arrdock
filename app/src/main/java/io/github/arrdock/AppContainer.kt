package io.github.arrdock

import android.content.Context
import io.github.arrdock.core.media.PosterLoader
import io.github.arrdock.core.model.ServiceType
import io.github.arrdock.core.security.CredentialStore
import io.github.arrdock.core.security.EncryptedCredentialStore
import io.github.arrdock.core.update.AppUpdater
import io.github.arrdock.data.aggregate.CockpitAggregator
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

/**
 * Lightweight manual dependency container (no Hilt annotation processing overhead,
 * smaller APK, and faster reproducible F-Droid builds).
 */
class AppContainer(context: Context) {
    val credentialStore: CredentialStore = EncryptedCredentialStore(context.applicationContext)
    val posterLoader = PosterLoader(context.applicationContext)

    val sonarrRepository = ArrRepository(ServiceType.SONARR)
    val radarrRepository = ArrRepository(ServiceType.RADARR)
    val qbitRepository = QBittorrentRepository()
    val jellyfinRepository = JellyfinRepository()
    val prowlarrRepository = ProwlarrRepository()
    val jellyseerrRepository = JellyseerrRepository()
    val bazarrRepository = BazarrRepository()
    val sabnzbdRepository = SabnzbdRepository()
    val transmissionRepository = TransmissionRepository()
    val romarrRepository = RomarrRepository()
    val lidarrRepository = MediaArrRepository(ServiceType.LIDARR)
    val readarrRepository = MediaArrRepository(ServiceType.READARR)

    val cockpitAggregator = CockpitAggregator(
        credentialStore = credentialStore,
        sonarr = sonarrRepository,
        radarr = radarrRepository,
        qbittorrent = qbitRepository,
        jellyfin = jellyfinRepository,
        prowlarr = prowlarrRepository,
        jellyseerr = jellyseerrRepository,
        bazarr = bazarrRepository,
        sabnzbd = sabnzbdRepository,
        transmission = transmissionRepository,
        romarr = romarrRepository,
        lidarr = lidarrRepository,
        readarr = readarrRepository
    )

    val appUpdater = AppUpdater()
}
