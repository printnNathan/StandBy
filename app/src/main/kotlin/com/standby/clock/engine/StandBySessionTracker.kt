package com.standby.clock.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Coordinates runtime state between StandByMonitorService, MainActivity, and StandByActivity so:
 * 1) Pressing Power / Home / Recents never triggers an infinite relaunch loop (BUG-01, BUG-06).
 * 2) Auto-exiting back to portrait immediately re-arms the service for the next horizontal rotation.
 */
object StandBySessionTracker {
    @Volatile
    var isStandByVisible: Boolean = false

    @Volatile
    var isMainAppForeground: Boolean = false

    @Volatile
    var dismissedWhileChargingLandscape: Boolean = false

    @Volatile
    private var onPortraitResetListener: (() -> Unit)? = null

    private val _isMonitorRunning = MutableStateFlow(false)
    val isMonitorRunning: StateFlow<Boolean> = _isMonitorRunning.asStateFlow()

    fun setMonitorRunning(running: Boolean) {
        _isMonitorRunning.value = running
    }

    fun registerPortraitResetListener(listener: (() -> Unit)?) {
        onPortraitResetListener = listener
    }

    fun onManuallyDismissed() {
        dismissedWhileChargingLandscape = true
    }

    fun onAutoExitedToPortrait() {
        dismissedWhileChargingLandscape = false
        onPortraitResetListener?.invoke()
    }

    fun resetDismissLatch() {
        dismissedWhileChargingLandscape = false
    }
}
