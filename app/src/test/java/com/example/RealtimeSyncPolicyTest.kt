package com.example

import com.example.data.local.entity.SyncConflictEntity
import com.example.data.sync.SyncAlertThrottle
import com.example.data.sync.SyncWatchPolicy
import com.example.data.sync.WatchChangesResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RealtimeSyncPolicyTest {

    @Test
    fun parseWatchResponse_changesAvailable() {
        val body = """
            {
              "status": "success",
              "has_changes": true,
              "latest_change_ms": 1700000005000,
              "server_time": 1700000006000,
              "mode": "watch"
            }
        """.trimIndent()

        val result = SyncWatchPolicy.parseWatchResponse(200, body)
        assertTrue(result is WatchChangesResult.ChangesAvailable)
        val avail = result as WatchChangesResult.ChangesAvailable
        assertEquals(1700000005000L, avail.latestChangeMs)
        assertEquals(1700000006000L, avail.serverTime)
    }

    @Test
    fun parseWatchResponse_unchanged() {
        val body = """{"status":"success","has_changes":false,"server_time":1700000010000}"""
        val result = SyncWatchPolicy.parseWatchResponse(200, body)
        assertTrue(result is WatchChangesResult.Unchanged)
        assertEquals(1700000010000L, (result as WatchChangesResult.Unchanged).serverTime)
    }

    @Test
    fun parseWatchResponse_unsupportedOlderServer() {
        val body = """{"status":"error","code":400,"message":"Aksi (watch_changes) tidak dikenali oleh billingku.php."}"""
        val result400 = SyncWatchPolicy.parseWatchResponse(400, body)
        assertTrue(result400 is WatchChangesResult.Unsupported)

        val result404 = SyncWatchPolicy.parseWatchResponse(404, "Not Found")
        assertTrue(result404 is WatchChangesResult.Unsupported)
    }

    @Test
    fun parseWatchResponse_invalidJsonAndServerError() {
        val invalid = SyncWatchPolicy.parseWatchResponse(500, "<html>500</html>")
        assertTrue(invalid is WatchChangesResult.Error)

        val serverErr = SyncWatchPolicy.parseWatchResponse(
            500,
            """{"status":"error","message":"Database timeout"}"""
        )
        assertTrue(serverErr is WatchChangesResult.Error)
        assertEquals("Database timeout", (serverErr as WatchChangesResult.Error).message)
    }

    @Test
    fun fallbackPolicy_switchesAfterThreeRapidFailures() {
        val (c1, f1) = SyncWatchPolicy.shouldFallbackOnError(elapsedMs = 500L, consecutiveRapidFailures = 0)
        assertEquals(1, c1)
        assertFalse(f1)

        val (c2, f2) = SyncWatchPolicy.shouldFallbackOnError(elapsedMs = 1200L, consecutiveRapidFailures = c1)
        assertEquals(2, c2)
        assertFalse(f2)

        val (c3, f3) = SyncWatchPolicy.shouldFallbackOnError(elapsedMs = 300L, consecutiveRapidFailures = c2)
        assertEquals(3, c3)
        assertTrue(f3)

        // Slow transient error resets rapid failure streak
        val (resetCount, resetFallback) = SyncWatchPolicy.shouldFallbackOnError(
            elapsedMs = 10_000L,
            consecutiveRapidFailures = 2
        )
        assertEquals(0, resetCount)
        assertFalse(resetFallback)
    }

    @Test
    fun retryBackoff_capsAtMax() {
        assertEquals(2_000L, SyncWatchPolicy.computeRetryBackoffMs(1))
        assertEquals(6_000L, SyncWatchPolicy.computeRetryBackoffMs(3))
        assertEquals(SyncWatchPolicy.MAX_WATCH_BACKOFF_MS, SyncWatchPolicy.computeRetryBackoffMs(50))
    }

    @Test
    fun alertThrottle_conflictDeduplicatesUntilChangedOrCooldown() {
        val c1 = SyncConflictEntity(
            entityType = "CUSTOMER",
            entityId = 10L,
            displayTitle = "Budi",
            baseUpdatedAt = 100L,
            localUpdatedAt = 200L,
            serverUpdatedAt = 300L,
            localJson = "{}",
            serverJson = "{}"
        )
        val c2 = c1.copy(entityId = 20L, displayTitle = "Siti")
        val sig1 = SyncAlertThrottle.buildConflictSignature(listOf(c1))
        val sig1Reordered = SyncAlertThrottle.buildConflictSignature(listOf(c2, c1))
        val sig2 = SyncAlertThrottle.buildConflictSignature(listOf(c1, c2))
        assertEquals(sig1Reordered, sig2)

        val now = 1_000_000L
        assertTrue(SyncAlertThrottle.shouldNotifyConflict(sig1, "", 0L, now))
        assertFalse(SyncAlertThrottle.shouldNotifyConflict(sig1, sig1, now, now + 60_000L))
        assertTrue(
            SyncAlertThrottle.shouldNotifyConflict(
                sig1,
                sig1,
                now,
                now + SyncAlertThrottle.CONFLICT_COOLDOWN_MS + 1L
            )
        )
        assertTrue(SyncAlertThrottle.shouldNotifyConflict(sig2, sig1, now, now + 10_000L))
    }

    @Test
    fun alertThrottle_failureRequiresThresholdAndRespectsCooldown() {
        val now = 10_000_000L
        assertFalse(SyncAlertThrottle.shouldNotifyFailure(1, 0L, now))
        assertFalse(SyncAlertThrottle.shouldNotifyFailure(2, 0L, now))
        assertTrue(SyncAlertThrottle.shouldNotifyFailure(3, 0L, now))
        assertFalse(SyncAlertThrottle.shouldNotifyFailure(4, now, now + 5 * 60_000L))
        assertTrue(
            SyncAlertThrottle.shouldNotifyFailure(
                5,
                now,
                now + SyncAlertThrottle.FAILURE_COOLDOWN_MS + 1L
            )
        )
    }
}
