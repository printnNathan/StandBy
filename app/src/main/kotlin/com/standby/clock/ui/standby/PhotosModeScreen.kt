package com.standby.clock.ui.standby

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.standby.clock.data.PhotoFraming
import com.standby.clock.data.PhotoFramingPreset
import com.standby.clock.data.StandByPalettes
import com.standby.clock.data.StandByPreferences
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.util.Locale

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
    isPhotosProtectedByLock: Boolean = false,
    onSelectAmbientWallpaper: (Int) -> Unit,
    onSetPhotoFraming: (String, PhotoFraming) -> Unit,
    onFramingModeChanged: (Boolean) -> Unit,
    onRequestUnlock: ((() -> Unit) -> Unit)? = null,
    onPickPhotos: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = if (isNightMode) StandByPalettes.NightRed else preferences.accentPalette
    val hasCustomPhotos = preferences.photoUris.isNotEmpty()
    // SEC-01: never load private photoUris into AsyncImage when locked & secure unless user enabled it
    val showUserPhotos = hasCustomPhotos && !isPhotosProtectedByLock

    var currentPhotoIndex by remember(preferences.photoUris) { mutableIntStateOf(0) }
    var currentArtIndex by remember(preferences.ambientWallpaperIndex) {
        mutableIntStateOf(preferences.ambientWallpaperIndex.mod(BuiltInAmbientArts.size))
    }

    var isFramingMode by remember { mutableStateOf(false) }

    LaunchedEffect(isFramingMode) {
        onFramingModeChanged(isFramingMode)
    }

    // Exit framing mode cleanly if photos are cleared or locked
    LaunchedEffect(showUserPhotos) {
        if (!showUserPhotos && isFramingMode) {
            isFramingMode = false
        }
    }

    val safeIndex = if (showUserPhotos) currentPhotoIndex.coerceIn(0, preferences.photoUris.lastIndex) else 0
    val currentUri = if (showUserPhotos) preferences.photoUris[safeIndex] else null
    val savedFraming = currentUri?.let { preferences.photoFraming[it] } ?: PhotoFraming()

    var draftBiasX by remember(currentUri, savedFraming) { mutableFloatStateOf(savedFraming.biasX) }
    var draftBiasY by remember(currentUri, savedFraming) { mutableFloatStateOf(savedFraming.biasY) }
    var draftZoom by remember(currentUri, savedFraming) { mutableFloatStateOf(savedFraming.zoom) }

    // Auto-advance slideshow every 12 seconds (paused while user is adjusting photo framing!)
    LaunchedEffect(preferences.photoUris, isFramingMode, showUserPhotos) {
        if (showUserPhotos && preferences.photoUris.size > 1 && !isFramingMode) {
            while (true) {
                delay(12_000L)
                currentPhotoIndex = (currentPhotoIndex + 1) % preferences.photoUris.size
            }
        }
    }

    // Subtle Ken Burns breathing zoom (read inside draw/graphicsLayer — PERF-03)
    val infinite = rememberInfiniteTransition(label = "ken_burns")
    val kenBurnsScaleState = infinite.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(14_000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "photo_scale"
    )

    Box(modifier = modifier.fillMaxSize()) {
        if (showUserPhotos && currentUri != null) {
            val activeBiasX = if (isFramingMode) draftBiasX else savedFraming.biasX
            val activeBiasY = if (isFramingMode) draftBiasY else savedFraming.biasY
            val activeZoom = if (isFramingMode) draftZoom else savedFraming.zoom

            val gestureModifier = if (isFramingMode) {
                Modifier.pointerInput(currentUri) {
                    detectTransformGestures { _, pan, zoomChange, _ ->
                        val nextZoom = (draftZoom * zoomChange).coerceIn(1f, 2.5f)
                        draftZoom = nextZoom
                        val sensitivityX = 2.4f / size.width.coerceAtLeast(1)
                        val sensitivityY = 2.4f / size.height.coerceAtLeast(1)
                        draftBiasX = (draftBiasX - pan.x * sensitivityX).coerceIn(-1f, 1f)
                        draftBiasY = (draftBiasY - pan.y * sensitivityY).coerceIn(-1f, 1f)
                    }
                }
            } else {
                Modifier
            }

            Crossfade(
                targetState = currentUri,
                animationSpec = tween(700),
                label = "photo_crossfade",
                modifier = Modifier
                    .fillMaxSize()
                    .then(gestureModifier)
            ) { uriString ->
                val f = if (isFramingMode) {
                    PhotoFraming(activeBiasX, activeBiasY, activeZoom)
                } else {
                    preferences.photoFraming[uriString] ?: PhotoFraming()
                }
                AsyncImage(
                    model = uriString,
                    contentDescription = "Foto StandBy",
                    contentScale = ContentScale.Crop,
                    alignment = BiasAlignment(
                        horizontalBias = f.biasX,
                        verticalBias = f.biasY
                    ),
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val effectiveScale = activeZoom * if (isFramingMode) 1f else kenBurnsScaleState.value
                            scaleX = effectiveScale
                            scaleY = effectiveScale
                            translationX = -f.biasX * size.width * ((effectiveScale - 1f) * 0.5f)
                            translationY = -f.biasY * size.height * ((effectiveScale - 1f) * 0.5f)
                            alpha = if (isNightMode) 0.35f else 1f
                        }
                )
            }

            if (isNightMode) {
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
                scaleProvider = { kenBurnsScaleState.value }
            )
        }

        // Elegant readability vignette on top-right & bottom
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.42f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.56f)
                        )
                    )
                )
        )

        // Floating iOS-style minimalist clock in top-right corner (reads time locally — PERF-01)
        PhotosCornerClock(
            use24Hour = preferences.use24HourFormat,
            palette = palette,
            isNightMode = isNightMode,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 28.dp, end = 34.dp)
        )

        // Subtle Framing Guide Hint at Top-Left when Framing Mode is active
        AnimatedVisibility(
            visible = isFramingMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 24.dp, top = 26.dp)
        ) {
            Text(
                text = "Arraste a foto para posicionar • Pinça para zoom (${String.format(Locale.US, "%.1fx", draftZoom)})",
                color = Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xCC141418))
                    .border(1.dp, palette.primary.copy(alpha = 0.6f), CircleShape)
                    .padding(horizontal = 14.dp, vertical = 7.dp)
            )
        }

        // Interactive Framing Toolbar when Framing Mode is active
        AnimatedVisibility(
            visible = isFramingMode && currentUri != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xEB151519))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val draftFraming = PhotoFraming(draftBiasX, draftBiasY, draftZoom)
                val activePreset = PhotoFramingPreset.match(draftFraming)
                PhotoFramingPreset.entries.forEach { preset ->
                    FramingPresetPill(
                        label = preset.label,
                        selected = activePreset == preset,
                        accent = palette.primary
                    ) {
                        val updated = preset.applyTo(draftFraming)
                        draftBiasX = updated.biasX
                        draftBiasY = updated.biasY
                        draftZoom = updated.zoom
                    }
                }

                // Zoom - / +
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { draftZoom = (draftZoom - 0.2f).coerceIn(1f, 2.5f) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Remove, contentDescription = "Menos zoom", tint = Color.White, modifier = Modifier.size(18.dp))
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { draftZoom = (draftZoom + 0.2f).coerceIn(1f, 2.5f) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Mais zoom", tint = Color.White, modifier = Modifier.size(18.dp))
                }

                // Reset
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable {
                            draftBiasX = 0f
                            draftBiasY = 0f
                            draftZoom = 1f
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Resetar", tint = Color.White, modifier = Modifier.size(18.dp))
                }

                // Save button
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(palette.primary)
                        .clickable {
                            if (currentUri != null) {
                                onSetPhotoFraming(
                                    currentUri,
                                    PhotoFraming(draftBiasX, draftBiasY, draftZoom)
                                )
                            }
                            isFramingMode = false
                        }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = "Salvar", tint = Color.Black, modifier = Modifier.size(16.dp))
                    Text("Salvar", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Standard Bottom Controls (hidden while actively framing)
        AnimatedVisibility(
            visible = !isFramingMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 28.dp, bottom = 24.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (showUserPhotos) {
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
                            text = "Foto ${safeIndex + 1} / ${preferences.photoUris.size}  •  Próxima",
                            color = if (isNightMode) palette.primary else Color.White.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.52f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                            .clickable { isFramingMode = true }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CropFree,
                            contentDescription = "Posicionar foto",
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Posição",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                } else if (hasCustomPhotos && isPhotosProtectedByLock) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.56f))
                            .border(1.dp, palette.primary.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable { onRequestUnlock?.invoke {} }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Desbloquear fotos",
                            tint = palette.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Fotos protegidas • Desbloqueie para ver",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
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
                }

                if (onPickPhotos != null && !isPhotosProtectedByLock) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.primary.copy(alpha = 0.24f))
                            .clickable(onClick = onPickPhotos)
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = "Adicionar fotos",
                            tint = palette.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (hasCustomPhotos) "+ Fotos" else "Usar minhas fotos",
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
private fun FramingPresetPill(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
            .border(1.dp, if (selected) accent else Color.Transparent, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            color = if (selected) accent else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun PhotosCornerClock(
    use24Hour: Boolean,
    palette: com.standby.clock.data.AccentPalette,
    isNightMode: Boolean,
    modifier: Modifier = Modifier
) {
    val now by rememberSecondTickDateTime()
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End
    ) {
        Text(
            text = "${now.formatHours(use24Hour)}:${now.formatMinutes()}",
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
}

@Composable
private fun AmbientProceduralCanvas(
    art: AmbientArt,
    isNightMode: Boolean,
    scaleProvider: () -> Float
) {
    val start = if (isNightMode) Color(0xFF090000) else art.baseStart
    val end = if (isNightMode) Color(0xFF160202) else art.baseEnd
    val orb1 = if (isNightMode) Color(0xFF8C0D0D) else art.orbOne
    val orb2 = if (isNightMode) Color(0xFF550808) else art.orbTwo

    Canvas(modifier = Modifier.fillMaxSize()) {
        val scale = scaleProvider()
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
