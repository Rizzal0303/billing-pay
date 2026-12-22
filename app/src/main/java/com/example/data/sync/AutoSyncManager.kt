package com.example.data.sync

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AutoSyncManager(
    private val networkMonitor: NetworkMonitor,
    private val mysqlSyncManager: MysqlSyncManager,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    private var watchJob: Job? = null
    private var lastQuickSyncTime = 0L

    private val _transportMode = MutableStateFlow(SyncTransportMode.IDLE)
    val transportMode: StateFlow<SyncTransportMode> = _transportMode.asStateFlow()

    private fun hasValidApiConfig(): Boolean =
        mysqlSyncManager.getApiUrl().isNotBlank() && mysqlSyncManager.getApiKey().isNotBlank()

    private fun updateMode(mode: SyncTransportMode) {
        if (_transportMode.value != mode) {
            _transportMode.value = mode
        }
        mysqlSyncManager.setTransportMode(mode)
    }

    init {
        // Automatically trigger sync and ensure live channel is running as soon as internet is restored
        networkMonitor.setOnNetworkAvailableListener {
            scope.launch {
                if (mysqlSyncManager.isAutoSyncEnabled() && hasValidApiConfig()) {
                    mysqlSyncManager.performFullAutoSync()
                }
            }
        }
    }

    fun startPeriodicSync() {
        if (watchJob?.isActive == true) return
        watchJob = scope.launch {
            // Initial sync on app launch / resume so delta cursor is fresh before opening long-poll
            if (networkMonitor.isOnline.value && mysqlSyncManager.isAutoSyncEnabled() && hasValidApiConfig()) {
                mysqlSyncManager.performFullAutoSync()
            }

            var inPollingFallback = false
            var nextRealtimeRetryAtMs = 0L
            var consecutiveRapidFailures = 0
            var consecutiveErrors = 0

            while (isActive) {
                val canSync = networkMonitor.isOnline.value &&
                    mysqlSyncManager.isAutoSyncEnabled() &&
                    hasValidApiConfig()

                if (!canSync) {
                    updateMode(SyncTransportMode.IDLE)
                    delay(3_000L)
                    continue
                }

                val now = System.currentTimeMillis()
                if (inPollingFallback && now >= nextRealtimeRetryAtMs) {
                    inPollingFallback = false
                    consecutiveRapidFailures = 0
                    consecutiveErrors = 0
                }

                if (inPollingFallback) {
                    updateMode(SyncTransportMode.POLLING_FALLBACK)
                    delay(SyncWatchPolicy.FALLBACK_POLL_INTERVAL_MS)
                    if (!isActive) break
                    if (networkMonitor.isOnline.value && mysqlSyncManager.isAutoSyncEnabled() && hasValidApiConfig()) {
                        mysqlSyncManager.performFullAutoSync()
                    }
                    continue
                }

                updateMode(SyncTransportMode.REALTIME)
                val startedAt = System.currentTimeMillis()
                val cursor = mysqlSyncManager.getDeltaCursor()
                val watchResult = mysqlSyncManager.watchServerChanges(
                    sinceMs = cursor,
                    timeoutSeconds = SyncWatchPolicy.WATCH_TIMEOUT_SECONDS
                )
                val elapsedMs = System.currentTimeMillis() - startedAt

                if (!isActive) break

                when (watchResult) {
                    is WatchChangesResult.ChangesAvailable -> {
                        consecutiveRapidFailures = 0
                        consecutiveErrors = 0
                        // Brief debounce to coalesce burst writes from another device into a single delta pull
                        delay(250L)
                        if (isActive && networkMonitor.isOnline.value && mysqlSyncManager.isAutoSyncEnabled() && hasValidApiConfig()) {
                            mysqlSyncManager.performFullAutoSync()
                        }
                    }

                    is WatchChangesResult.Unchanged -> {
                        consecutiveRapidFailures = 0
                        consecutiveErrors = 0
                        delay(150L)
                    }

                    is WatchChangesResult.Unsupported -> {
                        inPollingFallback = true
                        nextRealtimeRetryAtMs = System.currentTimeMillis() +
                            SyncWatchPolicy.RETRY_REALTIME_AFTER_UNSUPPORTED_MS
                        updateMode(SyncTransportMode.POLLING_FALLBACK)
                    }

                    is WatchChangesResult.Error -> {
                        consecutiveErrors++
                        val (nextRapidCount, shouldFallback) = SyncWatchPolicy.shouldFallbackOnError(
                            elapsedMs = if (watchResult.isQuickFailure) elapsedMs else SyncWatchPolicy.RAPID_FAILURE_THRESHOLD_MS,
                            consecutiveRapidFailures = consecutiveRapidFailures
                        )
                        consecutiveRapidFailures = nextRapidCount

                        if (shouldFallback) {
                            inPollingFallback = true
                            nextRealtimeRetryAtMs = System.currentTimeMillis() +
                                SyncWatchPolicy.RETRY_REALTIME_AFTER_FAILURES_MS
                            updateMode(SyncTransportMode.POLLING_FALLBACK)
                        } else {
                            delay(SyncWatchPolicy.computeRetryBackoffMs(consecutiveErrors))
                        }
                    }
                }
            }
        }
    }

    fun stopPeriodicSync() {
        watchJob?.cancel()
        watchJob = null
        updateMode(SyncTransportMode.IDLE)
    }

    fun restartSyncLoop() {
        stopPeriodicSync()
        startPeriodicSync()
    }

    fun triggerQuickSyncIfConnected() {
        val now = System.currentTimeMillis()
        if (now - lastQuickSyncTime < 5_000L) return // Debounce 5 seconds to avoid spamming
        lastQuickSyncTime = now
        scope.launch {
            if (networkMonitor.isOnline.value && mysqlSyncManager.isAutoSyncEnabled() && hasValidApiConfig()) {
                mysqlSyncManager.performFullAutoSync()
            }
        }
    }

    fun triggerManualSync(onComplete: (Result<String>) -> Unit = {}) {
        scope.launch {
            val result = mysqlSyncManager.performFullAutoSync()
            onComplete(result)
        }
    }
}
