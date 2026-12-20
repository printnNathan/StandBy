package com.standby.clock.ui.standby

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun rememberCurrentDateTime(refreshMs: Long = 200L): State<LocalDateTime> {
    val state = remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(refreshMs) {
        while (true) {
            state.value = LocalDateTime.now()
            delay(refreshMs)
        }
    }
    return state
}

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
