package com.standby.clock.ui.standby

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt
import com.standby.clock.data.AccentPalette
import com.standby.clock.data.ClockStyle
import com.standby.clock.data.DeviceSensorState
import com.standby.clock.data.StandByPalettes
import com.standby.clock.data.StandByPreferences
import java.time.LocalDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ClocksModeScreen(
    preferences: StandByPreferences,
    sensors: DeviceSensorState,
    isNightMode: Boolean,
    onClockStyleChanged: (ClockStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    val styles = ClockStyle.entries
    val initialIndex = styles.indexOf(preferences.clockStyle).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialIndex) { styles.size }
    val haptic = LocalHapticFeedback.current
    val currentSavedStyle by rememberUpdatedState(preferences.clockStyle)
    val currentOnStyleChanged by rememberUpdatedState(onClockStyleChanged)
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    // Sync external clock style changes (Dashboard / Customization Panel / reused Activity) -> Pager
    LaunchedEffect(preferences.clockStyle) {
        val target = styles.indexOf(preferences.clockStyle).coerceAtLeast(0)
        if (pagerState.currentPage != target && !pagerState.isScrollInProgress) {
            isProgrammaticScroll = true
            try {
                pagerState.animateScrollToPage(target)
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    // Persist user vertical swipe immediately as soon as currentPage changes (ignoring initial composition & programmatic scroll)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .drop(1)
            .distinctUntilChanged()
            .collect { page ->
                if (isProgrammaticScroll) return@collect
                val selectedStyle = styles[page]
                if (selectedStyle != currentSavedStyle) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    currentOnStyleChanged(selectedStyle)
                }
            }
    }

    val effectivePalette = if (isNightMode) StandByPalettes.NightRed else preferences.accentPalette

    Box(modifier = modifier.fillMaxSize()) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val style = styles[page]
            when (style) {
                ClockStyle.FLOAT_BUBBLE -> {
                    val now by rememberSecondTickDateTime()
                    FloatBubbleClock(
                        now = now,
                        palette = effectivePalette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode,
                        sensors = sensors
                    )
                }
                ClockStyle.DIGITAL_BOLD -> {
                    val now by rememberSecondTickDateTime()
                    DigitalBoldClock(
                        now = now,
                        palette = effectivePalette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode,
                        sensors = sensors
                    )
                }
                ClockStyle.ANALOG_CLASSIC -> {
                    val now by rememberSmoothClockDateTime(smooth = preferences.showSeconds)
                    AnalogStudioClock(
                        now = now,
                        palette = effectivePalette,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode
                    )
                }
                ClockStyle.FLIP_RETRO -> {
                    val now by rememberSecondTickDateTime()
                    FlipRetroClock(
                        now = now,
                        palette = effectivePalette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode
                    )
                }
                ClockStyle.SOLAR_GLOW -> {
                    val now by rememberSecondTickDateTime()
                    SolarGlowClock(
                        now = now,
                        palette = effectivePalette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode
                    )
                }
                ClockStyle.WORLD_ATLAS -> {
                    val now by rememberSecondTickDateTime()
                    WorldAtlasClock(
                        now = now,
                        cityLabel = preferences.weatherCityName,
                        palette = effectivePalette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode
                    )
                }
                ClockStyle.NEON_OUTLINE -> {
                    val now by rememberSecondTickDateTime()
                    NeonOutlineClock(
                        now = now,
                        palette = effectivePalette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode
                    )
                }
                ClockStyle.CHRONO_RING -> {
                    val now by rememberSmoothClockDateTime(smooth = preferences.showSeconds)
                    ChronoRingClock(
                        now = now,
                        palette = effectivePalette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode,
                        sensors = sensors
                    )
                }
                ClockStyle.EDITORIAL_SERIF -> {
                    val now by rememberSecondTickDateTime()
                    EditorialSerifClock(
                        now = now,
                        palette = effectivePalette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode
                    )
                }
                ClockStyle.PIXEL_MATRIX -> {
                    val now by rememberSecondTickDateTime()
                    PixelMatrixClock(
                        now = now,
                        palette = effectivePalette,
                        use24Hour = preferences.use24HourFormat,
                        showSeconds = preferences.showSeconds,
                        isNightMode = isNightMode
                    )
                }
            }
        }

        // Minimal vertical indicator dots on the right edge (just like iOS StandBy)
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            styles.forEachIndexed { idx, _ ->
                val selected = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = if (selected) 16.dp else 5.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) effectivePalette.primary.copy(alpha = 0.85f)
                            else Color.White.copy(alpha = if (isNightMode) 0.14f else 0.22f)
                        )
                )
            }
        }
    }
}

@Composable
private fun FloatBubbleClock(
    now: LocalDateTime,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean,
    sensors: DeviceSensorState
) {
    val infinite = rememberInfiniteTransition(label = "float_motion")
    val driftY by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "float_y"
    )

    val hours = now.formatHours(use24Hour)
    val minutes = now.formatMinutes()

    val numeralBrush = Brush.verticalGradient(
        colors = if (isNightMode) {
            listOf(Color(0xFFFF3B3B), Color(0xFFAD1414))
        } else {
            listOf(palette.primary, palette.secondary, palette.primary.copy(alpha = 0.85f))
        }
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        val fontSize = (minOf(maxWidth.value * 0.28f, maxHeight.value * 0.68f)).coerceIn(88f, 210f).sp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Subtle date + charging pill above
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = now.formatShortDatePt().uppercase(),
                    color = palette.primary.copy(alpha = 0.85f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.6.sp
                )
                if (sensors.isCharging) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${sensors.batteryLevel}%",
                            color = palette.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.offset { IntOffset(0, driftY.dp.roundToPx()) }
            ) {
                Text(
                    text = hours,
                    style = TextStyle(
                        brush = numeralBrush,
                        fontSize = fontSize,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = (-6).sp,
                        fontFeatureSettings = "tnum"
                    )
                )
                Text(
                    text = ":",
                    style = TextStyle(
                        color = palette.secondary.copy(alpha = if (now.second % 2 == 0) 0.9f else 0.35f),
                        fontSize = (fontSize.value * 0.85f).sp,
                        fontWeight = FontWeight.Black
                    ),
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Text(
                    text = minutes,
                    style = TextStyle(
                        brush = numeralBrush,
                        fontSize = fontSize,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.SansSerif,
                        letterSpacing = (-6).sp,
                        fontFeatureSettings = "tnum"
                    ),
                    modifier = Modifier.offset { IntOffset(0, (-driftY * 0.6f).dp.roundToPx()) }
                )
            }

            if (showSeconds || !use24Hour) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showSeconds) {
                        Text(
                            text = "${now.formatSeconds()}s",
                            color = palette.secondary.copy(alpha = 0.72f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    if (!use24Hour) {
                        Text(
                            text = now.formatAmPm(),
                            color = palette.primary.copy(alpha = 0.8f),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.2.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DigitalBoldClock(
    now: LocalDateTime,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean,
    sensors: DeviceSensorState
) {
    val primaryTextColor = if (isNightMode) palette.primary else Color(0xFFF7F7FA)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        val mainSize = (minOf(maxWidth.value * 0.25f, maxHeight.value * 0.62f)).coerceIn(82f, 196f).sp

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
                    text = now.formatWeekdayPt().uppercase(),
                    color = palette.primary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "${now.dayOfMonth} ${now.formatMonthNamePt().take(3)}  •  ${sensors.batteryLevel}%",
                    color = if (isNightMode) palette.secondary else Color(0xFF98989F),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp
                )
            }

            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${now.formatHours(use24Hour)}:${now.formatMinutes()}",
                    color = primaryTextColor,
                    style = TextStyle(
                        fontSize = mainSize,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-4).sp,
                        fontFeatureSettings = "tnum"
                    )
                )
                if (showSeconds) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = now.formatSeconds(),
                        color = palette.primary,
                        style = TextStyle(
                            fontSize = (mainSize.value * 0.30f).sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.padding(bottom = 22.dp)
                    )
                }
                if (!use24Hour) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = now.formatAmPm(),
                        color = palette.secondary,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 24.dp)
                    )
                }
            }

            // Minimal progress bar for current minute
            val minuteProgress = (now.second + now.nano / 1_000_000_000f) / 60f
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (isNightMode) 0.08f else 0.12f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(minuteProgress.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(palette.primary)
                )
            }
        }
    }
}

@Composable
fun AnalogStudioClock(
    now: LocalDateTime,
    palette: AccentPalette,
    showSeconds: Boolean,
    isNightMode: Boolean,
    modifier: Modifier = Modifier
) {
    val handPrimary = if (isNightMode) palette.primary else Color(0xFFF5F5F7)
    val tickMuted = if (isNightMode) palette.secondary.copy(alpha = 0.45f) else Color(0xFF5A5A60)
    val dialRing = if (isNightMode) palette.secondary.copy(alpha = 0.25f) else Color(0xFF1F1F23)

    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                // Subtle dial ring
                drawCircle(
                    color = dialRing,
                    radius = radius - 4.dp.toPx(),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )

                // 60 precision tick marks
                for (i in 0 until 60) {
                    val isHour = i % 5 == 0
                    val angleRad = (i * 6.0 - 90.0) * PI / 180.0
                    val outerR = radius - 10.dp.toPx()
                    val innerR = outerR - if (isHour) 16.dp.toPx() else 7.dp.toPx()
                    val start = Offset(
                        x = center.x + (innerR * cos(angleRad)).toFloat(),
                        y = center.y + (innerR * sin(angleRad)).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (outerR * cos(angleRad)).toFloat(),
                        y = center.y + (outerR * sin(angleRad)).toFloat()
                    )
                    drawLine(
                        color = if (isHour) handPrimary else tickMuted,
                        start = start,
                        end = end,
                        strokeWidth = if (isHour) 3.2.dp.toPx() else 1.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                val smoothSeconds = now.second + now.nano / 1_000_000_000f
                val smoothMinutes = now.minute + smoothSeconds / 60f
                val smoothHours = (now.hour % 12) + smoothMinutes / 60f

                // Hour hand
                val hourAngle = (smoothHours * 30.0 - 90.0) * PI / 180.0
                drawLine(
                    color = handPrimary,
                    start = center,
                    end = Offset(
                        center.x + (radius * 0.48f * cos(hourAngle)).toFloat(),
                        center.y + (radius * 0.48f * sin(hourAngle)).toFloat()
                    ),
                    strokeWidth = 7.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Minute hand
                val minAngle = (smoothMinutes * 6.0 - 90.0) * PI / 180.0
                drawLine(
                    color = handPrimary,
                    start = center,
                    end = Offset(
                        center.x + (radius * 0.72f * cos(minAngle)).toFloat(),
                        center.y + (radius * 0.72f * sin(minAngle)).toFloat()
                    ),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )

                // Sweeping accent second hand with counterweight
                if (showSeconds) {
                    val secAngle = (smoothSeconds * 6.0 - 90.0) * PI / 180.0
                    val tailStart = Offset(
                        center.x - (radius * 0.16f * cos(secAngle)).toFloat(),
                        center.y - (radius * 0.16f * sin(secAngle)).toFloat()
                    )
                    val tipEnd = Offset(
                        center.x + (radius * 0.80f * cos(secAngle)).toFloat(),
                        center.y + (radius * 0.80f * sin(secAngle)).toFloat()
                    )
                    drawLine(
                        color = palette.primary,
                        start = tailStart,
                        end = tipEnd,
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }

                // Center pin
                drawCircle(
                    color = palette.primary,
                    radius = 6.dp.toPx(),
                    center = center
                )
                drawCircle(
                    color = Color.Black,
                    radius = 2.5.dp.toPx(),
                    center = center
                )
            }

            // Minimal date complication at 3 o'clock position
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 46.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isNightMode) Color(0xFF1A0505) else Color(0xFF1C1C1F))
                    .border(1.dp, dialRing, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = now.dayOfMonth.toString(),
                    color = palette.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun FlipRetroClock(
    now: LocalDateTime,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean
) {
    val cardBgTop = if (isNightMode) Color(0xFF1A0606) else Color(0xFF19191C)
    val cardBgBottom = if (isNightMode) Color(0xFF110303) else Color(0xFF111114)
    val digitColor = if (isNightMode) palette.primary else Color(0xFFF5F5F7)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 34.dp, vertical = 26.dp),
        contentAlignment = Alignment.Center
    ) {
        val digitSp = (minOf(maxWidth.value * 0.19f, maxHeight.value * 0.48f)).coerceIn(68f, 152f).sp

        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FlipTile(
                value = now.formatHours(use24Hour),
                badgeTopLeft = if (!use24Hour) now.formatAmPm() else now.formatWeekdayPt().take(3).uppercase(),
                digitColor = digitColor,
                accentColor = palette.primary,
                topColor = cardBgTop,
                bottomColor = cardBgBottom,
                digitSizeSp = digitSp.value,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(0.86f)
            )
            FlipTile(
                value = now.formatMinutes(),
                badgeTopLeft = if (showSeconds) ":${now.formatSeconds()}" else "${now.dayOfMonth} ${now.formatMonthNamePt().take(3)}",
                digitColor = digitColor,
                accentColor = palette.primary,
                topColor = cardBgTop,
                bottomColor = cardBgBottom,
                digitSizeSp = digitSp.value,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(0.86f)
            )
        }
    }
}

@Composable
private fun FlipTile(
    value: String,
    badgeTopLeft: String,
    digitColor: Color,
    accentColor: Color,
    topColor: Color,
    bottomColor: Color,
    digitSizeSp: Float,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(30.dp))
            .background(Brush.verticalGradient(listOf(topColor, bottomColor)))
            .border(1.dp, Color.White.copy(alpha = 0.09f), RoundedCornerShape(30.dp)),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = value,
            transitionSpec = {
                (slideInVertically { -it / 4 } + fadeIn(tween(260))) togetherWith
                    (slideOutVertically { it / 4 } + fadeOut(tween(180)))
            },
            label = "flip_digit"
        ) { text ->
            Text(
                text = text,
                color = digitColor,
                style = TextStyle(
                    fontSize = digitSizeSp.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-3).sp,
                    fontFeatureSettings = "tnum"
                )
            )
        }

        // Physical split-flap horizontal hinge line
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.Black.copy(alpha = 0.85f))
        )

        // Subtle corner label
        Text(
            text = badgeTopLeft,
            color = accentColor.copy(alpha = 0.9f),
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.2.sp,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 20.dp, top = 16.dp)
        )
    }
}

@Composable
private fun SolarGlowClock(
    now: LocalDateTime,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean
) {
    val infinite = rememberInfiniteTransition(label = "solar_pulse")
    val glowScale by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(5200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_scale"
    )

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val fontSize = (minOf(maxWidth.value * 0.24f, maxHeight.value * 0.56f)).coerceIn(76f, 180f).sp

        // Ethereal radial solar halo
        Canvas(modifier = Modifier.fillMaxSize()) {
            val haloRadius = (size.minDimension * 0.62f) * glowScale
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = if (isNightMode) 0.22f else 0.34f),
                        palette.secondary.copy(alpha = if (isNightMode) 0.08f else 0.14f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = haloRadius
                ),
                radius = haloRadius,
                center = center
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${now.formatHours(use24Hour)}:${now.formatMinutes()}",
                color = if (isNightMode) palette.primary else Color.White,
                style = TextStyle(
                    fontSize = fontSize,
                    fontWeight = FontWeight.ExtraLight,
                    letterSpacing = 4.sp,
                    fontFeatureSettings = "tnum"
                )
            )
            Spacer(Modifier.height(4.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = now.formatShortDatePt(),
                    color = if (isNightMode) palette.secondary else Color.White.copy(alpha = 0.72f),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp
                )
                if (showSeconds) {
                    Text(
                        text = "•  ${now.formatSeconds()}",
                        color = palette.primary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = TextStyle(fontFeatureSettings = "tnum")
                    )
                }
            }
        }
    }
}
