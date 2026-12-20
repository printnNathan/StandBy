package com.standby.clock.ui.standby

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.standby.clock.data.AccentPalette
import com.standby.clock.data.DeviceSensorState
import com.standby.clock.data.StandByPalettes
import com.standby.clock.data.StandByPreferences
import com.standby.clock.data.WidgetType
import com.standby.clock.ui.InteractiveToolsState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun WidgetsModeScreen(
    preferences: StandByPreferences,
    sensors: DeviceSensorState,
    tools: InteractiveToolsState,
    isNightMode: Boolean,
    now: LocalDateTime,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onAdjustTimerMinutes: (Int) -> Unit,
    onToggleStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = if (isNightMode) StandByPalettes.NightRed else preferences.accentPalette

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SmartWidgetStack(
            widgets = preferences.leftWidgetOrder,
            indicatorOnStart = true,
            palette = palette,
            preferences = preferences,
            sensors = sensors,
            tools = tools,
            isNightMode = isNightMode,
            now = now,
            onToggleTimer = onToggleTimer,
            onResetTimer = onResetTimer,
            onAdjustTimerMinutes = onAdjustTimerMinutes,
            onToggleStopwatch = onToggleStopwatch,
            onResetStopwatch = onResetStopwatch,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )

        SmartWidgetStack(
            widgets = preferences.rightWidgetOrder,
            indicatorOnStart = false,
            palette = palette,
            preferences = preferences,
            sensors = sensors,
            tools = tools,
            isNightMode = isNightMode,
            now = now,
            onToggleTimer = onToggleTimer,
            onResetTimer = onResetTimer,
            onAdjustTimerMinutes = onAdjustTimerMinutes,
            onToggleStopwatch = onToggleStopwatch,
            onResetStopwatch = onResetStopwatch,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

@Composable
private fun SmartWidgetStack(
    widgets: List<WidgetType>,
    indicatorOnStart: Boolean,
    palette: AccentPalette,
    preferences: StandByPreferences,
    sensors: DeviceSensorState,
    tools: InteractiveToolsState,
    isNightMode: Boolean,
    now: LocalDateTime,
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onAdjustTimerMinutes: (Int) -> Unit,
    onToggleStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState { widgets.size }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (indicatorOnStart) {
            StackIndicatorDots(
                count = widgets.size,
                current = pagerState.currentPage,
                accent = palette.primary,
                isNightMode = isNightMode
            )
        }

        VerticalPager(
            state = pagerState,
            pageSpacing = 14.dp,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) { page ->
            val widgetType = widgets[page]
            WidgetGlassCard(isNightMode = isNightMode, palette = palette) {
                when (widgetType) {
                    WidgetType.ANALOG_CLOCK -> AnalogClockWidget(
                        now = now,
                        palette = palette,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode
                    )
                    WidgetType.DIGITAL_CLOCK -> DigitalClockWidget(
                        now = now,
                        palette = palette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode
                    )
                    WidgetType.CALENDAR -> CalendarWidget(
                        now = now,
                        palette = palette,
                        isNightMode = isNightMode
                    )
                    WidgetType.BATTERY -> BatteryWidget(
                        sensors = sensors,
                        palette = palette,
                        isNightMode = isNightMode
                    )
                    WidgetType.FOCUS_TIMER -> FocusTimerWidget(
                        tools = tools,
                        palette = palette,
                        isNightMode = isNightMode,
                        onToggle = onToggleTimer,
                        onReset = onResetTimer,
                        onAdjustMinutes = onAdjustTimerMinutes
                    )
                    WidgetType.STOPWATCH -> StopwatchWidget(
                        tools = tools,
                        palette = palette,
                        isNightMode = isNightMode,
                        onToggle = onToggleStopwatch,
                        onReset = onResetStopwatch
                    )
                }
            }
        }

        if (!indicatorOnStart) {
            StackIndicatorDots(
                count = widgets.size,
                current = pagerState.currentPage,
                accent = palette.primary,
                isNightMode = isNightMode
            )
        }
    }
}

@Composable
private fun StackIndicatorDots(
    count: Int,
    current: Int,
    accent: Color,
    isNightMode: Boolean
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        repeat(count) { idx ->
            val selected = idx == current
            Box(
                modifier = Modifier
                    .size(width = 4.dp, height = if (selected) 14.dp else 5.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) accent.copy(alpha = 0.85f)
                        else Color.White.copy(alpha = if (isNightMode) 0.12f else 0.22f)
                    )
            )
        }
    }
}

@Composable
private fun WidgetGlassCard(
    isNightMode: Boolean,
    palette: AccentPalette,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(32.dp)
    val bgBrush = if (isNightMode) {
        Brush.verticalGradient(listOf(Color(0xFF140404), Color(0xFF0A0202)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFF19191D), Color(0xFF101013)))
    }
    val borderColor = if (isNightMode) {
        palette.secondary.copy(alpha = 0.22f)
    } else {
        Color.White.copy(alpha = 0.09f)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, borderColor, shape)
            .padding(20.dp)
    ) {
        content()
    }
}

@Composable
private fun AnalogClockWidget(
    now: LocalDateTime,
    palette: AccentPalette,
    showSeconds: Boolean,
    isNightMode: Boolean
) {
    val handPrimary = if (isNightMode) palette.primary else Color(0xFFF5F5F7)
    val tickMuted = if (isNightMode) palette.secondary.copy(alpha = 0.45f) else Color(0xFF63636A)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxHeight(0.92f)
                .aspectRatio(1f)
        ) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = if (isNightMode) Color(0xFF1D0606) else Color(0xFF222227),
                radius = radius,
                center = center
            )

            for (i in 0 until 60) {
                val isHour = i % 5 == 0
                val angleRad = (i * 6.0 - 90.0) * PI / 180.0
                val outerR = radius - 8.dp.toPx()
                val innerR = outerR - if (isHour) 12.dp.toPx() else 5.dp.toPx()
                drawLine(
                    color = if (isHour) handPrimary else tickMuted,
                    start = Offset(
                        center.x + (innerR * cos(angleRad)).toFloat(),
                        center.y + (innerR * sin(angleRad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (outerR * cos(angleRad)).toFloat(),
                        center.y + (outerR * sin(angleRad)).toFloat()
                    ),
                    strokeWidth = if (isHour) 2.8.dp.toPx() else 1.2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            val smoothSeconds = now.second + now.nano / 1_000_000_000f
            val smoothMinutes = now.minute + smoothSeconds / 60f
            val smoothHours = (now.hour % 12) + smoothMinutes / 60f

            val hourAngle = (smoothHours * 30.0 - 90.0) * PI / 180.0
            drawLine(
                color = handPrimary,
                start = center,
                end = Offset(
                    center.x + (radius * 0.48f * cos(hourAngle)).toFloat(),
                    center.y + (radius * 0.48f * sin(hourAngle)).toFloat()
                ),
                strokeWidth = 6.dp.toPx(),
                cap = StrokeCap.Round
            )

            val minAngle = (smoothMinutes * 6.0 - 90.0) * PI / 180.0
            drawLine(
                color = handPrimary,
                start = center,
                end = Offset(
                    center.x + (radius * 0.72f * cos(minAngle)).toFloat(),
                    center.y + (radius * 0.72f * sin(minAngle)).toFloat()
                ),
                strokeWidth = 4.2.dp.toPx(),
                cap = StrokeCap.Round
            )

            if (showSeconds) {
                val secAngle = (smoothSeconds * 6.0 - 90.0) * PI / 180.0
                drawLine(
                    color = palette.primary,
                    start = Offset(
                        center.x - (radius * 0.14f * cos(secAngle)).toFloat(),
                        center.y - (radius * 0.14f * sin(secAngle)).toFloat()
                    ),
                    end = Offset(
                        center.x + (radius * 0.80f * cos(secAngle)).toFloat(),
                        center.y + (radius * 0.80f * sin(secAngle)).toFloat()
                    ),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }

            drawCircle(color = palette.primary, radius = 5.dp.toPx(), center = center)
            drawCircle(color = Color.Black, radius = 2.dp.toPx(), center = center)
        }
    }
}

@Composable
private fun DigitalClockWidget(
    now: LocalDateTime,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean
) {
    val fg = if (isNightMode) palette.primary else Color(0xFFF5F5F7)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = now.formatWeekdayPt().uppercase(),
                color = palette.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            if (!use24Hour) {
                Text(
                    text = now.formatAmPm(),
                    color = palette.secondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Column {
            Text(
                text = now.formatHours(use24Hour),
                color = fg,
                style = TextStyle(
                    fontSize = 68.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = 64.sp,
                    letterSpacing = (-2).sp,
                    fontFeatureSettings = "tnum"
                )
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = now.formatMinutes(),
                    color = palette.primary,
                    style = TextStyle(
                        fontSize = 68.sp,
                        fontWeight = FontWeight.Black,
                        lineHeight = 64.sp,
                        letterSpacing = (-2).sp,
                        fontFeatureSettings = "tnum"
                    )
                )
                if (showSeconds) {
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = now.formatSeconds(),
                        color = palette.secondary.copy(alpha = 0.85f),
                        style = TextStyle(
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }
            }
        }

        Text(
            text = now.formatShortDatePt(),
            color = if (isNightMode) palette.secondary else Color(0xFF98989F),
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun CalendarWidget(
    now: LocalDateTime,
    palette: AccentPalette,
    isNightMode: Boolean
) {
    val today = now.toLocalDate()
    val yearMonth = YearMonth.from(today)
    val firstDayOfWeekIndex = yearMonth.atDay(1).dayOfWeek.value % 7 // Sunday = 0
    val daysInMonth = yearMonth.lengthOfMonth()
    val weekdayLabels = listOf("D", "S", "T", "Q", "Q", "S", "S")
    val fg = if (isNightMode) palette.primary else Color(0xFFF5F5F7)
    val muted = if (isNightMode) palette.secondary.copy(alpha = 0.5f) else Color(0xFF8E8E93)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = now.formatMonthNamePt(),
                    color = palette.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp
                )
                Text(
                    text = now.formatWeekdayPt(),
                    color = muted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Text(
                text = today.dayOfMonth.toString(),
                color = fg,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        // Weekday headers
        Row(modifier = Modifier.fillMaxWidth()) {
            weekdayLabels.forEach { day ->
                Text(
                    text = day,
                    color = muted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5-6 weeks mini calendar grid
        val totalCells = firstDayOfWeekIndex + daysInMonth
        val rows = ((totalCells + 6) / 7).coerceAtMost(6)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (r in 0 until rows) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (c in 0 until 7) {
                        val dayNum = r * 7 + c - firstDayOfWeekIndex + 1
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            if (dayNum in 1..daysInMonth) {
                                val isToday = dayNum == today.dayOfMonth
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(if (isToday) palette.primary else Color.Transparent),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = dayNum.toString(),
                                        color = if (isToday) Color.Black else fg.copy(alpha = 0.88f),
                                        fontSize = 11.sp,
                                        fontWeight = if (isToday) FontWeight.ExtraBold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryWidget(
    sensors: DeviceSensorState,
    palette: AccentPalette,
    isNightMode: Boolean
) {
    val ringColor = when {
        isNightMode -> palette.primary
        sensors.isCharging -> Color(0xFF30D158)
        sensors.batteryLevel <= 20 -> Color(0xFFFF453A)
        else -> palette.primary
    }
    val fg = if (isNightMode) palette.primary else Color(0xFFF5F5F7)
    val muted = if (isNightMode) palette.secondary else Color(0xFF98989F)

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "ENERGIA",
                color = ringColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Text(
                text = sensors.chargeType.displayName,
                color = muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Box(
            modifier = Modifier
                .size(134.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 13.dp.toPx()
                val pad = strokeWidth / 2f
                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                drawArc(
                    color = ringColor.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * (sensors.batteryLevel / 100f),
                    useCenter = false,
                    topLeft = Offset(pad, pad),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (sensors.isCharging) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = "Carregando",
                        tint = ringColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = "${sensors.batteryLevel}%",
                    color = fg,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }

        Text(
            text = if (sensors.isCharging) "Carregando no modo StandBy" else "Conecte o carregador",
            color = muted,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FocusTimerWidget(
    tools: InteractiveToolsState,
    palette: AccentPalette,
    isNightMode: Boolean,
    onToggle: () -> Unit,
    onReset: () -> Unit,
    onAdjustMinutes: (Int) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val fg = if (isNightMode) palette.primary else Color(0xFFF5F5F7)
    val mins = tools.timerRemainingSeconds / 60
    val secs = tools.timerRemainingSeconds % 60
    val formatted = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}"
    val progress = if (tools.timerTotalSeconds > 0) {
        tools.timerRemainingSeconds.toFloat() / tools.timerTotalSeconds.toFloat()
    } else 0f

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TIMER FOCO",
                color = palette.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Text(
                text = if (tools.isTimerRunning) "EM ANDAMENTO" else "PAUSADO",
                color = palette.secondary.copy(alpha = 0.85f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = formatted,
                color = fg,
                style = TextStyle(
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp,
                    fontFeatureSettings = "tnum"
                )
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(palette.primary.copy(alpha = 0.18f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(palette.primary)
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniRoundAction(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAdjustMinutes(-5)
                },
                bg = palette.primary.copy(alpha = 0.15f),
                contentColor = palette.primary
            ) {
                Icon(Icons.Rounded.Remove, contentDescription = "-5 min", modifier = Modifier.size(18.dp))
            }

            MiniRoundAction(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle()
                },
                bg = palette.primary,
                contentColor = Color.Black,
                sizeDp = 46
            ) {
                Icon(
                    imageVector = if (tools.isTimerRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Iniciar/Pausar",
                    modifier = Modifier.size(24.dp)
                )
            }

            MiniRoundAction(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onAdjustMinutes(5)
                },
                bg = palette.primary.copy(alpha = 0.15f),
                contentColor = palette.primary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "+5 min", modifier = Modifier.size(18.dp))
            }

            MiniRoundAction(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onReset()
                },
                bg = Color.White.copy(alpha = 0.08f),
                contentColor = fg
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Resetar", modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun StopwatchWidget(
    tools: InteractiveToolsState,
    palette: AccentPalette,
    isNightMode: Boolean,
    onToggle: () -> Unit,
    onReset: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val fg = if (isNightMode) palette.primary else Color(0xFFF5F5F7)
    val totalTenths = tools.stopwatchMillis / 100L
    val tenths = totalTenths % 10
    val totalSeconds = totalTenths / 10
    val secs = totalSeconds % 60
    val mins = (totalSeconds / 60) % 60
    val formatted = "${mins.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}.$tenths"

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "CRONÔMETRO",
                color = palette.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp
            )
            Text(
                text = if (tools.isStopwatchRunning) "ATIVO" else "PRONTO",
                color = palette.secondary,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Text(
            text = formatted,
            color = fg,
            style = TextStyle(
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-1).sp,
                fontFeatureSettings = "tnum"
            )
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniRoundAction(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onToggle()
                },
                bg = palette.primary,
                contentColor = Color.Black,
                sizeDp = 46
            ) {
                Icon(
                    imageVector = if (tools.isStopwatchRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Iniciar/Pausar",
                    modifier = Modifier.size(24.dp)
                )
            }

            MiniRoundAction(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onReset()
                },
                bg = Color.White.copy(alpha = 0.08f),
                contentColor = fg,
                sizeDp = 40
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Zerar", modifier = Modifier.size(20.dp))
            }
        }
    }
}

@Composable
private fun MiniRoundAction(
    onClick: () -> Unit,
    bg: Color,
    contentColor: Color,
    sizeDp: Int = 36,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.material3.LocalContentColor.let {
            androidx.compose.runtime.CompositionLocalProvider(it provides contentColor) {
                content()
            }
        }
    }
}
