package com.standby.clock.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenLockLandscape
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.standby.clock.data.ClockStyle
import com.standby.clock.data.NightModeOption
import com.standby.clock.data.PhotoFraming
import com.standby.clock.data.PhotoFramingPreset
import com.standby.clock.data.StandByMode
import com.standby.clock.data.StandByPalettes
import com.standby.clock.data.WeatherCityPreset
import com.standby.clock.data.WeatherCityPresets
import com.standby.clock.data.WidgetType
import com.standby.clock.ui.StandByUiState
import com.standby.clock.ui.standby.formatHours
import com.standby.clock.ui.standby.formatMinutes
import com.standby.clock.ui.standby.formatShortDatePt
import com.standby.clock.ui.standby.rememberCurrentDateTime
import com.standby.clock.ui.theme.AppleGreen
import com.standby.clock.ui.theme.HairlineBorder
import com.standby.clock.ui.theme.OledBlack
import com.standby.clock.ui.theme.StandByTheme
import com.standby.clock.ui.theme.SurfaceCard
import com.standby.clock.ui.theme.TextPrimary
import com.standby.clock.ui.theme.TextSecondary
import kotlin.math.roundToInt

@Composable
fun SetupDashboardScreen(
    uiState: StandByUiState,
    hasOverlayPermission: Boolean,
    hasNotificationPermission: Boolean,
    hasNotificationAccess: Boolean,
    onLaunchStandBy: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onSetBackgroundAutoTrigger: (Boolean) -> Unit,
    onSetOnlyWhenLocked: (Boolean) -> Unit,
    onSetAutoExit: (Boolean) -> Unit,
    onSetRequireProppedUp: (Boolean) -> Unit,
    onSetLiveAlertsEnabled: (Boolean) -> Unit,
    onSetHideAlertContentWhenLocked: (Boolean) -> Unit,
    onSetShowPhotosWhenLocked: (Boolean) -> Unit,
    onSelectWeatherCity: (WeatherCityPreset) -> Unit,
    onSearchWeatherCity: (String, (Boolean) -> Unit) -> Unit,
    onToggleWidgetInStack: (Boolean, WidgetType) -> Unit,
    onMoveWidgetInStack: (Boolean, WidgetType, Boolean) -> Unit,
    onSelectMode: (StandByMode) -> Unit,
    onSelectClockStyle: (ClockStyle) -> Unit,
    onSelectAccent: (String) -> Unit,
    onSetNightModeOption: (NightModeOption) -> Unit,
    onSetNightModeLux: (Float) -> Unit,
    onSetRedTintInNightMode: (Boolean) -> Unit,
    onSet24Hour: (Boolean) -> Unit,
    onSetShowSeconds: (Boolean) -> Unit,
    onSetOledProtection: (Boolean) -> Unit,
    onSetDimNightMode: (Boolean) -> Unit,
    onSetPhotoFraming: (String, PhotoFraming) -> Unit,
    onPickPhotos: () -> Unit,
    onRemovePhoto: (String) -> Unit,
    onClearPhotos: () -> Unit
) {
    val prefs = uiState.preferences
    val effectivePalette = if (uiState.isNightModeActive) StandByPalettes.NightRed else prefs.accentPalette
    val accent = effectivePalette.primary
    val now by rememberCurrentDateTime()
    val haptic = LocalHapticFeedback.current
    val autoReady = hasOverlayPermission && prefs.backgroundAutoTriggerEnabled && uiState.isMonitorRunning

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "StandBy",
                        color = TextPrimary,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.8).sp
                    )
                    Text(
                        text = "Modo Em Espera automático para Android",
                        color = TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1
                    )
                }

                // Real interactive status toggle button (never wraps or stalls!)
                val statusColor = when {
                    autoReady -> AppleGreen
                    !hasOverlayPermission -> Color(0xFFFF9F0A)
                    else -> TextSecondary
                }
                val statusLabel = when {
                    autoReady -> "Auto ON"
                    !hasOverlayPermission -> "Ativar"
                    else -> "Auto OFF"
                }
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.16f))
                        .border(1.dp, statusColor.copy(alpha = 0.65f), CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (!hasOverlayPermission) {
                                onRequestOverlayPermission()
                            } else {
                                onSetBackgroundAutoTrigger(!prefs.backgroundAutoTriggerEnabled)
                            }
                        }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(statusColor)
                    )
                    Text(
                        text = statusLabel,
                        color = statusColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // Interactive Landscape Live Preview Card + Primary CTA
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(28.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 8.8f)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.Black)
                        .border(2.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                        .clickable(onClick = onLaunchStandBy)
                        .padding(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        accent.copy(alpha = 0.16f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.Center) {
                            Text(
                                text = now.formatShortDatePt().uppercase(),
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            )
                            Text(
                                text = "${now.formatHours(prefs.use24HourFormat)}:${now.formatMinutes()}",
                                color = if (uiState.isNightModeActive) accent else Color.White,
                                style = TextStyle(
                                    fontSize = 54.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-2).sp,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                            Text(
                                text = "${prefs.defaultMode.displayName}  •  ${prefs.clockStyle.displayName}",
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }

                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color(0xFF141417))
                                .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.isNightModeActive) Icons.Rounded.Bedtime else Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (uiState.isNightModeActive) "Noturno" else prefs.accentPalette.label,
                                color = TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Toque p/ abrir",
                                color = TextSecondary,
                                fontSize = 10.sp
                            )
                        }
                    }
                }

                Button(
                    onClick = onLaunchStandBy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color.Black
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Testar Modo StandBy Agora",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // ZERO-TOUCH IPHONE-STYLE LOCKSCREEN AUTO-ACTIVATION CARD
        item {
            SectionTitle("Ativação Automática (Igual ao iPhone)")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(
                        width = 1.dp,
                        color = if (autoReady) AppleGreen.copy(alpha = 0.45f) else accent.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                // Status Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (autoReady) AppleGreen.copy(alpha = 0.12f)
                            else accent.copy(alpha = 0.12f)
                        )
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (autoReady) Icons.Rounded.CheckCircle else Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = if (autoReady) AppleGreen else accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (autoReady) {
                            "Ativo! Bloqueie a tela, plugue o carregador e vire na horizontal."
                        } else {
                            "Permita \"Exibir sobre outros apps\" para abrir sozinho sobre a tela bloqueada."
                        },
                        color = TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 16.sp
                    )
                }

                // Step 1: Overlay Permission (Required for Android 10-16 background launch over lockscreen)
                ActionStepRow(
                    icon = Icons.Rounded.Layers,
                    title = "1. Exibir sobre outros apps",
                    subtitle = if (hasOverlayPermission) "Autorizado — pode abrir sobre a tela bloqueada"
                    else "Obrigatório para abrir sem desbloquear o celular",
                    done = hasOverlayPermission,
                    accent = accent,
                    onClick = onRequestOverlayPermission
                )

                if (!hasNotificationPermission) {
                    HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    ActionStepRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Notificação silenciosa do monitor",
                        subtitle = "Mantém o detector ativo no Android 13+ sem ser encerrado",
                        done = false,
                        accent = accent,
                        onClick = onRequestNotificationPermission
                    )
                }

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                // Master Toggle for background monitor
                ToggleSettingRow(
                    title = "Ativar StandBy automaticamente",
                    subtitle = "Dispara sozinho ao conectar carregador + virar na horizontal",
                    checked = prefs.backgroundAutoTriggerEnabled && hasOverlayPermission,
                    accent = AppleGreen,
                    onCheckedChange = onSetBackgroundAutoTrigger
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Apenas com tela bloqueada ou apagada",
                    subtitle = "Igual ao iPhone: evita abrir enquanto você vê vídeos ou joga",
                    checked = prefs.onlyWhenLocked,
                    accent = accent,
                    onCheckedChange = onSetOnlyWhenLocked
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Fechar ao tirar da tomada ou virar",
                    subtitle = "Sai do StandBy automaticamente ao desconectar ou pôr em pé",
                    checked = prefs.autoExitOnUnplugOrPortrait,
                    accent = accent,
                    onCheckedChange = onSetAutoExit
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Exigir celular apoiado em ângulo",
                    subtitle = "Se desligado, funciona também deitado plano na mesa/cama",
                    checked = prefs.requireProppedUpAngle,
                    accent = accent,
                    onCheckedChange = onSetRequireProppedUp
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                // Optional Samsung Battery Optimization tip
                ActionStepRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = "Dica Samsung: Bateria sem restrições",
                    subtitle = "Em Bateria → marque \"Não restrito\" para o One UI não suspender",
                    done = false,
                    accent = accent,
                    onClick = onOpenBatterySettings
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                // Native Screen Saver option too
                ActionStepRow(
                    icon = Icons.Rounded.ScreenLockLandscape,
                    title = "Protetor de Tela nativo (opcional)",
                    subtitle = "Também disponível como Protetor de Tela nas configurações do Android",
                    done = false,
                    accent = accent,
                    onClick = onOpenDreamSettings
                )
            }
        }

        // Personalization: Accent Color Palette
        item {
            SectionTitle("Paleta de Cores")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                StandByPalettes.all.forEach { palette ->
                    val selected = palette.id == prefs.accentThemeId
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.clickable { onSelectAccent(palette.id) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else HairlineBorder,
                                    shape = CircleShape
                                )
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(palette.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = palette.label,
                            color = if (selected) TextPrimary else TextSecondary,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        // Default Mode & Clock Style
        item {
            SectionTitle("Modo Inicial e Estilo de Relógio")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StandByMode.entries.forEach { mode ->
                        val selected = prefs.defaultMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) accent else Color.Transparent)
                                .clickable { onSelectMode(mode) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.displayName,
                                color = if (selected) Color.Black else TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ClockStyle.entries.forEach { style ->
                        val selected = prefs.clockStyle == style
                        Column(
                            modifier = Modifier
                                .width(138.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.16f)
                                    else Color.White.copy(alpha = 0.04f)
                                )
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else HairlineBorder,
                                    shape = RoundedCornerShape(18.dp)
                                )
                                .clickable { onSelectClockStyle(style) }
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = style.displayName,
                                color = if (selected) accent else TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = style.subtitle,
                                color = TextSecondary,
                                fontSize = 11.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }

        // Music & Live Alerts (NotificationListenerService)
        item {
            SectionTitle("Música ao Vivo e Alertas (Estilo iOS)")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
            ) {
                ActionStepRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Acesso a Música e Notificações",
                    subtitle = if (hasNotificationAccess) {
                        "Conectado! Spotify, YouTube Music e alertas ativos no StandBy."
                    } else {
                        "Ative \"StandBy Música e Alertas\" para controlar músicas e ver banners."
                    },
                    done = hasNotificationAccess,
                    accent = accent,
                    onClick = onOpenNotificationAccessSettings
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Alertas minimalistas no StandBy",
                    subtitle = "Mostra banners discretos por 6s ao receber notificações",
                    checked = prefs.liveAlertsEnabled,
                    accent = accent,
                    onCheckedChange = onSetLiveAlertsEnabled
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Privacidade na tela bloqueada",
                    subtitle = "Oculta o texto da mensagem enquanto o aparelho estiver travado",
                    checked = prefs.hideAlertContentWhenLocked,
                    accent = accent,
                    onCheckedChange = onSetHideAlertContentWhenLocked
                )
            }
        }

        // Live Weather City Picker (Open-Meteo — zero GPS permission!)
        item {
            var cityQuery by remember { mutableStateOf("") }
            var citySearchStatus by remember { mutableStateOf<String?>(null) }

            SectionTitle("Clima ao Vivo")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WbSunny,
                            contentDescription = null,
                            tint = Color(0xFFFFD60A),
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = uiState.weather.cityName,
                                color = TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = uiState.weather.conditionLabel,
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Text(
                        text = uiState.weather.temperatureC?.let { "$it°" } ?: "--°",
                        color = accent,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = cityQuery,
                        onValueChange = {
                            cityQuery = it
                            citySearchStatus = null
                        },
                        placeholder = { Text("Buscar cidade (ex.: Campinas)", color = TextSecondary, fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accent,
                            unfocusedBorderColor = HairlineBorder,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = accent
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent)
                            .clickable {
                                if (cityQuery.isNotBlank()) {
                                    citySearchStatus = "Buscando..."
                                    onSearchWeatherCity(cityQuery) { ok ->
                                        citySearchStatus = if (ok) {
                                            cityQuery = ""
                                            "Cidade atualizada!"
                                        } else {
                                            "Cidade não encontrada."
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = "Buscar", tint = Color.Black)
                    }
                }

                if (citySearchStatus != null) {
                    Text(
                        text = citySearchStatus!!,
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WeatherCityPresets.popular.forEach { preset ->
                        val selected = prefs.weatherCityName.startsWith(preset.name, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (selected) accent.copy(alpha = 0.2f) else Color.White.copy(alpha = 0.06f))
                                .border(1.dp, if (selected) accent else HairlineBorder, CircleShape)
                                .clickable { onSelectWeatherCity(preset) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = preset.name,
                                color = if (selected) accent else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // Smart Stack Editor (Left & Right stacks customizable & reorderable!)
        item {
            var editingLeft by remember { mutableStateOf(true) }
            val activeStack = if (editingLeft) prefs.leftWidgetOrder else prefs.rightWidgetOrder

            SectionTitle("Editor de Smart Stacks (Widgets)")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(true to "Pilha Esquerda (${prefs.leftWidgetOrder.size})", false to "Pilha Direita (${prefs.rightWidgetOrder.size})")
                        .forEach { (isLeft, label) ->
                            val selected = editingLeft == isLeft
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) accent else Color.Transparent)
                                    .clickable { editingLeft = isLeft }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) Color.Black else TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                }

                // Active widgets with Up/Down reorder buttons
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    activeStack.forEachIndexed { idx, widget ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.05f))
                                .border(1.dp, HairlineBorder, RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${idx + 1}. ${widget.displayName}",
                                color = TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (idx > 0) 0.1f else 0.03f))
                                    .clickable(enabled = idx > 0) {
                                        onMoveWidgetInStack(editingLeft, widget, true)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowUpward,
                                    contentDescription = "Subir",
                                    tint = if (idx > 0) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (idx < activeStack.lastIndex) 0.1f else 0.03f))
                                    .clickable(enabled = idx < activeStack.lastIndex) {
                                        onMoveWidgetInStack(editingLeft, widget, false)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.ArrowDownward,
                                    contentDescription = "Descer",
                                    tint = if (idx < activeStack.lastIndex) TextPrimary else TextSecondary.copy(alpha = 0.35f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Toggle pills for all 8 widgets
                Text(
                    text = "Toque para incluir ou remover widgets desta pilha:",
                    color = TextSecondary,
                    fontSize = 11.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetType.entries.forEach { widget ->
                        val active = widget in activeStack
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.05f))
                                .border(1.dp, if (active) accent else HairlineBorder, CircleShape)
                                .clickable { onToggleWidgetInStack(editingLeft, widget) }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = (if (active) "✓ " else "+ ") + widget.displayName,
                                color = if (active) accent else TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        // Photos Gallery + Quick Framing Position Picker
        item {
            var previewIndex by remember(prefs.photoUris) { mutableIntStateOf(0) }
            val safePreviewIdx = if (prefs.photoUris.isNotEmpty()) previewIndex.coerceIn(0, prefs.photoUris.lastIndex) else 0
            val activePreviewUri = prefs.photoUris.getOrNull(safePreviewIdx)
            val activeFraming = activePreviewUri?.let { prefs.photoFraming[it] } ?: PhotoFraming()

            SectionTitle("Modo Fotos e Enquadramento")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onPickPhotos)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (prefs.photoUris.isEmpty()) "Selecionar Fotos da Galeria"
                            else "${prefs.photoUris.size} foto(s) no StandBy",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (prefs.photoUris.isEmpty()) "Usa o seletor nativo do Android (sem permissões invasivas)."
                            else "Ajuste o foco abaixo ou arraste livremente no StandBy.",
                            color = TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                    if (prefs.photoUris.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.18f))
                                    .clickable(onClick = onPickPhotos)
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = "+ Fotos",
                                    color = accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .clickable(onClick = onClearPhotos),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Limpar fotos",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    } else {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = TextSecondary)
                    }
                }

                // Live 16:9 framing preview & quick position controls when photos exist
                if (activePreviewUri != null) {
                    HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Color.Black)
                                .border(1.dp, HairlineBorder, RoundedCornerShape(18.dp))
                                .clickable {
                                    if (prefs.photoUris.size > 1) {
                                        previewIndex = (safePreviewIdx + 1) % prefs.photoUris.size
                                    }
                                }
                        ) {
                            AsyncImage(
                                model = activePreviewUri,
                                contentDescription = "Prévia do enquadramento",
                                contentScale = ContentScale.Crop,
                                alignment = BiasAlignment(activeFraming.biasX, activeFraming.biasY),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = activeFraming.zoom
                                        scaleY = activeFraming.zoom
                                        translationX = -activeFraming.biasX * size.width * ((activeFraming.zoom - 1f) * 0.5f)
                                        translationY = -activeFraming.biasY * size.height * ((activeFraming.zoom - 1f) * 0.5f)
                                    }
                            )
                            Text(
                                text = "Foto ${safePreviewIdx + 1}/${prefs.photoUris.size}" +
                                    if (prefs.photoUris.size > 1) " • Toque p/ alternar" else "",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f))
                                    .clickable { onRemovePhoto(activePreviewUri) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remover esta foto",
                                    tint = Color(0xFFFF6961),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Remover",
                                    color = Color(0xFFFF6961),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        val activePreset = PhotoFramingPreset.match(activeFraming)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PhotoFramingPreset.entries.forEach { preset ->
                                val selected = activePreset == preset
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                        .border(1.dp, if (selected) accent else HairlineBorder, CircleShape)
                                        .clickable {
                                            onSetPhotoFraming(
                                                activePreviewUri,
                                                preset.applyTo(activeFraming)
                                            )
                                        }
                                        .padding(horizontal = 12.dp, vertical = 7.dp)
                                ) {
                                    Text(
                                        text = preset.label,
                                        color = if (selected) accent else TextSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Zoom:",
                                color = TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            listOf(1.0f to "1.0x", 1.45f to "1.45x", 1.8f to "1.8x", 2.2f to "2.2x").forEach { (zoomVal, label) ->
                                val selected = kotlin.math.abs(activeFraming.zoom - zoomVal) < 0.12f
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) accent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                        .border(1.dp, if (selected) accent else HairlineBorder, CircleShape)
                                        .clickable {
                                            onSetPhotoFraming(
                                                activePreviewUri,
                                                activeFraming.copy(zoom = zoomVal)
                                            )
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = label,
                                        color = if (selected) accent else TextSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Mostrar minhas fotos com tela bloqueada",
                    subtitle = "Por privacidade, desligado por padrão (exige desbloqueio no bloqueio seguro)",
                    checked = prefs.showPhotosWhenLocked,
                    accent = accent,
                    onCheckedChange = onSetShowPhotosWhenLocked
                )
            }
        }

        // Night Mode & OLED Protection
        item {
            SectionTitle("Modo Noturno e Tela OLED")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Escurecimento Noturno Automático",
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NightModeOption.entries.forEach { option ->
                            val selected = prefs.nightModeOption == option
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        if (selected) StandByPalettes.NightRed.primary.copy(alpha = 0.22f)
                                        else Color.White.copy(alpha = 0.05f)
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) StandByPalettes.NightRed.primary else HairlineBorder,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onSetNightModeOption(option) }
                                    .padding(vertical = 10.dp, horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = option.displayName,
                                    color = if (selected) Color(0xFFFF5E5E) else TextSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    if (prefs.nightModeOption == NightModeOption.AUTO) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sensibilidade do ambiente escuro",
                                    color = TextSecondary,
                                    fontSize = 12.sp
                                )
                                Text(
                                    text = "≤ ${prefs.nightModeLuxThreshold.roundToInt()} lux",
                                    color = StandByPalettes.NightRed.primary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = prefs.nightModeLuxThreshold,
                                onValueChange = onSetNightModeLux,
                                valueRange = 2f..50f,
                                colors = SliderDefaults.colors(
                                    thumbColor = StandByPalettes.NightRed.primary,
                                    activeTrackColor = StandByPalettes.NightRed.primary
                                )
                            )
                        }
                    }
                }

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Reduzir brilho suavemente no escuro",
                    subtitle = "Escurece gradualmente após 2,5s no escuro sem mudar sua cor",
                    checked = prefs.dimBrightnessInNightMode,
                    accent = accent,
                    onCheckedChange = onSetDimNightMode
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Mudar para vermelho no escuro (opcional)",
                    subtitle = "Se desligado, mantém sempre a cor que você escolheu",
                    checked = prefs.redTintInNightMode,
                    accent = StandByPalettes.NightRed.primary,
                    onCheckedChange = onSetRedTintInNightMode
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Proteção Anti Burn-in (OLED)",
                    subtitle = "Desloca os elementos suavemente a cada 45s",
                    checked = prefs.oledBurnInProtection,
                    accent = accent,
                    onCheckedChange = onSetOledProtection
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Formato 24 horas",
                    subtitle = "Alterna entre 24h e AM/PM",
                    checked = prefs.use24HourFormat,
                    accent = accent,
                    onCheckedChange = onSet24Hour
                )

                HorizontalDivider(color = HairlineBorder, modifier = Modifier.padding(horizontal = 16.dp))

                ToggleSettingRow(
                    title = "Exibir segundos",
                    subtitle = "Mostra ponteiro/contador de segundos ao vivo",
                    checked = prefs.showSeconds,
                    accent = accent,
                    onCheckedChange = onSetShowSeconds
                )
            }
        }

        item { Spacer(Modifier.height(12.dp)) }
    }
}

@Composable
private fun ActionStepRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    done: Boolean,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background((if (done) AppleGreen else accent).copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (done) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = if (done) AppleGreen else accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = TextSecondary
        )
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        color = TextSecondary,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.2.sp,
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
    )
}

@Composable
private fun SensorStatusChip(
    icon: ImageVector,
    title: String,
    value: String,
    active: Boolean,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (active) accent.copy(alpha = 0.14f) else SurfaceCard)
            .border(
                1.dp,
                if (active) accent.copy(alpha = 0.55f) else HairlineBorder,
                RoundedCornerShape(20.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) accent else TextSecondary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = title,
            color = TextSecondary,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            color = if (active) TextPrimary else TextSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun ToggleSettingRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 16.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.Black,
                checkedTrackColor = accent
            )
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF000000)
@Composable
private fun SetupDashboardPreview() {
    StandByTheme(darkTheme = true) {
        SetupDashboardScreen(
            uiState = StandByUiState(),
            hasOverlayPermission = false,
            hasNotificationPermission = true,
            hasNotificationAccess = false,
            onLaunchStandBy = {},
            onRequestOverlayPermission = {},
            onRequestNotificationPermission = {},
            onOpenNotificationAccessSettings = {},
            onOpenBatterySettings = {},
            onOpenDreamSettings = {},
            onSetBackgroundAutoTrigger = {},
            onSetOnlyWhenLocked = {},
            onSetAutoExit = {},
            onSetRequireProppedUp = {},
            onSetLiveAlertsEnabled = {},
            onSetHideAlertContentWhenLocked = {},
            onSetShowPhotosWhenLocked = {},
            onSelectWeatherCity = {},
            onSearchWeatherCity = { _, _ -> },
            onToggleWidgetInStack = { _, _ -> },
            onMoveWidgetInStack = { _, _, _ -> },
            onSelectMode = {},
            onSelectClockStyle = {},
            onSelectAccent = {},
            onSetNightModeOption = {},
            onSetNightModeLux = {},
            onSetRedTintInNightMode = {},
            onSet24Hour = {},
            onSetShowSeconds = {},
            onSetOledProtection = {},
            onSetDimNightMode = {},
            onSetPhotoFraming = { _, _ -> },
            onPickPhotos = {},
            onRemovePhoto = {},
            onClearPhotos = {}
        )
    }
}
