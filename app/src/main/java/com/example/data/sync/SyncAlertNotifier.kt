package com.example.data.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.entity.SyncConflictEntity

/**
 * Pure throttling decision logic for background sync notifications so we can
 * verify anti-spam rules cleanly on the JVM.
 */
object SyncAlertThrottle {
    const val FAILURE_THRESHOLD = 3
    const val FAILURE_COOLDOWN_MS = 60L * 60L * 1000L // 1 jam
    const val CONFLICT_COOLDOWN_MS = 6L * 60L * 60L * 1000L // 6 jam

    fun buildConflictSignature(conflicts: List<SyncConflictEntity>): String {
        if (conflicts.isEmpty()) return ""
        return conflicts
            .sortedBy { "${it.entityType}:${it.entityId}" }
            .joinToString("|") { "${it.entityType}:${it.entityId}:${it.localUpdatedAt}:${it.serverUpdatedAt}" }
    }

    fun shouldNotifyConflict(
        newSignature: String,
        lastSignature: String,
        lastNotifiedAtMs: Long,
        nowMs: Long
    ): Boolean {
        if (newSignature.isBlank()) return false
        if (newSignature != lastSignature) return true
        return (nowMs - lastNotifiedAtMs) >= CONFLICT_COOLDOWN_MS
    }

    fun shouldNotifyFailure(
        consecutiveFailures: Int,
        lastNotifiedAtMs: Long,
        nowMs: Long
    ): Boolean {
        if (consecutiveFailures < FAILURE_THRESHOLD) return false
        if (lastNotifiedAtMs <= 0L) return true
        return (nowMs - lastNotifiedAtMs) >= FAILURE_COOLDOWN_MS
    }
}

object SyncAlertNotifier {
    const val CHANNEL_ID = "sync_alerts_channel"
    private const val CHANNEL_NAME = "Peringatan Sinkronisasi"
    private const val CHANNEL_DESC = "Pemberitahuan saat terjadi konflik edit atau sinkronisasi gagal berulang di latar belakang."

    private const val PREFS_NAME = "sync_alert_prefs"
    private const val KEY_CONSECUTIVE_FAILURES = "consecutive_failures"
    private const val KEY_LAST_FAILURE_ALERT_MS = "last_failure_alert_ms"
    private const val KEY_LAST_CONFLICT_SIGNATURE = "last_conflict_signature"
    private const val KEY_LAST_CONFLICT_ALERT_MS = "last_conflict_alert_ms"

    private const val NOTIFICATION_ID_CONFLICT = 4101
    private const val NOTIFICATION_ID_FAILURE = 4102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val existing = manager.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = CHANNEL_DESC
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun onSyncSuccess(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevFailures = prefs.getInt(KEY_CONSECUTIVE_FAILURES, 0)
        if (prevFailures > 0 || prefs.getLong(KEY_LAST_FAILURE_ALERT_MS, 0L) > 0L) {
            prefs.edit()
                .putInt(KEY_CONSECUTIVE_FAILURES, 0)
                .putLong(KEY_LAST_FAILURE_ALERT_MS, 0L)
                .apply()
        }
        try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_FAILURE)
        } catch (_: Exception) {
            // Abaikan bila sistem membatasi NotificationManager
        }
    }

    fun onSyncFailure(context: Context, errorMessage: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val nextFailures = prefs.getInt(KEY_CONSECUTIVE_FAILURES, 0) + 1
        val lastAlertMs = prefs.getLong(KEY_LAST_FAILURE_ALERT_MS, 0L)
        val now = System.currentTimeMillis()

        prefs.edit().putInt(KEY_CONSECUTIVE_FAILURES, nextFailures).apply()

        if (!SyncAlertThrottle.shouldNotifyFailure(nextFailures, lastAlertMs, now)) return

        val shortErr = errorMessage.trim().ifBlank { "Tidak dapat terhubung ke server." }
        val posted = showNotification(
            context = context,
            notificationId = NOTIFICATION_ID_FAILURE,
            title = "Sinkronisasi Gagal ($nextFailures×)",
            body = shortErr
        )
        if (posted) {
            prefs.edit().putLong(KEY_LAST_FAILURE_ALERT_MS, now).apply()
        }
    }

    fun onConflictsDetected(context: Context, conflicts: List<SyncConflictEntity>) {
        if (conflicts.isEmpty()) {
            clearConflictAlert(context)
            return
        }

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val signature = SyncAlertThrottle.buildConflictSignature(conflicts)
        val lastSignature = prefs.getString(KEY_LAST_CONFLICT_SIGNATURE, "") ?: ""
        val lastAlertMs = prefs.getLong(KEY_LAST_CONFLICT_ALERT_MS, 0L)
        val now = System.currentTimeMillis()

        if (!SyncAlertThrottle.shouldNotifyConflict(signature, lastSignature, lastAlertMs, now)) {
            return
        }

        val count = conflicts.size
        val title = if (count == 1) {
            "1 Konflik Edit Perlu Ditinjau"
        } else {
            "$count Konflik Edit Perlu Ditinjau"
        }
        val body = "Data diubah bersamaan di perangkat lain. Buka aplikasi untuk memilih versi yang benar."
        val posted = showNotification(
            context = context,
            notificationId = NOTIFICATION_ID_CONFLICT,
            title = title,
            body = body
        )
        if (posted) {
            prefs.edit()
                .putString(KEY_LAST_CONFLICT_SIGNATURE, signature)
                .putLong(KEY_LAST_CONFLICT_ALERT_MS, now)
                .apply()
        }
    }

    fun clearConflictAlert(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (!prefs.getString(KEY_LAST_CONFLICT_SIGNATURE, "").isNullOrEmpty()) {
            prefs.edit()
                .remove(KEY_LAST_CONFLICT_SIGNATURE)
                .remove(KEY_LAST_CONFLICT_ALERT_MS)
                .apply()
        }
        try {
            NotificationManagerCompat.from(context).cancel(NOTIFICATION_ID_CONFLICT)
        } catch (_: Exception) {
            // Abaikan bila sistem membatasi NotificationManager
        }
    }

    private fun showNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        return try {
            ensureChannel(context)
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            val pendingIntent = PendingIntent.getActivity(context, notificationId, intent, pendingFlags)

            val notification = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .build()

            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
