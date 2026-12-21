package io.github.arrdock.core.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import io.github.arrdock.R
import io.github.arrdock.core.model.DiskWarningLevel
import io.github.arrdock.core.model.Formatters
import io.github.arrdock.data.aggregate.CockpitSnapshot

/**
 * Zero-cloud, zero-Firebase local notification helper for low disk space,
 * stalled downloads, and offline services.
 */
object AlertsNotifier {
    private const val CHANNEL_ID = "arrdock_alerts"
    private var lastAlertKey: String = ""

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "ArrDock Stack Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Local alerts for low disk space, stalled downloads, and offline services"
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun evaluateAndNotify(context: Context, snapshot: CockpitSnapshot) {
        val issues = mutableListOf<String>()

        snapshot.disks.firstOrNull { it.freeFraction < 0.10f || it.warningLevel == DiskWarningLevel.CRITICAL }?.let { disk ->
            issues.add("Low disk: ${disk.label} (${Formatters.bytes(disk.freeBytes)} free)")
        }

        val offline = snapshot.health.values.filter { it.configured && !it.online }
        if (offline.isNotEmpty()) {
            issues.add("Offline: ${offline.joinToString(", ") { it.type.label }}")
        }

        if (snapshot.transfer.stalledCount > 0) {
            issues.add("${snapshot.transfer.stalledCount} stalled torrent(s)")
        }

        if (issues.isEmpty()) {
            lastAlertKey = ""
            return
        }

        val summary = issues.joinToString(" • ")
        if (summary == lastAlertKey) return
        lastAlertKey = summary

        ensureChannel(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle("ArrDock Stack Alert")
            .setContentText(summary)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { manager.notify(1701, notification) }
    }
}
