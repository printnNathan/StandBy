package com.standby.clock.ui.standby

import android.app.KeyguardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.standby.clock.data.ClockStyle
import com.standby.clock.data.NightModeOption
import com.standby.clock.data.PhotoFraming
import com.standby.clock.data.StandByMode
import com.standby.clock.data.StandByPalettes
import com.standby.clock.engine.StandByMediaAndAlertsHub
import com.standby.clock.ui.StandByUiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StandByExperienceScreen(
    uiState: StandByUiState,
    isExiting: Boolean = false,
    isDeviceLocked: Boolean = false,
    isDeviceSecure: Boolean = false,
    allowImmediatePortraitFallback: Boolean = false,
    onRequestUnlock: ((() -> Unit) -> Unit)? = null,
    onSelectClockStyle: (ClockStyle) -> Unit,
    onSelectAccent: (String) -> Unit,
    onSelectMode: (StandByMode) -> Unit,
    onSetNightModeOption: (NightModeOption) -> Unit,
    onSetRedTintInNightMode: (Boolean) -> Unit,
    onSet24Hour: (Boolean) -> Unit,
    onSetShowSeconds: (Boolean) -> Unit,
    onSetOledProtection: (Boolean) -> Unit,
    onSelectAmbientWallpaper: (Int) -> Unit,
    onSetPhotoFraming: (String, PhotoFraming) -> Unit = { _, _ -> },
    onToggleTimer: () -> Unit,
    onResetTimer: () -> Unit,
    onAdjustTimerMinutes: (Int) -> Unit,
    onToggleStopwatch: () -> Unit,
    onResetStopwatch: () -> Unit,
    onToggleMediaPlayPause: () -> Unit = {},
    onSkipMediaNext: () -> Unit = {},
    onSkipMediaPrevious: () -> Unit = {},
    onDismissLiveAlert: () -> Unit = {},
    onPickPhotos: (() -> Unit)?,
    onClearPhotos: (() -> Unit)? = null,
    onExit: () -> Unit
) {
    // BUG-04 fix: wait until DataStore preferences are loaded before mounting the pager
    // so initialPage always matches the user's saved defaultMode without flashing Widgets.
    if (!uiState.preferencesLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        )
        return
    }

    val prefs = uiState.preferences
    val isNightMode = uiState.isNightModeActive
    val effectivePalette = if (isNightMode) StandByPalettes.NightRed else prefs.accentPalette
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val isSecurelyLocked = isDeviceLocked && isDeviceSecure
    val isPhotosProtectedByLock = isSecurelyLocked && !prefs.showPhotosWhenLocked

    val modes = StandByMode.entries
    val initialPage = modes.indexOf(prefs.defaultMode).coerceAtLeast(0)
    val horizontalPagerState = rememberPagerState(initialPage = initialPage) { modes.size }
    val currentSavedMode by rememberUpdatedState(prefs.defaultMode)
    val currentOnSelectMode by rememberUpdatedState(onSelectMode)
    var isProgrammaticModeScroll by remember { mutableStateOf(false) }

    var showHud by remember { mutableStateOf(false) }
    var showCustomizeSheet by remember { mutableStateOf(false) }
    var isFramingPhoto by remember { mutableStateOf(false) }

    // COMP-01 / COMP-02: on phones wait 450ms for landscape rotation so portrait never flashes;
    // on Android 16 tablets / portrait DreamService, fall back cleanly to Portrait StandBy Clock
    // instead of staying black forever!
    var portraitFallbackSettled by remember { mutableStateOf(allowImmediatePortraitFallback) }
    LaunchedEffect(allowImmediatePortraitFallback) {
        if (!allowImmediatePortraitFallback) {
            delay(450L)
            portraitFallbackSettled = true
        }
    }

    // Sync external defaultMode changes (e.g. from Dashboard or reused StandByActivity via onNewIntent) -> Pager
    LaunchedEffect(prefs.defaultMode) {
        val target = modes.indexOf(prefs.defaultMode).coerceAtLeast(0)
        if (horizontalPagerState.currentPage != target && !horizontalPagerState.isScrollInProgress) {
            isProgrammaticModeScroll = true
            try {
                horizontalPagerState.scrollToPage(target)
            } finally {
                isProgrammaticModeScroll = false
            }
        }
    }

    // Persist chosen mode immediately as the user swipes horizontally between Widgets / Photos / Clocks
    // (remembering last viewed StandBy mode/clock works on lockscreen just like iOS StandBy)
    LaunchedEffect(horizontalPagerState) {
        snapshotFlow { horizontalPagerState.currentPage }
            .drop(1)
            .distinctUntilChanged()
            .collect { page ->
                if (isProgrammaticModeScroll) return@collect
                val selectedMode = modes[page]
                if (selectedMode != currentSavedMode) {
                    currentOnSelectMode(selectedMode)
                }
            }
    }

    // Auto-hide minimal floating HUD after 4 seconds
    LaunchedEffect(showHud, showCustomizeSheet) {
        if (showHud && !showCustomizeSheet) {
            delay(4_000L)
            showHud = false
        }
    }

    // Auto-dismiss live notification alert banner after 6 seconds
    LaunchedEffect(uiState.latestAlert?.id) {
        if (uiState.latestAlert != null) {
            delay(6_000L)
            onDismissLiveAlert()
        }
    }

    // OLED Burn-in Protection: gentle periodic pixel shift (every 45 seconds)
    var burnInStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(prefs.oledBurnInProtection) {
        if (prefs.oledBurnInProtection) {
            while (true) {
                delay(45_000L)
                burnInStep = (burnInStep + 1) % 12
            }
        } else {
            burnInStep = 0
        }
    }

    val targetOffsetX = if (prefs.oledBurnInProtection) (sin(burnInStep * 0.52) * 5.0).dp else 0.dp
    val targetOffsetY = if (prefs.oledBurnInProtection) (cos(burnInStep * 0.52) * 4.0).dp else 0.dp
    val burnInOffsetX by animateDpAsState(targetOffsetX, tween(1800), label = "oled_x")
    val burnInOffsetY by animateDpAsState(targetOffsetY, tween(1800), label = "oled_y")

    // SEC-04: gate customization / settings edits behind device unlock when keyguard is secure
    val requireUnlockThen: (() -> Unit) -> Unit = { action ->
        if (isSecurelyLocked) {
            onRequestUnlock?.invoke(action)
        } else {
            action()
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    if (isFramingPhoto) return@combinedClickable
                    if (showCustomizeSheet) {
                        showCustomizeSheet = false
                    } else {
                        showHud = !showHud
                    }
                },
                onLongClick = {
                    if (isFramingPhoto) return@combinedClickable
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    requireUnlockThen {
                        showCustomizeSheet = true
                        showHud = false
                    }
                }
            )
    ) {
        val isLandscapeReady = maxWidth > maxHeight
        val showPortraitFallback = !isLandscapeReady && portraitFallbackSettled
        val shouldShowContent = (isLandscapeReady || showPortraitFallback) && !isExiting

        val contentAlpha by animateFloatAsState(
            targetValue = if (shouldShowContent) 1f else 0f,
            animationSpec = tween(
                durationMillis = if (shouldShowContent) 340 else 320,
                easing = FastOutSlowInEasing
            ),
            label = "standby_alpha"
        )
        val contentScale by animateFloatAsState(
            targetValue = if (shouldShowContent) 1f else 0.91f,
            animationSpec = tween(
                durationMillis = if (shouldShowContent) 380 else 340,
                easing = FastOutSlowInEasing
            ),
            label = "standby_scale"
        )

        if (isLandscapeReady || showPortraitFallback || contentAlpha > 0.01f) {
            if (isLandscapeReady) {
                HorizontalPager(
                    state = horizontalPagerState,
                    userScrollEnabled = !isFramingPhoto,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = contentAlpha
                            scaleX = contentScale
                            scaleY = contentScale
                        }
                        .offset { IntOffset(burnInOffsetX.roundToPx(), burnInOffsetY.roundToPx()) }
                ) { page ->
                    when (modes[page]) {
                        StandByMode.WIDGETS -> WidgetsModeScreen(
                            preferences = prefs,
                            sensors = uiState.sensors,
                            tools = uiState.tools,
                            weather = uiState.weather,
                            nowPlaying = uiState.nowPlaying,
                            isNotificationAccessConnected = uiState.isNotificationAccessConnected,
                            isNightMode = isNightMode,
                            onToggleTimer = onToggleTimer,
                            onResetTimer = onResetTimer,
                            onAdjustTimerMinutes = onAdjustTimerMinutes,
                            onToggleStopwatch = onToggleStopwatch,
                            onResetStopwatch = onResetStopwatch,
                            onToggleMediaPlayPause = onToggleMediaPlayPause,
                            onSkipMediaNext = onSkipMediaNext,
                            onSkipMediaPrevious = onSkipMediaPrevious
                        )
                        StandByMode.PHOTOS -> PhotosModeScreen(
                            preferences = prefs,
                            isNightMode = isNightMode,
                            isPhotosProtectedByLock = isPhotosProtectedByLock,
                            onSelectAmbientWallpaper = onSelectAmbientWallpaper,
                            onSetPhotoFraming = onSetPhotoFraming,
                            onFramingModeChanged = { isFramingPhoto = it },
                            onRequestUnlock = onRequestUnlock,
                            onPickPhotos = onPickPhotos
                        )
                        StandByMode.CLOCKS -> ClocksModeScreen(
                            preferences = prefs,
                            sensors = uiState.sensors,
                            isNightMode = isNightMode,
                            onClockStyleChanged = onSelectClockStyle
                        )
                    }
                }
            } else if (showPortraitFallback) {
                PortraitFallbackClock(
                    uiState = uiState,
                    palette = effectivePalette,
                    isNightMode = isNightMode,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            alpha = contentAlpha
                            scaleX = contentScale
                            scaleY = contentScale
                        }
                        .offset { IntOffset(burnInOffsetX.roundToPx(), burnInOffsetY.roundToPx()) }
                )
            }
        }

        // iOS-style Minimal Live Notification Alert Banner (with SEC-08 Lockscreen Privacy Mode)
        val context = LocalContext.current
        val liveKm = remember(context) {
            context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        }
        val effectiveLockedForAlert = isDeviceLocked || (liveKm?.isKeyguardLocked == true)
        val resolvedAlert = StandByMediaAndAlertsHub.resolveDisplayAlert(
            alert = uiState.latestAlert,
            isDeviceLocked = effectiveLockedForAlert,
            hideAlertContentWhenLocked = prefs.hideAlertContentWhenLocked
        )
        AnimatedVisibility(
            visible = shouldShowContent && resolvedAlert != null && !showHud && !showCustomizeSheet,
            enter = fadeIn(tween(260)) + slideInVertically { -it },
            exit = fadeOut(tween(240)) + slideOutVertically { -it },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 18.dp, start = 40.dp, end = 40.dp)
        ) {
            if (resolvedAlert != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color(0xEB18181C))
                        .border(1.dp, effectivePalette.primary.copy(alpha = 0.42f), RoundedCornerShape(28.dp))
                        .clickable(onClick = onDismissLiveAlert)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(effectivePalette.primary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (resolvedAlert.isRedacted) Icons.Rounded.Lock else Icons.Rounded.Notifications,
                            contentDescription = null,
                            tint = effectivePalette.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = resolvedAlert.appName.uppercase(),
                            color = effectivePalette.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.2.sp,
                            maxLines = 1
                        )
                        Text(
                            text = resolvedAlert.title,
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (resolvedAlert.message.isNotBlank()) {
                            Text(
                                text = resolvedAlert.message,
                                color = Color.White.copy(alpha = 0.78f),
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Minimal translucent HUD revealed on tap (auto-hides)
        AnimatedVisibility(
            visible = showHud && !showCustomizeSheet,
            enter = fadeIn(tween(220)) + slideInVertically { -it / 2 },
            exit = fadeOut(tween(260)) + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xD9161619))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), CircleShape)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isLandscapeReady) {
                    modes.forEachIndexed { idx, mode ->
                        val selected = horizontalPagerState.currentPage == idx
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (selected) effectivePalette.primary.copy(alpha = 0.24f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    onSelectMode(mode)
                                    scope.launch {
                                        isProgrammaticModeScroll = true
                                        try {
                                            horizontalPagerState.animateScrollToPage(idx)
                                        } finally {
                                            isProgrammaticModeScroll = false
                                        }
                                    }
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = mode.displayName,
                                color = if (selected) effectivePalette.primary else Color.White.copy(alpha = 0.72f),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(Modifier.width(4.dp))
                }

                // Quick Night Mode toggle (requires unlock when securely locked — SEC-04)
                HudIconButton(
                    highlighted = isNightMode,
                    accent = effectivePalette.primary,
                    onClick = {
                        requireUnlockThen {
                            val next = when (prefs.nightModeOption) {
                                NightModeOption.ALWAYS_ON -> NightModeOption.OFF
                                NightModeOption.OFF -> NightModeOption.AUTO
                                NightModeOption.AUTO -> NightModeOption.ALWAYS_ON
                            }
                            onSetNightModeOption(next)
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bedtime,
                        contentDescription = "Modo Noturno",
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Customize button (requires unlock when securely locked — SEC-04)
                HudIconButton(
                    highlighted = false,
                    accent = effectivePalette.primary,
                    onClick = {
                        requireUnlockThen {
                            showHud = false
                            showCustomizeSheet = true
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (isSecurelyLocked) Icons.Rounded.Lock else Icons.Rounded.Tune,
                        contentDescription = "Personalizar",
                        modifier = Modifier.size(18.dp)
                    )
                }

                // Exit button
                HudIconButton(
                    highlighted = false,
                    accent = Color.White,
                    onClick = onExit
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Sair",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Long-press hint toast when HUD is open
        AnimatedVisibility(
            visible = showHud && !showCustomizeSheet,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Text(
                text = if (isSecurelyLocked) {
                    "Deslize ↔ para modos  •  Desbloqueie para personalizar"
                } else {
                    "Deslize ↔ para modos  •  Segure a tela para personalizar"
                },
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color(0xAA121214))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        // Glassmorphic In-StandBy Customization Panel (only when unlocked)
        AnimatedVisibility(
            visible = showCustomizeSheet && !isSecurelyLocked,
            enter = fadeIn(tween(220)) + slideInVertically { it / 2 },
            exit = fadeOut(tween(200)) + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            StandByCustomizationPanel(
                uiState = uiState,
                isDeviceLocked = isDeviceLocked,
                onSelectAccent = onSelectAccent,
                onSelectClockStyle = onSelectClockStyle,
                onSetNightModeOption = onSetNightModeOption,
                onSetRedTintInNightMode = onSetRedTintInNightMode,
                onSet24Hour = onSet24Hour,
                onSetShowSeconds = onSetShowSeconds,
                onSetOledProtection = onSetOledProtection,
                onPickPhotos = onPickPhotos,
                onClearPhotos = onClearPhotos,
                onClose = { showCustomizeSheet = false }
            )
        }
    }
}

/**
 * COMP-01 / COMP-02: clean vertical OLED clock shown when DreamService runs in portrait
 * or on Android 16 large screens (>= 600dp) that ignore locked landscape orientation.
 */
@Composable
private fun PortraitFallbackClock(
    uiState: StandByUiState,
    palette: com.standby.clock.data.AccentPalette,
    isNightMode: Boolean,
    modifier: Modifier = Modifier
) {
    val now by rememberSecondTickDateTime()
    val prefs = uiState.preferences
    val fg = if (isNightMode) palette.primary else Color(0xFFF5F5F7)

    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = now.formatShortDatePt().uppercase(),
            color = palette.primary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = now.formatHours(prefs.use24HourFormat),
            color = fg,
            style = TextStyle(
                fontSize = 136.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 128.sp,
                letterSpacing = (-4).sp,
                fontFeatureSettings = "tnum"
            )
        )
        Text(
            text = now.formatMinutes(),
            color = palette.primary,
            style = TextStyle(
                fontSize = 136.sp,
                fontWeight = FontWeight.Black,
                lineHeight = 128.sp,
                letterSpacing = (-4).sp,
                fontFeatureSettings = "tnum"
            )
        )
        Spacer(Modifier.height(20.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (prefs.showSeconds) {
                Text(
                    text = "${now.formatSeconds()}s",
                    color = palette.secondary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
            if (uiState.sensors.isCharging) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "${uiState.sensors.batteryLevel}%",
                    color = palette.primary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HudIconButton(
    highlighted: Boolean,
    accent: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (highlighted) accent.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.material3.LocalContentColor provides if (highlighted) accent else Color.White
        ) {
            content()
        }
    }
}

@Composable
private fun StandByCustomizationPanel(
    uiState: StandByUiState,
    isDeviceLocked: Boolean,
    onSelectAccent: (String) -> Unit,
    onSelectClockStyle: (ClockStyle) -> Unit,
    onSetNightModeOption: (NightModeOption) -> Unit,
    onSetRedTintInNightMode: (Boolean) -> Unit,
    onSet24Hour: (Boolean) -> Unit,
    onSetShowSeconds: (Boolean) -> Unit,
    onSetOledProtection: (Boolean) -> Unit,
    onPickPhotos: (() -> Unit)?,
    onClearPhotos: (() -> Unit)?,
    onClose: () -> Unit
) {
    val prefs = uiState.preferences
    val accent = if (uiState.isNightModeActive) StandByPalettes.NightRed.primary else prefs.accentPalette.primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xEB151518))
            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Personalizar StandBy",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.2f))
                    .clickable(onClick = onClose)
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Concluir",
                    color = accent,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Row 1: Color Swatches + Clock Styles
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StandByPalettes.all.forEach { palette ->
                val selected = palette.id == prefs.accentThemeId
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.2f),
                            shape = CircleShape
                        )
                        .padding(3.dp)
                        .clip(CircleShape)
                        .background(palette.primary)
                        .clickable { onSelectAccent(palette.id) }
                )
            }

            Spacer(Modifier.width(8.dp))

            ClockStyle.entries.forEach { style ->
                val selected = style == prefs.clockStyle
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (selected) accent else Color.White.copy(alpha = 0.08f))
                        .clickable { onSelectClockStyle(style) }
                        .padding(horizontal = 13.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = style.displayName,
                        color = if (selected) Color.Black else Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Row 2: Toggles & Night Mode
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NightModeOption.entries.forEach { option ->
                val selected = prefs.nightModeOption == option
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (selected) Color(0xFFFF2B2B).copy(alpha = 0.24f)
                            else Color.White.copy(alpha = 0.06f)
                        )
                        .border(
                            1.dp,
                            if (selected) Color(0xFFFF2B2B) else Color.Transparent,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable { onSetNightModeOption(option) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = "Noturno: ${option.displayName}",
                        color = if (selected) Color(0xFFFF5A5A) else Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            CompactToggleChip("Filtro vermelho", prefs.redTintInNightMode, accent, onSetRedTintInNightMode)
            CompactToggleChip("24h", prefs.use24HourFormat, accent, onSet24Hour)
            CompactToggleChip("Segundos", prefs.showSeconds, accent, onSetShowSeconds)
            CompactToggleChip("Anti Burn-in", prefs.oledBurnInProtection, accent, onSetOledProtection)

            if (onPickPhotos != null) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.18f))
                        .clickable(onClick = onPickPhotos)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                    Text("Adicionar Fotos", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            // SEC-09 fix: hide "Limpar Fotos" whenever the device is locked, and require explicit confirmation
            if (onClearPhotos != null && !isDeviceLocked && prefs.photoUris.isNotEmpty()) {
                var confirmingClear by remember { mutableStateOf(false) }
                LaunchedEffect(confirmingClear) {
                    if (confirmingClear) {
                        delay(4_000L)
                        confirmingClear = false
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (confirmingClear) Color(0xFFFF3B30).copy(alpha = 0.28f)
                            else Color.White.copy(alpha = 0.08f)
                        )
                        .border(
                            1.dp,
                            if (confirmingClear) Color(0xFFFF453A) else Color.Transparent,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            if (confirmingClear) {
                                confirmingClear = false
                                onClearPhotos()
                            } else {
                                confirmingClear = true
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (confirmingClear) "Confirmar limpar?" else "Limpar Fotos",
                        color = if (confirmingClear) Color(0xFFFF6961) else Color.White.copy(alpha = 0.78f),
                        fontSize = 12.sp,
                        fontWeight = if (confirmingClear) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactToggleChip(
    label: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .padding(start = 12.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(text = label, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = accent
            ),
            modifier = Modifier.height(28.dp)
        )
    }
}
