package com.standby.clock.engine

import android.os.SystemClock
import com.standby.clock.ui.InteractiveToolsState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Application-scoped monotonic clock store for Focus Timer & Stopwatch (BUG-07, PERF-04):
 * - Computes exact elapsed/remaining time from monotonic elapsedRealtime() -> zero drift over hours.
 * - Survives closing and reopening StandByActivity or switching to DreamService.
 * - Clock provider is injectable for deterministic unit tests.
 */
class StandByToolsEngine(
    private val clockMs: () -> Long = { SystemClock.elapsedRealtime() }
) {
    private var timerTotalMs: Long = 25L * 60L * 1_000L
    private var timerRemainingBaseMs: Long = 25L * 60L * 1_000L
    private var timerStartedAtMs: Long? = null

    private var stopwatchAccumulatedMs: Long = 0L
    private var stopwatchStartedAtMs: Long? = null

    private val _state = MutableStateFlow(snapshot())
    val state: StateFlow<InteractiveToolsState> = _state.asStateFlow()

    val hasActiveClock: Boolean
        get() = timerStartedAtMs != null || stopwatchStartedAtMs != null

    fun refresh(): InteractiveToolsState {
        val snap = snapshot()
        _state.value = snap
        return snap
    }

    fun toggleTimer() {
        val now = clockMs()
        val started = timerStartedAtMs
        if (started != null) {
            val remaining = (timerRemainingBaseMs - (now - started)).coerceAtLeast(0L)
            timerRemainingBaseMs = remaining
            timerStartedAtMs = null
        } else {
            if (timerRemainingBaseMs <= 0L) {
                timerRemainingBaseMs = timerTotalMs
            }
            timerStartedAtMs = now
        }
        refresh()
    }

    fun resetTimer() {
        timerStartedAtMs = null
        timerRemainingBaseMs = timerTotalMs
        refresh()
    }

    fun adjustTimerMinutes(deltaMinutes: Int) {
        val newTotalSeconds = ((timerTotalMs / 1_000L).toInt() + deltaMinutes * 60).coerceIn(60, 120 * 60)
        timerTotalMs = newTotalSeconds * 1_000L
        timerRemainingBaseMs = timerTotalMs
        timerStartedAtMs = null
        refresh()
    }

    fun toggleStopwatch() {
        val now = clockMs()
        val started = stopwatchStartedAtMs
        if (started != null) {
            stopwatchAccumulatedMs += (now - started).coerceAtLeast(0L)
            stopwatchStartedAtMs = null
        } else {
            stopwatchStartedAtMs = now
        }
        refresh()
    }

    fun resetStopwatch() {
        stopwatchStartedAtMs = null
        stopwatchAccumulatedMs = 0L
        refresh()
    }

    fun snapshot(): InteractiveToolsState {
        val now = clockMs()

        val timerStarted = timerStartedAtMs
        val currentTimerRemainingMs = if (timerStarted != null) {
            val rem = (timerRemainingBaseMs - (now - timerStarted)).coerceAtLeast(0L)
            if (rem == 0L) {
                timerRemainingBaseMs = 0L
                timerStartedAtMs = null
            }
            rem
        } else {
            timerRemainingBaseMs
        }

        val swStarted = stopwatchStartedAtMs
        val currentStopwatchMs = if (swStarted != null) {
            stopwatchAccumulatedMs + (now - swStarted).coerceAtLeast(0L)
        } else {
            stopwatchAccumulatedMs
        }

        return InteractiveToolsState(
            timerTotalSeconds = (timerTotalMs / 1_000L).toInt(),
            timerRemainingSeconds = ((currentTimerRemainingMs + 999L) / 1_000L).toInt(),
            isTimerRunning = timerStartedAtMs != null,
            stopwatchMillis = currentStopwatchMs,
            isStopwatchRunning = stopwatchStartedAtMs != null
        )
    }
}

object StandByToolsStore {
    val engine = StandByToolsEngine()
}
