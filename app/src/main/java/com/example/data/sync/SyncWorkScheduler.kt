package com.example.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit

object SyncWorkScheduler {
    const val PERIODIC_WORK_NAME = "gobilling_periodic_sync"
    const val QUEUE_FLUSH_WORK_NAME = "gobilling_queue_flush"
    const val WORK_TAG = "gobilling_bg_sync"

    private const val PERIODIC_INTERVAL_MINUTES = 15L
    private const val PERIODIC_BACKOFF_SECONDS = 30L
    private const val FLUSH_BACKOFF_SECONDS = 15L

    private fun connectedConstraints(): Constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    fun syncScheduleWithConfig(
        context: Context,
        autoSyncEnabled: Boolean,
        hasValidConfig: Boolean
    ) {
        if (autoSyncEnabled && hasValidConfig) {
            ensurePeriodicSyncScheduled(context)
        } else {
            cancelAll(context)
        }
    }

    fun ensurePeriodicSyncScheduled(context: Context) {
        try {
            val request = PeriodicWorkRequestBuilder<BackgroundSyncWorker>(
                PERIODIC_INTERVAL_MINUTES,
                TimeUnit.MINUTES
            )
                .setConstraints(connectedConstraints())
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    PERIODIC_BACKOFF_SECONDS,
                    TimeUnit.SECONDS
                )
                .addTag(WORK_TAG)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } catch (_: Exception) {
            // Aman saat dijalankan di unit test JVM tanpa WorkManager terinisialisasi
        }
    }

    fun enqueueImmediateQueueFlush(context: Context) {
        try {
            val request = OneTimeWorkRequestBuilder<BackgroundSyncWorker>()
                .setConstraints(connectedConstraints())
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    FLUSH_BACKOFF_SECONDS,
                    TimeUnit.SECONDS
                )
                .addTag(WORK_TAG)
                .build()

            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                QUEUE_FLUSH_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request
            )
        } catch (_: Exception) {
            // Aman saat dijalankan di unit test JVM tanpa WorkManager terinisialisasi
        }
    }

    fun cancelAll(context: Context) {
        try {
            val wm = WorkManager.getInstance(context.applicationContext)
            wm.cancelUniqueWork(PERIODIC_WORK_NAME)
            wm.cancelUniqueWork(QUEUE_FLUSH_WORK_NAME)
        } catch (_: Exception) {
            // Aman saat dijalankan di unit test JVM tanpa WorkManager terinisialisasi
        }
    }

    fun observePeriodicScheduled(context: Context): Flow<Boolean> {
        return try {
            WorkManager.getInstance(context.applicationContext)
                .getWorkInfosForUniqueWorkFlow(PERIODIC_WORK_NAME)
                .map { infos ->
                    infos.any { info ->
                        info.state == WorkInfo.State.ENQUEUED ||
                            info.state == WorkInfo.State.RUNNING ||
                            info.state == WorkInfo.State.BLOCKED
                    }
                }
        } catch (_: Exception) {
            flowOf(false)
        }
    }
}
