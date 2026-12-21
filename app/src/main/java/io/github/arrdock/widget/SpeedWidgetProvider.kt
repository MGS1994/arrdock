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
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.core.model.ServiceType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Lightweight 2x1 Obsidian Bento Home-Screen widget showing live qBittorrent speeds
 * and a 1-tap Alt-Speed (Turtle Mode) toggle. Uses goAsync() so broadcasts complete reliably.
 */
class SpeedWidgetProvider : AppWidgetProvider() {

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

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_TOGGLE_ALT) {
            val app = context.applicationContext as? ArrDockApp ?: return
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val cfg = app.container.credentialStore.getConfig(ServiceType.QBITTORRENT)
                    if (cfg.isConfigured) {
                        app.container.qbitRepository.toggleAltSpeed(cfg)
                    }
                    val manager = AppWidgetManager.getInstance(context)
                    val ids = manager.getAppWidgetIds(ComponentName(context, SpeedWidgetProvider::class.java))
                    if (ids.isNotEmpty()) {
                        updateWidgetsNow(context, manager, ids)
                    }
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        const val ACTION_TOGGLE_ALT = "io.github.arrdock.widget.TOGGLE_ALT"

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, SpeedWidgetProvider::class.java))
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
            val cfg = app.container.credentialStore.getConfig(ServiceType.QBITTORRENT)
            val summary = if (cfg.isConfigured) {
                app.container.qbitRepository.getTransferSummary(cfg, emptyList())
            } else null

            val views = RemoteViews(context.packageName, R.layout.widget_speed).apply {
                setTextViewText(R.id.widget_dl_speed, "↓ ${Formatters.speed(summary?.dlSpeedBytesPerSec ?: 0L)}")
                setTextViewText(R.id.widget_ul_speed, "↑ ${Formatters.speed(summary?.ulSpeedBytesPerSec ?: 0L)}")
                setTextViewText(R.id.widget_alt_btn, if (summary?.altSpeedEnabled == true) "ALT ON" else "ALT")
                setTextColor(
                    R.id.widget_alt_btn,
                    if (summary?.altSpeedEnabled == true) 0xFFF59E0B.toInt() else 0xFF22D3EE.toInt()
                )

                val openIntent = PendingIntent.getActivity(
                    context,
                    0,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_dl_speed, openIntent)

                val toggleIntent = PendingIntent.getBroadcast(
                    context,
                    1,
                    Intent(context, SpeedWidgetProvider::class.java).apply {
                        action = ACTION_TOGGLE_ALT
                        setPackage(context.packageName)
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_alt_btn, toggleIntent)
            }

            ids.forEach { manager.updateAppWidget(it, views) }
        }
    }
}
