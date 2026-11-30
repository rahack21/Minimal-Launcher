package com.minima.launcher.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.minima.launcher.LauncherApp
import java.util.concurrent.TimeUnit

/**
 * Periodic updates: once a day (only when the device is idle and battery isn't low)
 * refreshes the offline app/icon cache, reloads the icon pack and writes a local auto-backup.
 */
class MaintenanceWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = runCatching {
        val c = (applicationContext as LauncherApp).container
        c.iconPacks.invalidate()
        c.repository.load(c.store.state.value.settings.iconPack)
        c.backup.writeAutoBackup()
        Result.success()
    }.getOrElse { Result.retry() }

    companion object {
        private const val PERIODIC = "minima_periodic_maintenance"
        private const val ONE_SHOT = "minima_maintenance_now"

        fun sync(context: Context, enabled: Boolean) {
            val wm = WorkManager.getInstance(context)
            if (!enabled) {
                wm.cancelUniqueWork(PERIODIC)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .setRequiresDeviceIdle(true)
                .build()
            val request = PeriodicWorkRequestBuilder<MaintenanceWorker>(24, TimeUnit.HOURS)
                .setConstraints(constraints)
                .build()
            wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun runNow(context: Context) {
            WorkManager.getInstance(context).enqueueUniqueWork(
                ONE_SHOT, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<MaintenanceWorker>().build()
            )
        }
    }
}
