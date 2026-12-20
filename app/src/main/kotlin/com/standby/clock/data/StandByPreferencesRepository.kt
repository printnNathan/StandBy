package com.standby.clock.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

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
        val PHOTO_URIS = stringPreferencesKey("photo_uris_joined")
        val AMBIENT_WALLPAPER_INDEX = intPreferencesKey("ambient_wallpaper_index")
    }

    val preferencesFlow: Flow<StandByPreferences> = context.standByDataStore.data.map { prefs ->
        StandByPreferences(
            defaultMode = prefs[Keys.DEFAULT_MODE]
                ?.let { runCatching { StandByMode.valueOf(it) }.getOrNull() }
                ?: StandByMode.WIDGETS,
            clockStyle = prefs[Keys.CLOCK_STYLE]
                ?.let { runCatching { ClockStyle.valueOf(it) }.getOrNull() }
                ?: ClockStyle.FLOAT_BUBBLE,
            accentThemeId = prefs[Keys.ACCENT_THEME_ID] ?: "coral",
            use24HourFormat = prefs[Keys.USE_24_HOUR] ?: true,
            showSeconds = prefs[Keys.SHOW_SECONDS] ?: true,
            nightModeOption = prefs[Keys.NIGHT_MODE_OPTION]
                ?.let { runCatching { NightModeOption.valueOf(it) }.getOrNull() }
                ?: NightModeOption.AUTO,
            nightModeLuxThreshold = prefs[Keys.NIGHT_MODE_LUX] ?: 12f,
            redTintInNightMode = prefs[Keys.RED_TINT_NIGHT_MODE] ?: false,
            oledBurnInProtection = prefs[Keys.OLED_PROTECTION] ?: true,
            dimBrightnessInNightMode = prefs[Keys.DIM_IN_NIGHT_MODE] ?: true,
            autoLaunchOnLandscapeCharge = prefs[Keys.AUTO_LAUNCH_IN_APP] ?: true,
            backgroundAutoTriggerEnabled = prefs[Keys.BG_AUTO_TRIGGER] ?: true,
            onlyWhenLocked = prefs[Keys.ONLY_WHEN_LOCKED] ?: true,
            autoExitOnUnplugOrPortrait = prefs[Keys.AUTO_EXIT_UNPLUG] ?: true,
            requireProppedUpAngle = prefs[Keys.REQUIRE_PROPPED_UP] ?: false,
            photoUris = prefs[Keys.PHOTO_URIS]
                ?.split("\n")
                ?.filter { it.isNotBlank() }
                ?: emptyList(),
            ambientWallpaperIndex = prefs[Keys.AMBIENT_WALLPAPER_INDEX] ?: 0
        )
    }

    suspend fun setDefaultMode(mode: StandByMode) {
        context.standByDataStore.edit { it[Keys.DEFAULT_MODE] = mode.name }
    }

    suspend fun setClockStyle(style: ClockStyle) {
        context.standByDataStore.edit { it[Keys.CLOCK_STYLE] = style.name }
    }

    suspend fun setAccentTheme(themeId: String) {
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

    suspend fun setPhotoUris(uris: List<String>) {
        context.standByDataStore.edit { it[Keys.PHOTO_URIS] = uris.joinToString("\n") }
    }

    suspend fun setAmbientWallpaperIndex(index: Int) {
        context.standByDataStore.edit { it[Keys.AMBIENT_WALLPAPER_INDEX] = index }
    }
}
