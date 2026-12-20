package com.standby.clock.ui.standby

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * PERF-01 fix: ticks at most once per second, aligned precisely to the second boundary,
 * and read only inside leaf clock composables so HorizontalPager / HUD never recompose.
 */
@Composable
fun rememberSecondTickDateTime(): State<LocalDateTime> {
    val state = remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = LocalDateTime.now()
            state.value = now
            val millisPastSecond = (now.nano / 1_000_000L).coerceIn(0L, 999L)
            val delayMs = (1_000L - millisPastSecond).coerceIn(50L, 1_000L)
            delay(delayMs)
        }
    }
    return state
}

/**
 * Used exclusively by smooth-hand analog / chrono clocks when seconds are enabled.
 */
@Composable
fun rememberSmoothClockDateTime(smooth: Boolean): State<LocalDateTime> {
    if (!smooth) return rememberSecondTickDateTime()
    val state = remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameMillis {
                state.value = LocalDateTime.now()
            }
            // ~20 fps is visually indistinguishable for sweeping clock hands while using 1/3 the CPU of 60 fps
            delay(48L)
        }
    }
    return state
}

@Composable
fun rememberCurrentDateTime(): State<LocalDateTime> = rememberSecondTickDateTime()

fun LocalDateTime.formatHours(use24Hour: Boolean): String {
    val h = if (use24Hour) {
        hour
    } else {
        val mod = hour % 12
        if (mod == 0) 12 else mod
    }
    return h.toString().padStart(2, '0')
}

fun LocalDateTime.formatMinutes(): String = minute.toString().padStart(2, '0')

fun LocalDateTime.formatSeconds(): String = second.toString().padStart(2, '0')

fun LocalDateTime.formatAmPm(): String = if (hour < 12) "AM" else "PM"

fun LocalDateTime.formatShortDatePt(): String {
    val formatter = DateTimeFormatter.ofPattern("EEE, d 'de' MMM", Locale.forLanguageTag("pt-BR"))
    return format(formatter).replaceFirstChar { it.uppercase() }
}

fun LocalDateTime.formatMonthNamePt(): String {
    val formatter = DateTimeFormatter.ofPattern("MMMM", Locale.forLanguageTag("pt-BR"))
    return format(formatter).uppercase()
}

fun LocalDateTime.formatWeekdayPt(): String {
    val formatter = DateTimeFormatter.ofPattern("EEEE", Locale.forLanguageTag("pt-BR"))
    return format(formatter).replaceFirstChar { it.uppercase() }
}
