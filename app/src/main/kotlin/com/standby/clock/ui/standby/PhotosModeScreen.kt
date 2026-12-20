package com.standby.clock.ui.standby

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.standby.clock.data.StandByPalettes
import com.standby.clock.data.StandByPreferences
import kotlinx.coroutines.delay
import java.time.LocalDateTime

private data class AmbientArt(
    val title: String,
    val baseStart: Color,
    val baseEnd: Color,
    val orbOne: Color,
    val orbTwo: Color
)

private val BuiltInAmbientArts = listOf(
    AmbientArt(
        title = "Aurora Noturna",
        baseStart = Color(0xFF060B1E),
        baseEnd = Color(0xFF0B1F2E),
        orbOne = Color(0xFF30D158),
        orbTwo = Color(0xFF0A84FF)
    ),
    AmbientArt(
        title = "Duna Solar",
        baseStart = Color(0xFF1F0E08),
        baseEnd = Color(0xFF100816),
        orbOne = Color(0xFFFF6B35),
        orbTwo = Color(0xFFFFD60A)
    ),
    AmbientArt(
        title = "Nebulosa Lavanda",
        baseStart = Color(0xFF12071F),
        baseEnd = Color(0xFF071124),
        orbOne = Color(0xFFBF5AF2),
        orbTwo = Color(0xFFFF375F)
    ),
    AmbientArt(
        title = "Oceano Profundo",
        baseStart = Color(0xFF031019),
        baseEnd = Color(0xFF091B29),
        orbOne = Color(0xFF64D2FF),
        orbTwo = Color(0xFF5E5CE6)
    )
)

@Composable
fun PhotosModeScreen(
    preferences: StandByPreferences,
    isNightMode: Boolean,
    now: LocalDateTime,
    onSelectAmbientWallpaper: (Int) -> Unit,
    onPickPhotos: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = if (isNightMode) StandByPalettes.NightRed else preferences.accentPalette
    val hasCustomPhotos = preferences.photoUris.isNotEmpty()

    var currentPhotoIndex by remember(preferences.photoUris) { mutableIntStateOf(0) }
    var currentArtIndex by remember(preferences.ambientWallpaperIndex) {
        mutableIntStateOf(preferences.ambientWallpaperIndex.mod(BuiltInAmbientArts.size))
    }

    // Auto-advance slideshow every 12 seconds when multiple photos are loaded
    LaunchedEffect(preferences.photoUris) {
        if (preferences.photoUris.size > 1) {
            while (true) {
                delay(12_000L)
                currentPhotoIndex = (currentPhotoIndex + 1) % preferences.photoUris.size
            }
        }
    }

    // Subtle Ken Burns breathing zoom
    val infinite = rememberInfiniteTransition(label = "ken_burns")
    val scale by infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(14_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "photo_scale"
    )

    Box(modifier = modifier.fillMaxSize()) {
        if (hasCustomPhotos) {
            val safeIndex = currentPhotoIndex.coerceIn(0, preferences.photoUris.lastIndex)
            Crossfade(
                targetState = preferences.photoUris[safeIndex],
                animationSpec = tween(900),
                label = "photo_crossfade"
            ) { uriString ->
                AsyncImage(
                    model = uriString,
                    contentDescription = "Foto StandBy",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = if (isNightMode) 0.35f else 1f
                        }
                )
            }
            if (isNightMode) {
                // Red monochrome veil in Night Mode
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xB8280000))
                )
            }
        } else {
            val art = BuiltInAmbientArts[currentArtIndex]
            AmbientProceduralCanvas(
                art = art,
                isNightMode = isNightMode,
                scale = scale
            )
        }

        // Elegant readability vignette on top-right & bottom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.45f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.52f)
                        )
                    )
                )
        )

        // Floating iOS-style minimalist clock in top-right corner
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 28.dp, end = 34.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = "${now.formatHours(preferences.use24HourFormat)}:${now.formatMinutes()}",
                color = if (isNightMode) palette.primary else Color.White,
                style = TextStyle(
                    fontSize = 68.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-2).sp,
                    fontFeatureSettings = "tnum"
                )
            )
            Text(
                text = now.formatShortDatePt(),
                color = if (isNightMode) palette.secondary else Color.White.copy(alpha = 0.85f),
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        // Bottom caption / switcher pill
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 28.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (hasCustomPhotos) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.48f))
                        .clickable {
                            currentPhotoIndex = (currentPhotoIndex + 1) % preferences.photoUris.size
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Foto ${currentPhotoIndex + 1} / ${preferences.photoUris.size}  •  Toque p/ trocar",
                        color = if (isNightMode) palette.primary else Color.White.copy(alpha = 0.85f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            } else {
                val art = BuiltInAmbientArts[currentArtIndex]
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .clickable {
                            val next = (currentArtIndex + 1) % BuiltInAmbientArts.size
                            currentArtIndex = next
                            onSelectAmbientWallpaper(next)
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "${art.title}  •  Trocar arte",
                        color = if (isNightMode) palette.primary else Color.White.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (onPickPhotos != null) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.primary.copy(alpha = 0.22f))
                            .clickable(onClick = onPickPhotos)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "Escolher Fotos",
                            tint = palette.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Usar minhas fotos",
                            color = palette.primary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AmbientProceduralCanvas(
    art: AmbientArt,
    isNightMode: Boolean,
    scale: Float
) {
    val start = if (isNightMode) Color(0xFF090000) else art.baseStart
    val end = if (isNightMode) Color(0xFF160202) else art.baseEnd
    val orb1 = if (isNightMode) Color(0xFF8C0D0D) else art.orbOne
    val orb2 = if (isNightMode) Color(0xFF550808) else art.orbTwo

    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(start, end),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(orb1.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(size.width * 0.25f, size.height * 0.35f),
                radius = size.maxDimension * 0.52f * scale
            ),
            radius = size.maxDimension * 0.52f * scale,
            center = Offset(size.width * 0.25f, size.height * 0.35f)
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(orb2.copy(alpha = 0.48f), Color.Transparent),
                center = Offset(size.width * 0.78f, size.height * 0.72f),
                radius = size.maxDimension * 0.48f * scale
            ),
            radius = size.maxDimension * 0.48f * scale,
            center = Offset(size.width * 0.78f, size.height * 0.72f)
        )
    }
}
