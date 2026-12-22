package com.example.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.AppDatabase

class BackgroundSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val db = AppDatabase.getDatabase(applicationContext)
        val syncManager = MysqlSyncManager(applicationContext, db)

        val hasConfig = syncManager.getApiUrl().isNotBlank() && syncManager.getApiKey().isNotBlank()
        if (!syncManager.isAutoSyncEnabled() || !hasConfig) {
            SyncWorkScheduler.cancelAll(applicationContext)
            return Result.success()
        }

        val syncResult = syncManager.performFullAutoSync(force = false)

        return syncResult.fold(
            onSuccess = {
                SyncAlertNotifier.onSyncSuccess(applicationContext)

                val conflicts = db.syncConflictDao().getAllConflictsSync()
                if (conflicts.isNotEmpty()) {
                    SyncAlertNotifier.onConflictsDetected(applicationContext, conflicts)
                } else {
                    SyncAlertNotifier.clearConflictAlert(applicationContext)
                }

                val remainingQueue = db.syncQueueDao().getPendingCountSync()
                if (remainingQueue > 0 && runAttemptCount < MAX_BG_RETRIES) {
                    Result.retry()
                } else {
                    Result.success()
                }
            },
            onFailure = { err ->
                val message = err.message ?: "Gagal menyinkronkan data di latar belakang."
                SyncAlertNotifier.onSyncFailure(applicationContext, message)
                if (runAttemptCount < MAX_BG_RETRIES) {
                    Result.retry()
                } else {
                    // Jangan terus mengulang agresif; jadwal periodik 15 menit akan mencoba lagi
                    Result.success()
                }
            }
        )
    }

    companion object {
        private const val MAX_BG_RETRIES = 3
    }
}
