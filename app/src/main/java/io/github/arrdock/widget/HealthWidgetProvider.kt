package io.github.arrdock.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import io.github.arrdock.ArrDockApp
import io.github.arrdock.MainActivity
import io.github.arrdock.R
import io.github.arrdock.core.model.ServiceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 4x1 Obsidian Bento Home-Screen widget showing live status dots for
 * Sonarr, Radarr, qBittorrent, and Jellyfin (+ active stream count).
 * Uses goAsync() so updates complete reliably without premature process termination.
 */
class HealthWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                updateWidgetsNow(context, appWidgetManager, appWidgetIds)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, HealthWidgetProvider::class.java))
            if (ids.isEmpty()) return
            CoroutineScope(Dispatchers.IO).launch {
                updateWidgetsNow(context, manager, ids)
            }
        }

        private suspend fun updateWidgetsNow(
            context: Context,
            manager: AppWidgetManager,
            ids: IntArray
        ) {
            val app = context.applicationContext as? ArrDockApp ?: return
            val snap = runCatching { app.container.cockpitAggregator.refresh() }.getOrNull()
            fun colorFor(type: ServiceType, onlineHex: Int): Int {
                val h = snap?.health?.get(type)
                return when {
                    h == null || !h.configured -> 0xFF64748B.toInt()
                    h.online -> onlineHex
                    else -> 0xFFF43F5E.toInt()
                }
            }
            val streams = snap?.jellyfinPulse?.activeStreams ?: 0

            val views = RemoteViews(context.packageName, R.layout.widget_health).apply {
                setTextColor(R.id.health_sonarr, colorFor(ServiceType.SONARR, 0xFF22D3EE.toInt()))
                setTextColor(R.id.health_radarr, colorFor(ServiceType.RADARR, 0xFF10B981.toInt()))
                setTextColor(R.id.health_qbit, colorFor(ServiceType.QBITTORRENT, 0xFF22D3EE.toInt()))
                setTextColor(R.id.health_jellyfin, colorFor(ServiceType.JELLYFIN, 0xFFA78BFA.toInt()))
                setTextViewText(R.id.health_jellyfin, "● JF ($streams)")

                val openIntent = PendingIntent.getActivity(
                    context,
                    2,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_health_root, openIntent)
            }

            ids.forEach { manager.updateAppWidget(it, views) }
        }
    }
}
