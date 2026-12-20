package com.standby.clock.ui.standby

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.standby.clock.data.AccentPalette
import com.standby.clock.data.DeviceSensorState
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ---------------------------------------------------------------------------
// 6. WORLD ATLAS — iOS StandBy World Clock inspired dotted map + live zones
// ---------------------------------------------------------------------------

private val WorldMapRows = listOf(
    "000011111000000000111000000000000000",
    "001111111110000011111111111111000000",
    "001111111100000111111111111111110000",
    "000111111000000111111111111111100000",
    "000011110000001111110011111111000000",
    "000001110000001111111001111100000000",
    "000000111100000111110000110110000000",
    "000000011110000011110000000011000000",
    "000000011111000011100000000001111000",
    "000000001110000001100000000001111100",
    "000000001100000001000000000000111000",
    "000000001000000000000000000000000000"
)

@Composable
fun WorldAtlasClock(
    now: LocalDateTime,
    cityLabel: String,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean
) {
    val infinite = rememberInfiniteTransition(label = "world_pulse")
    val pulse by infinite.animateFloat(
        initialValue = 0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(
            animation = tween(2_200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "radar_pulse"
    )

    val fg = if (isNightMode) palette.primary else Color(0xFFF5F5F7)
    val dotBase = if (isNightMode) palette.secondary.copy(alpha = 0.28f) else Color(0xFF3A3A44)
    val nyTime = ZonedDateTime.now(ZoneId.of("America/New_York")).toLocalDateTime()
    val lonTime = ZonedDateTime.now(ZoneId.of("Europe/London")).toLocalDateTime()
    val tyoTime = ZonedDateTime.now(ZoneId.of("Asia/Tokyo")).toLocalDateTime()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 20.dp)
    ) {
        val mainFont = (minOf(maxWidth.value * 0.21f, maxHeight.value * 0.48f)).coerceIn(66f, 152f).sp

        // Dotted World Map Background
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 12.dp, bottom = 36.dp)
        ) {
            val rows = WorldMapRows.size
            val cols = WorldMapRows.first().length
            val stepX = size.width / cols
            val stepY = size.height / rows
            val dotR = minOf(stepX, stepY) * 0.26f

            for (r in 0 until rows) {
                val rowStr = WorldMapRows[r]
                for (c in 0 until cols) {
                    if (rowStr[c] == '1') {
                        val cx = (c + 0.5f) * stepX
                        val cy = (r + 0.5f) * stepY
                        drawCircle(color = dotBase, radius = dotR, center = Offset(cx, cy))
                    }
                }
            }

            // Highlighted radar beacons: Brazil / NY / London / Tokyo
            val beacons = listOf(
                Offset(0.28f * size.width, 0.72f * size.height) to true,  // Brazil (primary)
                Offset(0.22f * size.width, 0.34f * size.height) to false, // New York
                Offset(0.47f * size.width, 0.24f * size.height) to false, // London
                Offset(0.84f * size.width, 0.36f * size.height) to false  // Tokyo
            )
            beacons.forEach { (pt, isHome) ->
                if (isHome) {
                    drawCircle(
                        color = palette.primary.copy(alpha = 0.22f),
                        radius = dotR * 3.8f * pulse,
                        center = pt
                    )
                }
                drawCircle(
                    color = if (isHome) palette.primary else palette.secondary.copy(alpha = 0.75f),
                    radius = if (isHome) dotR * 1.9f else dotR * 1.3f,
                    center = pt
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar: Local city & date
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = cityLabel.uppercase(),
                    color = palette.primary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.8.sp
                )
                Text(
                    text = now.formatShortDatePt().uppercase(),
                    color = if (isNightMode) palette.secondary else Color.White.copy(alpha = 0.68f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.2.sp
                )
            }

            // Center oversized local time
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Start
            ) {
                Text(
                    text = "${now.formatHours(use24Hour)}:${now.formatMinutes()}",
                    color = fg,
                    style = TextStyle(
                        fontSize = mainFont,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-3).sp,
                        fontFeatureSettings = "tnum"
                    )
                )
                if (showSeconds) {
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = now.formatSeconds(),
                        color = palette.primary,
                        style = TextStyle(
                            fontSize = (mainFont.value * 0.28f).sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                }
            }

            // Bottom live World Timezones strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                WorldZoneChip("NOVA YORK", "${nyTime.formatHours(use24Hour)}:${nyTime.formatMinutes()}", palette, isNightMode, Modifier.weight(1f))
                WorldZoneChip("LONDRES", "${lonTime.formatHours(use24Hour)}:${lonTime.formatMinutes()}", palette, isNightMode, Modifier.weight(1f))
                WorldZoneChip("TÓQUIO", "${tyoTime.formatHours(use24Hour)}:${tyoTime.formatMinutes()}", palette, isNightMode, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun WorldZoneChip(
    city: String,
    time: String,
    palette: AccentPalette,
    isNightMode: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isNightMode) Color(0xCC140303) else Color(0xCC141418))
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = city,
            color = if (isNightMode) palette.secondary else Color(0xFF98989F),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
        Text(
            text = time,
            color = if (isNightMode) palette.primary else Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

// ---------------------------------------------------------------------------
// 7. NEON OUTLINE — Hollow architectural stroked numerals with ambient glow
// ---------------------------------------------------------------------------

@Composable
fun NeonOutlineClock(
    now: LocalDateTime,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean
) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        contentAlignment = Alignment.Center
    ) {
        val mainSp = (minOf(maxWidth.value * 0.27f, maxHeight.value * 0.68f)).coerceIn(88f, 210f).sp
        val timeText = "${now.formatHours(use24Hour)}:${now.formatMinutes()}"

        // Soft neon ambient backglow
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        palette.primary.copy(alpha = if (isNightMode) 0.14f else 0.20f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.maxDimension * 0.45f
                ),
                radius = size.maxDimension * 0.45f,
                center = center
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Outer diffuse halo stroke
                Text(
                    text = timeText,
                    style = TextStyle(
                        color = palette.primary.copy(alpha = 0.28f),
                        fontSize = mainSp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-4).sp,
                        fontFeatureSettings = "tnum",
                        drawStyle = Stroke(width = 14f, join = StrokeJoin.Round, cap = StrokeCap.Round)
                    )
                )
                // Crisp razor neon outline
                Text(
                    text = timeText,
                    style = TextStyle(
                        brush = Brush.linearGradient(listOf(palette.primary, palette.secondary)),
                        fontSize = mainSp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-4).sp,
                        fontFeatureSettings = "tnum",
                        drawStyle = Stroke(width = 4.5f, join = StrokeJoin.Round, cap = StrokeCap.Round)
                    )
                )
            }

            Spacer(Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = now.formatShortDatePt().uppercase(),
                    color = palette.secondary.copy(alpha = 0.85f),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 2.sp
                )
                if (showSeconds) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(1.dp, palette.primary.copy(alpha = 0.7f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "${now.formatSeconds()}s",
                            color = palette.primary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 8. CHRONO RING — Precision concentric orbital rings (Ultra / Chronometer)
// ---------------------------------------------------------------------------

@Composable
fun ChronoRingClock(
    now: LocalDateTime,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean,
    sensors: DeviceSensorState
) {
    val fg = if (isNightMode) palette.primary else Color(0xFFF5F5F7)
    val trackMuted = if (isNightMode) palette.secondary.copy(alpha = 0.16f) else Color(0xFF1F1F25)

    val smoothSeconds = now.second + now.nano / 1_000_000_000f
    val secondSweep = (smoothSeconds / 60f) * 360f
    val minuteSweep = ((now.minute + smoothSeconds / 60f) / 60f) * 360f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(1f),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val outerStroke = 10.dp.toPx()
                val innerStroke = 6.dp.toPx()
                val pad1 = outerStroke
                val pad2 = pad1 + 18.dp.toPx()

                // Outer 60-second track + sweeping arc
                drawArc(
                    color = trackMuted,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(pad1, pad1),
                    size = Size(size.width - pad1 * 2, size.height - pad1 * 2),
                    style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                )
                if (showSeconds) {
                    drawArc(
                        brush = Brush.sweepGradient(listOf(palette.secondary, palette.primary, palette.secondary)),
                        startAngle = -90f,
                        sweepAngle = secondSweep.coerceAtLeast(3f),
                        useCenter = false,
                        topLeft = Offset(pad1, pad1),
                        size = Size(size.width - pad1 * 2, size.height - pad1 * 2),
                        style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                    )
                }

                // Inner 60-minute ring
                drawArc(
                    color = trackMuted,
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(pad2, pad2),
                    size = Size(size.width - pad2 * 2, size.height - pad2 * 2),
                    style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                )
                drawArc(
                    color = palette.secondary.copy(alpha = 0.85f),
                    startAngle = -90f,
                    sweepAngle = minuteSweep.coerceAtLeast(3f),
                    useCenter = false,
                    topLeft = Offset(pad2, pad2),
                    size = Size(size.width - pad2 * 2, size.height - pad2 * 2),
                    style = Stroke(width = innerStroke, cap = StrokeCap.Round)
                )

                // 12 precision tick marks inside inner ring
                val radius = size.minDimension / 2f - pad2 - 14.dp.toPx()
                for (i in 0 until 12) {
                    val angle = (i * 30.0 - 90.0) * PI / 180.0
                    val start = Offset(
                        center.x + ((radius - 7.dp.toPx()) * cos(angle)).toFloat(),
                        center.y + ((radius - 7.dp.toPx()) * sin(angle)).toFloat()
                    )
                    val end = Offset(
                        center.x + (radius * cos(angle)).toFloat(),
                        center.y + (radius * sin(angle)).toFloat()
                    )
                    drawLine(
                        color = if (i % 3 == 0) palette.primary else trackMuted.copy(alpha = 0.8f),
                        start = start,
                        end = end,
                        strokeWidth = if (i % 3 == 0) 2.5.dp.toPx() else 1.5.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = now.formatWeekdayPt().take(3).uppercase() + " ${now.dayOfMonth}",
                    color = palette.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "${now.formatHours(use24Hour)}:${now.formatMinutes()}",
                    color = fg,
                    style = TextStyle(
                        fontSize = 64.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-2).sp,
                        fontFeatureSettings = "tnum"
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showSeconds) {
                        Text(
                            text = ":${now.formatSeconds()}",
                            color = palette.primary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }
                    if (sensors.isCharging) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = null,
                            tint = palette.primary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    Text(
                        text = "${sensors.batteryLevel}%",
                        color = if (isNightMode) palette.secondary else Color(0xFF98989F),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 9. EDITORIAL SERIF — High-contrast luxury magazine serif typography
// ---------------------------------------------------------------------------

@Composable
fun EditorialSerifClock(
    now: LocalDateTime,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean
) {
    val fg = if (isNightMode) palette.primary else Color(0xFFF6F4EF)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        val mainSp = (minOf(maxWidth.value * 0.25f, maxHeight.value * 0.62f)).coerceIn(82f, 196f).sp

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "${now.formatWeekdayPt()}, ${now.dayOfMonth} de ${now.formatMonthNamePt().lowercase().replaceFirstChar { it.uppercase() }}",
                color = palette.primary,
                fontFamily = FontFamily.Serif,
                fontStyle = FontStyle.Italic,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp
            )

            Spacer(Modifier.height(6.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = now.formatHours(use24Hour),
                    color = fg,
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontSize = mainSp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = (-3).sp,
                        fontFeatureSettings = "tnum"
                    )
                )
                // Delicate accent dot divider instead of standard colon
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(palette.primary)
                    )
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(palette.primary.copy(alpha = 0.55f))
                    )
                }
                Text(
                    text = now.formatMinutes(),
                    color = fg,
                    style = TextStyle(
                        fontFamily = FontFamily.Serif,
                        fontStyle = FontStyle.Italic,
                        fontSize = mainSp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = (-3).sp,
                        fontFeatureSettings = "tnum"
                    )
                )
            }

            Spacer(Modifier.height(10.dp))

            // Hairline luxury divider
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.32f)
                    .height(1.dp)
                    .background(palette.primary.copy(alpha = 0.45f))
            )

            if (showSeconds || !use24Hour) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = buildString {
                        if (showSeconds) append(now.formatSeconds())
                        if (showSeconds && !use24Hour) append("  •  ")
                        if (!use24Hour) append(now.formatAmPm())
                    },
                    color = if (isNightMode) palette.secondary else Color(0xFFA6A39B),
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                    letterSpacing = 2.4.sp
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 10. PIXEL MATRIX — Retro OLED 5×7 LED Dot Matrix (Nothing / Braun aesthetic)
// ---------------------------------------------------------------------------

private val DotMatrixGlyphs: Map<Char, List<String>> = mapOf(
    '0' to listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
    '1' to listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
    '2' to listOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
    '3' to listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
    '4' to listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
    '5' to listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
    '6' to listOf("01110", "10000", "11110", "10001", "10001", "10001", "01110"),
    '7' to listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
    '8' to listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
    '9' to listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
    ':' to listOf("00", "01", "01", "00", "01", "01", "00")
)

@Composable
fun PixelMatrixClock(
    now: LocalDateTime,
    palette: AccentPalette,
    use24Hour: Boolean,
    showSeconds: Boolean,
    isNightMode: Boolean
) {
    val timeChars = "${now.formatHours(use24Hour)}:${now.formatMinutes()}".toList()
    val colonVisible = now.second % 2 == 0
    val litColor = if (isNightMode) palette.primary else palette.primary
    val unlitColor = if (isNightMode) palette.secondary.copy(alpha = 0.12f) else Color(0xFF1D1D22)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 36.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "DOT MATRIX // ${now.formatWeekdayPt().take(3).uppercase()} ${now.dayOfMonth}",
                color = if (isNightMode) palette.secondary else Color(0xFF7D7D85),
                fontFamily = FontFamily.Monospace,
                fontSize = 12.sp,
                letterSpacing = 1.6.sp
            )
            if (showSeconds) {
                Text(
                    text = "SEC ${now.formatSeconds()}",
                    color = palette.primary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 18.dp)
        ) {
            val glyphs = timeChars.map { ch ->
                if (ch == ':' && !colonVisible) List(7) { "00" }
                else DotMatrixGlyphs[ch] ?: List(7) { "00000" }
            }
            val gapCols = 1
            val totalCols = glyphs.sumOf { it.first().length } + gapCols * (glyphs.size - 1)
            val totalRows = 7

            val cellSize = minOf(size.width / totalCols, size.height / totalRows)
            val gridW = cellSize * totalCols
            val gridH = cellSize * totalRows
            val startX = (size.width - gridW) / 2f
            val startY = (size.height - gridH) / 2f
            val dotRadius = cellSize * 0.37f

            var colOffset = 0
            glyphs.forEach { glyph ->
                val gCols = glyph.first().length
                for (r in 0 until totalRows) {
                    val rowStr = glyph[r]
                    for (c in 0 until gCols) {
                        val isLit = rowStr[c] == '1'
                        val center = Offset(
                            x = startX + (colOffset + c + 0.5f) * cellSize,
                            y = startY + (r + 0.5f) * cellSize
                        )
                        if (isLit) {
                            // Subtle LED bloom
                            drawCircle(
                                color = litColor.copy(alpha = 0.22f),
                                radius = dotRadius * 1.45f,
                                center = center
                            )
                        }
                        drawCircle(
                            color = if (isLit) litColor else unlitColor,
                            radius = dotRadius,
                            center = center
                        )
                    }
                }
                colOffset += gCols + gapCols
            }
        }

        Text(
            text = if (use24Hour) "24H • OLED MATRIX" else "${now.formatAmPm()} • OLED MATRIX",
            color = if (isNightMode) palette.secondary else Color(0xFF66666E),
            fontFamily = FontFamily.Monospace,
            fontSize = 11.sp,
            letterSpacing = 2.sp
        )
    }
}
