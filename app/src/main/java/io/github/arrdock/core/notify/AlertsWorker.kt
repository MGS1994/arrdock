package io.github.arrdock.core.notify

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.arrdock.ArrDockApp
import io.github.arrdock.core.model.ServiceType
import java.util.concurrent.TimeUnit

/**
 * Zero-cloud, zero-Firebase periodic worker using AndroidX WorkManager.
 * Evaluates low disk space, offline services, stalled downloads, and optional
 * free-space auto-pause / Alt-Speed guard even when ArrDock is closed.
 */
class AlertsWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ArrDockApp ?: return Result.success()
        val container = app.container
        if (!container.credentialStore.localAlertsEnabled.value &&
            container.credentialStore.freeSpacePauseGb.value <= 0
        ) {
            return Result.success()
        }

        val snapshot = runCatching { container.cockpitAggregator.refresh() }.getOrNull()
            ?: return Result.retry()

        if (container.credentialStore.localAlertsEnabled.value) {
            AlertsNotifier.evaluateAndNotify(applicationContext, snapshot)
        }

        // Enforce optional Free-Space Auto-Pause / Alt-Speed guard
        val thresholdGb = container.credentialStore.freeSpacePauseGb.value
        if (thresholdGb > 0) {
            val thresholdBytes = thresholdGb.toLong() * 1024L * 1024L * 1024L
            val lowDisk = snapshot.disks.any { it.totalBytes > 0L && it.freeBytes < thresholdBytes }
            if (lowDisk) {
                val qbitCfg = container.credentialStore.getConfig(ServiceType.QBITTORRENT)
                if (qbitCfg.isConfigured) {
                    if (container.credentialStore.freeSpaceUseAltSpeed.value) {
                        if (!snapshot.transfer.altSpeedEnabled) {
                            container.qbitRepository.toggleAltSpeed(qbitCfg)
                        }
                    } else if (!snapshot.transfer.allPaused) {
                        container.qbitRepository.setPaused(qbitCfg, "all", pause = true)
                    }
                }
            }
        }

        return Result.success()
    }
}

object AlertsScheduler {
    private const val WORK_NAME = "arrdock_periodic_alerts"

    fun sync(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val req = PeriodicWorkRequestBuilder<AlertsWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        wm.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
    }
}
