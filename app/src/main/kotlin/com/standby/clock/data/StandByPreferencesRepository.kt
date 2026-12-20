package com.standby.clock.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.standByDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "standby_preferences"
)

class StandByPreferencesRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_MODE = stringPreferencesKey("default_mode")
        val CLOCK_STYLE = stringPreferencesKey("clock_style")
        val ACCENT_THEME_ID = stringPreferencesKey("accent_theme_id")
        val USE_24_HOUR = booleanPreferencesKey("use_24_hour")
        val SHOW_SECONDS = booleanPreferencesKey("show_seconds")
        val NIGHT_MODE_OPTION = stringPreferencesKey("night_mode_option")
        val NIGHT_MODE_LUX = floatPreferencesKey("night_mode_lux")
        val RED_TINT_NIGHT_MODE = booleanPreferencesKey("red_tint_night_mode")
        val OLED_PROTECTION = booleanPreferencesKey("oled_protection")
        val DIM_IN_NIGHT_MODE = booleanPreferencesKey("dim_in_night_mode")
        val AUTO_LAUNCH_IN_APP = booleanPreferencesKey("auto_launch_in_app")
        val BG_AUTO_TRIGGER = booleanPreferencesKey("bg_auto_trigger")
        val ONLY_WHEN_LOCKED = booleanPreferencesKey("only_when_locked")
        val AUTO_EXIT_UNPLUG = booleanPreferencesKey("auto_exit_unplug")
        val REQUIRE_PROPPED_UP = booleanPreferencesKey("require_propped_up")
        val LIVE_ALERTS_ENABLED = booleanPreferencesKey("live_alerts_enabled")
        val HIDE_ALERT_CONTENT_LOCKED = booleanPreferencesKey("hide_alert_content_locked")
        val SHOW_PHOTOS_WHEN_LOCKED = booleanPreferencesKey("show_photos_when_locked")
        val WEATHER_CITY = stringPreferencesKey("weather_city")
        val WEATHER_LAT = doublePreferencesKey("weather_lat")
        val WEATHER_LON = doublePreferencesKey("weather_lon")
        val LEFT_WIDGETS = stringPreferencesKey("left_widgets")
        val RIGHT_WIDGETS = stringPreferencesKey("right_widgets")
        val PHOTO_URIS = stringPreferencesKey("photo_uris_joined")
        val PHOTO_FRAMING = stringPreferencesKey("photo_framing_map")
        val AMBIENT_WALLPAPER_INDEX = intPreferencesKey("ambient_wallpaper_index")
    }

    val preferencesFlow: Flow<StandByPreferences> = context.standByDataStore.data.map { prefs ->
        val defaults = StandByPreferences()
        StandByPreferences(
            defaultMode = prefs[Keys.DEFAULT_MODE]
                ?.let { runCatching { StandByMode.valueOf(it) }.getOrNull() }
                ?: defaults.defaultMode,
            clockStyle = prefs[Keys.CLOCK_STYLE]
                ?.let { runCatching { ClockStyle.valueOf(it) }.getOrNull() }
                ?: defaults.clockStyle,
            accentThemeId = prefs[Keys.ACCENT_THEME_ID] ?: defaults.accentThemeId,
            use24HourFormat = prefs[Keys.USE_24_HOUR] ?: defaults.use24HourFormat,
            showSeconds = prefs[Keys.SHOW_SECONDS] ?: defaults.showSeconds,
            nightModeOption = prefs[Keys.NIGHT_MODE_OPTION]
                ?.let { runCatching { NightModeOption.valueOf(it) }.getOrNull() }
                ?: defaults.nightModeOption,
            nightModeLuxThreshold = prefs[Keys.NIGHT_MODE_LUX] ?: defaults.nightModeLuxThreshold,
            redTintInNightMode = prefs[Keys.RED_TINT_NIGHT_MODE] ?: defaults.redTintInNightMode,
            oledBurnInProtection = prefs[Keys.OLED_PROTECTION] ?: defaults.oledBurnInProtection,
            dimBrightnessInNightMode = prefs[Keys.DIM_IN_NIGHT_MODE] ?: defaults.dimBrightnessInNightMode,
            backgroundAutoTriggerEnabled = prefs[Keys.BG_AUTO_TRIGGER] ?: defaults.backgroundAutoTriggerEnabled,
            onlyWhenLocked = prefs[Keys.ONLY_WHEN_LOCKED] ?: defaults.onlyWhenLocked,
            autoExitOnUnplugOrPortrait = prefs[Keys.AUTO_EXIT_UNPLUG] ?: defaults.autoExitOnUnplugOrPortrait,
            requireProppedUpAngle = prefs[Keys.REQUIRE_PROPPED_UP] ?: defaults.requireProppedUpAngle,
            liveAlertsEnabled = prefs[Keys.LIVE_ALERTS_ENABLED] ?: defaults.liveAlertsEnabled,
            hideAlertContentWhenLocked = prefs[Keys.HIDE_ALERT_CONTENT_LOCKED] ?: defaults.hideAlertContentWhenLocked,
            showPhotosWhenLocked = prefs[Keys.SHOW_PHOTOS_WHEN_LOCKED] ?: defaults.showPhotosWhenLocked,
            weatherCityName = prefs[Keys.WEATHER_CITY] ?: defaults.weatherCityName,
            weatherLat = prefs[Keys.WEATHER_LAT] ?: defaults.weatherLat,
            weatherLon = prefs[Keys.WEATHER_LON] ?: defaults.weatherLon,
            leftWidgetOrder = parseWidgetList(prefs[Keys.LEFT_WIDGETS], defaults.leftWidgetOrder),
            rightWidgetOrder = parseWidgetList(prefs[Keys.RIGHT_WIDGETS], defaults.rightWidgetOrder),
            photoUris = prefs[Keys.PHOTO_URIS]
                ?.split("\n")
                ?.filter { it.isNotBlank() }
                ?: emptyList(),
            photoFraming = parsePhotoFramingMap(prefs[Keys.PHOTO_FRAMING]),
            ambientWallpaperIndex = prefs[Keys.AMBIENT_WALLPAPER_INDEX] ?: 0
        )
    }

    suspend fun setDefaultMode(mode: StandByMode) = withContext(NonCancellable) {
        context.standByDataStore.edit { it[Keys.DEFAULT_MODE] = mode.name }
    }

    suspend fun setClockStyle(style: ClockStyle) = withContext(NonCancellable) {
        context.standByDataStore.edit { it[Keys.CLOCK_STYLE] = style.name }
    }

    suspend fun setAccentTheme(themeId: String) = withContext(NonCancellable) {
        context.standByDataStore.edit { it[Keys.ACCENT_THEME_ID] = themeId }
    }

    suspend fun setUse24HourFormat(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.USE_24_HOUR] = enabled }
    }

    suspend fun setShowSeconds(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.SHOW_SECONDS] = enabled }
    }

    suspend fun setNightModeOption(option: NightModeOption) {
        context.standByDataStore.edit { it[Keys.NIGHT_MODE_OPTION] = option.name }
    }

    suspend fun setNightModeLuxThreshold(lux: Float) {
        context.standByDataStore.edit { it[Keys.NIGHT_MODE_LUX] = lux.coerceIn(1f, 60f) }
    }

    suspend fun setRedTintInNightMode(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.RED_TINT_NIGHT_MODE] = enabled }
    }

    suspend fun setOledBurnInProtection(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.OLED_PROTECTION] = enabled }
    }

    suspend fun setDimBrightnessInNightMode(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.DIM_IN_NIGHT_MODE] = enabled }
    }

    suspend fun setAutoLaunchOnLandscapeCharge(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.AUTO_LAUNCH_IN_APP] = enabled }
    }

    suspend fun setBackgroundAutoTriggerEnabled(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.BG_AUTO_TRIGGER] = enabled }
    }

    suspend fun setOnlyWhenLocked(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.ONLY_WHEN_LOCKED] = enabled }
    }

    suspend fun setAutoExitOnUnplugOrPortrait(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.AUTO_EXIT_UNPLUG] = enabled }
    }

    suspend fun setRequireProppedUpAngle(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.REQUIRE_PROPPED_UP] = enabled }
    }

    suspend fun setLiveAlertsEnabled(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.LIVE_ALERTS_ENABLED] = enabled }
    }

    suspend fun setHideAlertContentWhenLocked(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.HIDE_ALERT_CONTENT_LOCKED] = enabled }
    }

    suspend fun setShowPhotosWhenLocked(enabled: Boolean) {
        context.standByDataStore.edit { it[Keys.SHOW_PHOTOS_WHEN_LOCKED] = enabled }
    }

    suspend fun setWeatherLocation(cityName: String, lat: Double, lon: Double) {
        context.standByDataStore.edit {
            it[Keys.WEATHER_CITY] = cityName
            it[Keys.WEATHER_LAT] = lat
            it[Keys.WEATHER_LON] = lon
        }
    }

    suspend fun setLeftWidgetOrder(widgets: List<WidgetType>) {
        if (widgets.isEmpty()) return
        context.standByDataStore.edit { it[Keys.LEFT_WIDGETS] = widgets.joinToString(",") { w -> w.name } }
    }

    suspend fun setRightWidgetOrder(widgets: List<WidgetType>) {
        if (widgets.isEmpty()) return
        context.standByDataStore.edit { it[Keys.RIGHT_WIDGETS] = widgets.joinToString(",") { w -> w.name } }
    }

    suspend fun setPhotoUris(uris: List<String>) {
        context.standByDataStore.edit { it[Keys.PHOTO_URIS] = uris.joinToString("\n") }
    }

    suspend fun setPhotoFraming(uri: String, framing: PhotoFraming) {
        context.standByDataStore.edit { prefs ->
            val map = parsePhotoFramingMap(prefs[Keys.PHOTO_FRAMING]).toMutableMap()
            map[uri] = PhotoFraming(
                biasX = framing.biasX.coerceIn(-1f, 1f),
                biasY = framing.biasY.coerceIn(-1f, 1f),
                zoom = framing.zoom.coerceIn(1f, 2.5f)
            )
            prefs[Keys.PHOTO_FRAMING] = serializePhotoFramingMap(map)
        }
    }

    suspend fun removePhotoFraming(uri: String) {
        context.standByDataStore.edit { prefs ->
            val map = parsePhotoFramingMap(prefs[Keys.PHOTO_FRAMING]).toMutableMap()
            if (map.remove(uri) != null) {
                prefs[Keys.PHOTO_FRAMING] = serializePhotoFramingMap(map)
            }
        }
    }

    suspend fun prunePhotoFraming(validUris: Set<String>) {
        context.standByDataStore.edit { prefs ->
            val map = parsePhotoFramingMap(prefs[Keys.PHOTO_FRAMING])
            val filtered = map.filterKeys { it in validUris }
            if (filtered.size != map.size) {
                prefs[Keys.PHOTO_FRAMING] = serializePhotoFramingMap(filtered)
            }
        }
    }

    suspend fun clearPhotoFraming() {
        context.standByDataStore.edit { it.remove(Keys.PHOTO_FRAMING) }
    }

    suspend fun setAmbientWallpaperIndex(index: Int) = withContext(NonCancellable) {
        context.standByDataStore.edit { it[Keys.AMBIENT_WALLPAPER_INDEX] = index }
    }

    private fun parsePhotoFramingMap(raw: String?): Map<String, PhotoFraming> {
        if (raw.isNullOrBlank()) return emptyMap()
        val result = mutableMapOf<String, PhotoFraming>()
        raw.split("\n").forEach { line ->
            val parts = line.split("|")
            if (parts.size == 4) {
                val uri = parts[0]
                val bx = parts[1].toFloatOrNull() ?: 0f
                val by = parts[2].toFloatOrNull() ?: 0f
                val z = parts[3].toFloatOrNull() ?: 1f
                if (uri.isNotBlank()) {
                    result[uri] = PhotoFraming(
                        biasX = bx.coerceIn(-1f, 1f),
                        biasY = by.coerceIn(-1f, 1f),
                        zoom = z.coerceIn(1f, 2.5f)
                    )
                }
            }
        }
        return result
    }

    private fun serializePhotoFramingMap(map: Map<String, PhotoFraming>): String =
        map.entries.joinToString("\n") { (uri, f) ->
            "$uri|${f.biasX}|${f.biasY}|${f.zoom}"
        }

    private fun parseWidgetList(raw: String?, fallback: List<WidgetType>): List<WidgetType> {
        if (raw.isNullOrBlank()) return fallback
        val parsed = raw.split(",")
            .mapNotNull { token -> runCatching { WidgetType.valueOf(token.trim()) }.getOrNull() }
            .distinct()
        return parsed.ifEmpty { fallback }
    }
}
