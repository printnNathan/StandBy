package com.standby.clock.data

import androidx.compose.ui.graphics.Color

enum class StandByMode(val displayName: String) {
    WIDGETS("Widgets"),
    PHOTOS("Fotos"),
    CLOCKS("Relógios")
}

enum class ClockStyle(val displayName: String, val subtitle: String) {
    FLOAT_BUBBLE("Float", "Números orgânicos suaves estilo iOS"),
    DIGITAL_BOLD("Digital", "Tipografia bold de alto contraste"),
    ANALOG_CLASSIC("Analógico", "Mostrador clássico de precisão"),
    FLIP_RETRO("Flip", "Cartões mecânicos retro animados"),
    SOLAR_GLOW("Solar", "Aura luminosa minimalista"),
    WORLD_ATLAS("World", "Mapa-múndi + fusos ao vivo (NY, LON, TYO)"),
    NEON_OUTLINE("Neon", "Números vazados com contorno luminoso"),
    CHRONO_RING("Chrono", "Anéis orbitais de segundos e minutos"),
    EDITORIAL_SERIF("Editorial", "Serifado clássico com data por extenso"),
    PIXEL_MATRIX("Matrix", "Display LED retrô de matriz 5×7")
}

enum class NightModeOption(val displayName: String) {
    AUTO("Automático (Luz)"),
    ALWAYS_ON("Sempre Ativo"),
    OFF("Desativado")
}

enum class WidgetType(val displayName: String) {
    ANALOG_CLOCK("Relógio Analógico"),
    DIGITAL_CLOCK("Relógio Digital"),
    NOW_PLAYING("Música ao Vivo"),
    WEATHER("Clima"),
    CALENDAR("Calendário"),
    BATTERY("Bateria"),
    FOCUS_TIMER("Timer Foco"),
    STOPWATCH("Cronômetro")
}

enum class ChargeType(val displayName: String) {
    NONE("Bateria"),
    AC("Carregador Cabo"),
    USB("USB"),
    WIRELESS("Sem Fio")
}

data class AccentPalette(
    val id: String,
    val label: String,
    val primary: Color,
    val secondary: Color,
    val surfaceTint: Color
)

object StandByPalettes {
    val NightRed = AccentPalette(
        id = "night_red",
        label = "Noturno",
        primary = Color(0xFFFF2B2B),
        secondary = Color(0xFFB51616),
        surfaceTint = Color(0xFF1A0505)
    )

    val all: List<AccentPalette> = listOf(
        AccentPalette(
            id = "coral",
            label = "Coral",
            primary = Color(0xFFFF6B35),
            secondary = Color(0xFFFF9F0A),
            surfaceTint = Color(0xFF1C1412)
        ),
        AccentPalette(
            id = "ocean",
            label = "Azul",
            primary = Color(0xFF0A84FF),
            secondary = Color(0xFF64D2FF),
            surfaceTint = Color(0xFF101720)
        ),
        AccentPalette(
            id = "mint",
            label = "Menta",
            primary = Color(0xFF30D158),
            secondary = Color(0xFF63E6BE),
            surfaceTint = Color(0xFF101C15)
        ),
        AccentPalette(
            id = "lavender",
            label = "Lavanda",
            primary = Color(0xFFBF5AF2),
            secondary = Color(0xFFE598FF),
            surfaceTint = Color(0xFF1A1221)
        ),
        AccentPalette(
            id = "amber",
            label = "Âmbar",
            primary = Color(0xFFFFD60A),
            secondary = Color(0xFFFF9F0A),
            surfaceTint = Color(0xFF1E1A0F)
        ),
        AccentPalette(
            id = "rose",
            label = "Rosa",
            primary = Color(0xFFFF375F),
            secondary = Color(0xFFFF82A9),
            surfaceTint = Color(0xFF1F1116)
        ),
        AccentPalette(
            id = "pure",
            label = "Branco",
            primary = Color(0xFFF5F5F7),
            secondary = Color(0xFFAEAEB2),
            surfaceTint = Color(0xFF161618)
        )
    )

    fun byId(id: String): AccentPalette = all.firstOrNull { it.id == id } ?: all.first()
}

data class PhotoFraming(
    val biasX: Float = 0f,
    val biasY: Float = 0f,
    val zoom: Float = 1f
)

enum class PhotoFramingPreset(
    val label: String,
    val biasX: Float,
    val biasY: Float,
    val minZoom: Float = 1f,
    val resetZoom: Boolean = false
) {
    TOP("Topo", biasX = 0f, biasY = -1f),
    CENTER("Centro", biasX = 0f, biasY = 0f, resetZoom = true),
    BOTTOM("Base", biasX = 0f, biasY = 1f),
    // On 16:9 landscape viewports, portrait/4:3 photos match width exactly at zoom=1f,
    // so horizontal framing needs a gentle zoom (>= 1.45x) to visibly pan left/right without black bars.
    LEFT("Esquerda", biasX = -1f, biasY = 0f, minZoom = 1.45f),
    RIGHT("Direita", biasX = 1f, biasY = 0f, minZoom = 1.45f);

    fun applyTo(current: PhotoFraming): PhotoFraming = PhotoFraming(
        biasX = biasX,
        biasY = biasY,
        zoom = if (resetZoom) 1f else current.zoom.coerceAtLeast(minZoom).coerceIn(1f, 2.5f)
    )

    companion object {
        fun match(framing: PhotoFraming): PhotoFramingPreset? = entries.firstOrNull { preset ->
            kotlin.math.abs(framing.biasX - preset.biasX) < 0.15f &&
                kotlin.math.abs(framing.biasY - preset.biasY) < 0.15f
        }
    }
}

data class StandByPreferences(
    val defaultMode: StandByMode = StandByMode.WIDGETS,
    val clockStyle: ClockStyle = ClockStyle.FLOAT_BUBBLE,
    val accentThemeId: String = "coral",
    val use24HourFormat: Boolean = true,
    val showSeconds: Boolean = true,
    val nightModeOption: NightModeOption = NightModeOption.AUTO,
    val nightModeLuxThreshold: Float = 12f,
    val redTintInNightMode: Boolean = false,
    val oledBurnInProtection: Boolean = true,
    val dimBrightnessInNightMode: Boolean = true,
    val backgroundAutoTriggerEnabled: Boolean = true,
    val onlyWhenLocked: Boolean = true,
    val autoExitOnUnplugOrPortrait: Boolean = true,
    val requireProppedUpAngle: Boolean = false,
    val liveAlertsEnabled: Boolean = true,
    val hideAlertContentWhenLocked: Boolean = true,
    val showPhotosWhenLocked: Boolean = false,
    val weatherCityName: String = "São Paulo",
    val weatherLat: Double = -23.5505,
    val weatherLon: Double = -46.6333,
    val photoUris: List<String> = emptyList(),
    val photoFraming: Map<String, PhotoFraming> = emptyMap(),
    val ambientWallpaperIndex: Int = 0,
    val leftWidgetOrder: List<WidgetType> = listOf(
        WidgetType.ANALOG_CLOCK,
        WidgetType.NOW_PLAYING,
        WidgetType.DIGITAL_CLOCK,
        WidgetType.FOCUS_TIMER
    ),
    val rightWidgetOrder: List<WidgetType> = listOf(
        WidgetType.CALENDAR,
        WidgetType.WEATHER,
        WidgetType.BATTERY,
        WidgetType.STOPWATCH
    )
) {
    val accentPalette: AccentPalette
        get() = StandByPalettes.byId(accentThemeId)
}

data class DeviceSensorState(
    val isCharging: Boolean = false,
    val chargeType: ChargeType = ChargeType.NONE,
    val batteryLevel: Int = 100,
    val isLandscape: Boolean = false,
    val isProppedUp: Boolean = false,
    val tiltAngleDegrees: Int = 0,
    val ambientLux: Float = 120f,
    val hasLightSensor: Boolean = true,
    val hasOrientationReading: Boolean = false
) {
    val isStandByPosition: Boolean
        get() = hasOrientationReading && isLandscape && isProppedUp

    val shouldTriggerStandBy: Boolean
        get() = isCharging && isStandByPosition
}
