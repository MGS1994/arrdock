package io.github.arrdock.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.arrdock.ArrDockApp
import io.github.arrdock.core.model.ServiceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Android Quick Settings tile for 1-tap qBittorrent Alt-Speed (Turtle Mode) toggle.
 */
class AltSpeedTileService : TileService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartListening() {
        super.onStartListening()
        refreshTileState()
    }

    override fun onClick() {
        super.onClick()
        val app = application as? ArrDockApp ?: return
        val cfg = app.container.credentialStore.getConfig(ServiceType.QBITTORRENT)
        if (!cfg.isConfigured) {
            qsTile?.apply {
                state = Tile.STATE_UNAVAILABLE
                label = "ArrDock Alt"
                updateTile()
            }
            return
        }
        scope.launch {
            app.container.qbitRepository.toggleAltSpeed(cfg)
            refreshTileState()
        }
    }

    private fun refreshTileState() {
        val app = application as? ArrDockApp ?: return
        val cfg = app.container.credentialStore.getConfig(ServiceType.QBITTORRENT)
        if (!cfg.isConfigured) {
            qsTile?.apply {
                state = Tile.STATE_UNAVAILABLE
                label = "ArrDock Alt"
                updateTile()
            }
            return
        }
        scope.launch {
            val summary = app.container.qbitRepository.getTransferSummary(cfg, emptyList())
            qsTile?.apply {
                state = if (summary.altSpeedEnabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
                label = if (summary.altSpeedEnabled) "Alt-Speed ON" else "Alt-Speed OFF"
                updateTile()
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
