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
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenLockLandscape
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.standby.clock.data.ClockStyle
import com.standby.clock.data.NightModeOption
import com.standby.clock.data.StandByMode
import com.standby.clock.data.StandByPalettes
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
    onLaunchStandBy: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onSetBackgroundAutoTrigger: (Boolean) -> Unit,
    onSetOnlyWhenLocked: (Boolean) -> Unit,
    onSetAutoExit: (Boolean) -> Unit,
    onSetRequireProppedUp: (Boolean) -> Unit,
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
    onSetAutoLaunchInApp: (Boolean) -> Unit,
    onPickPhotos: () -> Unit,
    onClearPhotos: () -> Unit
) {
    val prefs = uiState.preferences
    val sensors = uiState.sensors
    val effectivePalette = if (uiState.isNightModeActive) StandByPalettes.NightRed else prefs.accentPalette
    val accent = effectivePalette.primary
    val now by rememberCurrentDateTime(refreshMs = 1_000L)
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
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
                        fontSize = 14.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (autoReady) AppleGreen.copy(alpha = 0.18f)
                            else Color(0xFFFF9F0A).copy(alpha = 0.16f)
                        )
                        .border(
                            1.dp,
                            if (autoReady) AppleGreen.copy(alpha = 0.65f)
                            else Color(0xFFFF9F0A).copy(alpha = 0.65f),
                            CircleShape
                        )
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (autoReady) "Automático ON" else "Configurar",
                        color = if (autoReady) AppleGreen else Color(0xFFFF9F0A),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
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

        // Live Hardware Sensor Telemetry (Reverse Engineering Monitor)
        item {
            SectionTitle("Sensores em Tempo Real")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SensorStatusChip(
                    icon = Icons.Rounded.Bolt,
                    title = "Energia",
                    value = if (sensors.isCharging) sensors.chargeType.displayName else "Desconectado",
                    active = sensors.isCharging,
                    accent = AppleGreen,
                    modifier = Modifier.weight(1f)
                )
                SensorStatusChip(
                    icon = Icons.Rounded.ScreenRotation,
                    title = "Posição",
                    value = if (sensors.isStandByPosition) "Suporte ${sensors.tiltAngleDegrees}°"
                    else if (sensors.isLandscape) "Horizontal ${sensors.tiltAngleDegrees}°"
                    else "Vertical ${sensors.tiltAngleDegrees}°",
                    active = sensors.isLandscape && (!prefs.requireProppedUpAngle || sensors.isProppedUp),
                    accent = accent,
                    modifier = Modifier.weight(1f)
                )
                SensorStatusChip(
                    icon = Icons.Rounded.LightMode,
                    title = "Ambiente",
                    value = if (sensors.hasLightSensor) "${sensors.ambientLux.roundToInt()} lux" else "N/D",
                    active = uiState.isNightModeActive,
                    accent = StandByPalettes.NightRed.primary,
                    modifier = Modifier.weight(1f)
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

        // Photos Gallery
        item {
            SectionTitle("Modo Fotos")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(SurfaceCard)
                    .border(1.dp, HairlineBorder, RoundedCornerShape(24.dp))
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
                        else "Toque para adicionar mais fotos à galeria do StandBy.",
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
                    title = "Auto-abrir dentro do app ao girar",
                    subtitle = "Abre em tela cheia se virar o aparelho carregando nesta tela",
                    checked = prefs.autoLaunchOnLandscapeCharge,
                    accent = accent,
                    onCheckedChange = onSetAutoLaunchInApp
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
            onLaunchStandBy = {},
            onRequestOverlayPermission = {},
            onRequestNotificationPermission = {},
            onOpenBatterySettings = {},
            onOpenDreamSettings = {},
            onSetBackgroundAutoTrigger = {},
            onSetOnlyWhenLocked = {},
            onSetAutoExit = {},
            onSetRequireProppedUp = {},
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
            onSetAutoLaunchInApp = {},
            onPickPhotos = {},
            onClearPhotos = {}
        )
    }
}
