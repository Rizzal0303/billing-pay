package com.example.data.sync

import org.json.JSONObject

enum class SyncTransportMode {
    IDLE,
    REALTIME,
    POLLING_FALLBACK
}

sealed class WatchChangesResult {
    data class ChangesAvailable(
        val latestChangeMs: Long,
        val serverTime: Long
    ) : WatchChangesResult()

    data class Unchanged(
        val serverTime: Long
    ) : WatchChangesResult()

    data class Unsupported(
        val reason: String
    ) : WatchChangesResult()

    data class Error(
        val message: String,
        val isQuickFailure: Boolean = false
    ) : WatchChangesResult()
}

/**
 * Pure policy & parser helpers for HTTP long-polling so fallback rules and
 * response parsing can be unit-tested cleanly on the JVM.
 */
object SyncWatchPolicy {
    const val WATCH_TIMEOUT_SECONDS = 20
    const val FALLBACK_POLL_INTERVAL_MS = 15_000L
    const val RAPID_FAILURE_THRESHOLD_MS = 4_000L
    const val MAX_RAPID_FAILURES_BEFORE_FALLBACK = 3
    const val RETRY_REALTIME_AFTER_UNSUPPORTED_MS = 5L * 60L * 1000L
    const val RETRY_REALTIME_AFTER_FAILURES_MS = 2L * 60L * 1000L
    const val MAX_WATCH_BACKOFF_MS = 30_000L

    fun parseWatchResponse(httpCode: Int, body: String): WatchChangesResult {
        if (httpCode == 404 || httpCode == 405) {
            return WatchChangesResult.Unsupported("Endpoint watch_changes tidak tersedia (HTTP $httpCode)")
        }

        val json = try {
            JSONObject(body)
        } catch (_: Exception) {
            return if (httpCode == 400) {
                WatchChangesResult.Unsupported("Server belum mendukung watch_changes (HTTP 400)")
            } else {
                WatchChangesResult.Error("Respons watch_changes tidak valid (HTTP $httpCode)")
            }
        }

        val status = json.optString("status", "")
        val message = json.optString("message", "")
        if (status != "success") {
            val lowerMsg = message.lowercase()
            val isUnknownAction = httpCode == 400 && (
                lowerMsg.contains("tidak dikenali") ||
                    lowerMsg.contains("unknown") ||
                    lowerMsg.contains("watch_changes")
                )
            return if (isUnknownAction) {
                WatchChangesResult.Unsupported(message.ifBlank { "Server belum mendukung real-time watch" })
            } else {
                WatchChangesResult.Error(message.ifBlank { "Gagal memantau perubahan server (HTTP $httpCode)" })
            }
        }

        val hasChanges = json.optBoolean("has_changes", false)
        val serverTime = json.optLong("server_time", 0L)
        val latestChangeMs = json.optLong("latest_change_ms", 0L)

        return if (hasChanges) {
            WatchChangesResult.ChangesAvailable(
                latestChangeMs = latestChangeMs,
                serverTime = serverTime
            )
        } else {
            WatchChangesResult.Unchanged(serverTime = serverTime)
        }
    }

    fun computeRetryBackoffMs(consecutiveFailures: Int): Long {
        val safeFailures = consecutiveFailures.coerceAtLeast(1)
        return (2_000L * safeFailures).coerceAtMost(MAX_WATCH_BACKOFF_MS)
    }

    fun shouldFallbackOnError(
        elapsedMs: Long,
        consecutiveRapidFailures: Int
    ): Pair<Int, Boolean> {
        val nextCount = if (elapsedMs < RAPID_FAILURE_THRESHOLD_MS) {
            consecutiveRapidFailures + 1
        } else {
            0
        }
        return nextCount to (nextCount >= MAX_RAPID_FAILURES_BEFORE_FALLBACK)
    }
}
