package com.standby.clock.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.standby.clock.data.ClockStyle
import com.standby.clock.data.DeviceSensorState
import com.standby.clock.data.NightModeOption
import com.standby.clock.data.PhotoFraming
import com.standby.clock.data.StandByMode
import com.standby.clock.data.StandByPreferences
import com.standby.clock.data.StandByPreferencesRepository
import com.standby.clock.data.WeatherCityPreset
import com.standby.clock.data.WeatherRepository
import com.standby.clock.data.WeatherState
import com.standby.clock.data.WidgetType
import com.standby.clock.engine.LiveAlertItem
import com.standby.clock.engine.NowPlayingState
import com.standby.clock.engine.PhotoExifProcessor
import com.standby.clock.engine.StandByMediaAndAlertsHub
import com.standby.clock.engine.StandByMonitorService
import com.standby.clock.engine.StandBySensorMonitor
import com.standby.clock.engine.StandBySessionTracker
import com.standby.clock.engine.StandByToolsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class InteractiveToolsState(
    val timerTotalSeconds: Int = 25 * 60,
    val timerRemainingSeconds: Int = 25 * 60,
    val isTimerRunning: Boolean = false,
    val stopwatchMillis: Long = 0L,
    val isStopwatchRunning: Boolean = false
)

data class StandByUiState(
    val preferences: StandByPreferences = StandByPreferences(),
    val preferencesLoaded: Boolean = false,
    val sensors: DeviceSensorState = DeviceSensorState(),
    val tools: InteractiveToolsState = InteractiveToolsState(),
    val weather: WeatherState = WeatherState(),
    val nowPlaying: NowPlayingState = NowPlayingState(),
    val latestAlert: LiveAlertItem? = null,
    val isNotificationAccessConnected: Boolean = false,
    /** True when the environment is steadily dark (after debounce) and dimming should engage */
    val isDarkDimActive: Boolean = false,
    /** True only when dark/night mode AND the user explicitly enabled red color tint */
    val isNightModeActive: Boolean = false,
    val isMonitorRunning: Boolean = false
)

class StandByViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StandByPreferencesRepository(application)
    private val sensorMonitor = StandBySensorMonitor(application)
    private val weatherRepository = WeatherRepository()
    private val toolsEngine = StandByToolsStore.engine

    private val _weather = MutableStateFlow(WeatherState(isLoading = true))
    private val _lastStableDark = MutableStateFlow(false)
    private var activeToolsTickerJob: Job? = null

    private val loadedPrefsFlow: StateFlow<LoadedPrefs> =
        repository.preferencesFlow
            .map { LoadedPrefs(it, loaded = true) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = LoadedPrefs(StandByPreferences(), loaded = false)
            )

    private val sensorsFlow = sensorMonitor.observeDeviceState().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DeviceSensorState()
    )

    // PERF-02 fix: derive wantsDark purely from lux + hysteresis, deduplicate with
    // distinctUntilChanged() BEFORE transformLatest so normal sensor noise (4.0 <-> 4.5 lux)
    // or unrelated battery/orientation updates never reset the 2.5s debounce!
    @OptIn(ExperimentalCoroutinesApi::class)
    private val debouncedDarkFlow: StateFlow<Boolean> = combine(
        loadedPrefsFlow.map { Triple(it.prefs.nightModeOption, it.prefs.nightModeLuxThreshold, it.loaded) }.distinctUntilChanged(),
        sensorsFlow.map { it.hasLightSensor to it.ambientLux }.distinctUntilChanged()
    ) { (option, threshold, _), (hasLightSensor, ambientLux) ->
        when (option) {
            NightModeOption.ALWAYS_ON -> DarkIntent.IMMEDIATE_DARK
            NightModeOption.OFF -> DarkIntent.IMMEDIATE_BRIGHT
            NightModeOption.AUTO -> {
                if (!hasLightSensor) {
                    DarkIntent.IMMEDIATE_BRIGHT
                } else {
                    val currentlyDark = _lastStableDark.value
                    val wantsDark = if (currentlyDark) {
                        ambientLux < (threshold + 8f)
                    } else {
                        ambientLux <= threshold
                    }
                    if (wantsDark) DarkIntent.DEBOUNCE_DARK else DarkIntent.DEBOUNCE_BRIGHT
                }
            }
        }
    }.distinctUntilChanged().transformLatest { intent ->
        when (intent) {
            DarkIntent.IMMEDIATE_DARK -> {
                _lastStableDark.value = true
                emit(true)
            }
            DarkIntent.IMMEDIATE_BRIGHT -> {
                _lastStableDark.value = false
                emit(false)
            }
            DarkIntent.DEBOUNCE_DARK -> {
                if (!_lastStableDark.value) {
                    delay(2_500L)
                    _lastStableDark.value = true
                }
                emit(true)
            }
            DarkIntent.DEBOUNCE_BRIGHT -> {
                if (_lastStableDark.value) {
                    delay(1_400L)
                    _lastStableDark.value = false
                }
                emit(false)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = false
    )

    private val liveHubFlow = combine(
        StandByMediaAndAlertsHub.nowPlaying,
        StandByMediaAndAlertsHub.latestAlert,
        StandByMediaAndAlertsHub.isListenerConnected,
        StandBySessionTracker.isMonitorRunning
    ) { nowPlaying, alert, listenerConnected, monitorRunning ->
        LiveHubBundle(nowPlaying, alert, listenerConnected, monitorRunning)
    }

    val uiState: StateFlow<StandByUiState> = combine(
        loadedPrefsFlow,
        sensorsFlow,
        toolsEngine.state,
        _weather,
        debouncedDarkFlow,
        liveHubFlow
    ) { values ->
        val loaded = values[0] as LoadedPrefs
        val prefs = loaded.prefs
        val prefsLoaded = loaded.loaded
        val sensors = values[1] as DeviceSensorState
        val toolsState = values[2] as InteractiveToolsState
        val weatherState = values[3] as WeatherState
        val isDark = values[4] as Boolean
        val hub = values[5] as LiveHubBundle
        val redTintActive = isDark && prefs.redTintInNightMode
        StandByUiState(
            preferences = prefs,
            preferencesLoaded = prefsLoaded,
            sensors = sensors,
            tools = toolsState,
            weather = weatherState,
            nowPlaying = hub.nowPlaying,
            latestAlert = if (prefs.liveAlertsEnabled) hub.latestAlert else null,
            isNotificationAccessConnected = hub.listenerConnected,
            isDarkDimActive = isDark,
            isNightModeActive = redTintActive,
            isMonitorRunning = hub.monitorRunning
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StandByUiState(tools = toolsEngine.snapshot())
    )

    init {
        ensureToolsTickerIfNeeded()

        // SEC-11 fix: only call Open-Meteo when Weather widget is actually enabled in a Smart Stack,
        // matching PRIVACY_POLICY.md §2d. Wait for DataStore to load before issuing any network call.
        viewModelScope.launch {
            loadedPrefsFlow
                .map { loaded ->
                    val p = loaded.prefs
                    WeatherFetchConfig(
                        loaded = loaded.loaded,
                        weatherEnabled = isWeatherWidgetActive(p),
                        city = p.weatherCityName,
                        lat = p.weatherLat,
                        lon = p.weatherLon
                    )
                }
                .distinctUntilChanged()
                .collect { cfg ->
                    if (!cfg.loaded) return@collect
                    if (!cfg.weatherEnabled) {
                        _weather.update { it.copy(cityName = cfg.city, isLoading = false) }
                        return@collect
                    }
                    refreshWeatherNow(cfg.city, cfg.lat, cfg.lon)
                }
        }
        viewModelScope.launch {
            while (true) {
                delay(20 * 60 * 1_000L)
                val loaded = loadedPrefsFlow.value
                val p = loaded.prefs
                val uiVisible = StandBySessionTracker.isStandByVisible || StandBySessionTracker.isMainAppForeground
                if (loaded.loaded && isWeatherWidgetActive(p) && uiVisible) {
                    refreshWeatherNow(p.weatherCityName, p.weatherLat, p.weatherLon)
                }
            }
        }
    }

    private fun ensureToolsTickerIfNeeded() {
        if (!toolsEngine.hasActiveClock) {
            activeToolsTickerJob?.cancel()
            activeToolsTickerJob = null
            return
        }
        if (activeToolsTickerJob?.isActive == true) return
        activeToolsTickerJob = viewModelScope.launch {
            while (toolsEngine.hasActiveClock) {
                toolsEngine.refresh()
                val stepMs = if (toolsEngine.state.value.isStopwatchRunning) 100L else 500L
                delay(stepMs)
            }
            toolsEngine.refresh()
            activeToolsTickerJob = null
        }
    }

    private fun refreshWeatherNow(city: String, lat: Double, lon: Double) = viewModelScope.launch {
        _weather.update { it.copy(cityName = city, isLoading = true) }
        _weather.value = weatherRepository.fetchWeather(city, lat, lon)
    }

    fun selectWeatherCity(preset: WeatherCityPreset) = viewModelScope.launch {
        repository.setWeatherLocation(preset.name, preset.lat, preset.lon)
    }

    fun searchAndSetWeatherCity(query: String, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        val found = weatherRepository.searchCity(query)
        if (found != null) {
            repository.setWeatherLocation(found.name, found.lat, found.lon)
            onResult(true)
        } else {
            onResult(false)
        }
    }

    // --- Media & Live Alert controls ---

    fun toggleMediaPlayPause() = StandByMediaAndAlertsHub.togglePlayPause()
    fun skipMediaNext() = StandByMediaAndAlertsHub.skipNext()
    fun skipMediaPrevious() = StandByMediaAndAlertsHub.skipPrevious()
    fun dismissLiveAlert() = StandByMediaAndAlertsHub.dismissCurrentAlert()

    // --- Smart Stack Editor mutations ---

    fun toggleWidgetInStack(isLeftStack: Boolean, widget: WidgetType) = viewModelScope.launch {
        val currentPrefs = repository.preferencesFlow.first()
        val current = if (isLeftStack) currentPrefs.leftWidgetOrder else currentPrefs.rightWidgetOrder
        val updated = if (widget in current) {
            if (current.size <= 1) current else current - widget
        } else {
            current + widget
        }
        if (isLeftStack) repository.setLeftWidgetOrder(updated)
        else repository.setRightWidgetOrder(updated)
    }

    fun moveWidgetInStack(isLeftStack: Boolean, widget: WidgetType, moveUp: Boolean) = viewModelScope.launch {
        val currentPrefs = repository.preferencesFlow.first()
        val current = (if (isLeftStack) currentPrefs.leftWidgetOrder else currentPrefs.rightWidgetOrder).toMutableList()
        val index = current.indexOf(widget)
        if (index == -1) return@launch
        val target = if (moveUp) index - 1 else index + 1
        if (target !in current.indices) return@launch
        current.removeAt(index)
        current.add(target, widget)
        if (isLeftStack) repository.setLeftWidgetOrder(current)
        else repository.setRightWidgetOrder(current)
    }

    // --- Preference mutations ---

    fun setDefaultMode(mode: StandByMode) = viewModelScope.launch(Dispatchers.IO) {
        repository.setDefaultMode(mode)
    }

    fun setClockStyle(style: ClockStyle) = viewModelScope.launch(Dispatchers.IO) {
        repository.setClockStyle(style)
    }

    fun setAccentTheme(themeId: String) = viewModelScope.launch {
        repository.setAccentTheme(themeId)
    }

    fun setUse24HourFormat(enabled: Boolean) = viewModelScope.launch {
        repository.setUse24HourFormat(enabled)
    }

    fun setShowSeconds(enabled: Boolean) = viewModelScope.launch {
        repository.setShowSeconds(enabled)
    }

    fun setNightModeOption(option: NightModeOption) = viewModelScope.launch {
        repository.setNightModeOption(option)
    }

    fun setNightModeLuxThreshold(lux: Float) = viewModelScope.launch {
        repository.setNightModeLuxThreshold(lux)
    }

    fun setRedTintInNightMode(enabled: Boolean) = viewModelScope.launch {
        repository.setRedTintInNightMode(enabled)
    }

    fun setOledBurnInProtection(enabled: Boolean) = viewModelScope.launch {
        repository.setOledBurnInProtection(enabled)
    }

    fun setDimBrightnessInNightMode(enabled: Boolean) = viewModelScope.launch {
        repository.setDimBrightnessInNightMode(enabled)
    }

    fun setLiveAlertsEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setLiveAlertsEnabled(enabled)
    }

    fun setHideAlertContentWhenLocked(enabled: Boolean) = viewModelScope.launch {
        repository.setHideAlertContentWhenLocked(enabled)
    }

    fun setShowPhotosWhenLocked(enabled: Boolean) = viewModelScope.launch {
        repository.setShowPhotosWhenLocked(enabled)
    }

    fun setBackgroundAutoTriggerEnabled(enabled: Boolean, hasOverlayPermission: Boolean) = viewModelScope.launch {
        repository.setBackgroundAutoTriggerEnabled(enabled)
        val app = getApplication<Application>()
        if (enabled && hasOverlayPermission) {
            StandByMonitorService.start(app)
        } else {
            StandByMonitorService.stop(app)
        }
    }

    /**
     * BUG-08 fix: always read persisted DataStore preference via first() before starting
     * StandByMonitorService, never relying on the initial default uiState.value.
     */
    fun syncMonitorService(hasOverlayPermission: Boolean) = viewModelScope.launch {
        val prefs = repository.preferencesFlow.first()
        val app = getApplication<Application>()
        if (prefs.backgroundAutoTriggerEnabled && hasOverlayPermission) {
            StandByMonitorService.start(app)
        } else {
            StandByMonitorService.stop(app)
        }
    }

    fun setOnlyWhenLocked(enabled: Boolean) = viewModelScope.launch {
        repository.setOnlyWhenLocked(enabled)
    }

    fun setAutoExitOnUnplugOrPortrait(enabled: Boolean) = viewModelScope.launch {
        repository.setAutoExitOnUnplugOrPortrait(enabled)
    }

    fun setRequireProppedUpAngle(enabled: Boolean) = viewModelScope.launch {
        repository.setRequireProppedUpAngle(enabled)
    }

    fun setAmbientWallpaperIndex(index: Int) = viewModelScope.launch {
        repository.setAmbientWallpaperIndex(index)
    }

    fun savePickedPhotos(uris: List<Uri>, onCompleted: (() -> Unit)? = null) = viewModelScope.launch(Dispatchers.IO) {
        val app = getApplication<Application>()
        val resolver = app.contentResolver
        val photosDir = File(app.filesDir, "standby_photos").apply { mkdirs() }

        val savedPaths = uris.mapNotNull { uri ->
            PhotoExifProcessor.copyAndOptimizePhoto(resolver, uri, photosDir) ?: run {
                runCatching {
                    resolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
                uri.toString()
            }
        }

        if (savedPaths.isNotEmpty()) {
            val existing = repository.preferencesFlow.first().photoUris
            val combined = (existing + savedPaths).distinct()
            val merged = combined.takeLast(MAX_SAVED_PHOTOS)
            val discarded = combined.dropLast(merged.size)
            if (discarded.isNotEmpty()) {
                // BUG-11 fix: clean up orphaned files & URI grants trimmed past the 30-photo cap
                deleteLocalPhotoFilesAndGrants(discarded)
                repository.prunePhotoFraming(merged.toSet())
            }
            repository.setPhotoUris(merged)
        }
        if (onCompleted != null) {
            withContext(Dispatchers.Main) { onCompleted() }
        }
    }

    /**
     * BUG-11 fix: allows removing a single photo, deleting its private copy (if any),
     * releasing its persisted URI grant, and clearing its PhotoFraming entry.
     */
    fun removePhoto(uriString: String) = viewModelScope.launch(Dispatchers.IO) {
        val existing = repository.preferencesFlow.first().photoUris
        val updated = existing.filterNot { it == uriString }
        deleteLocalPhotoFilesAndGrants(listOf(uriString))
        repository.setPhotoUris(updated)
        repository.removePhotoFraming(uriString)
    }

    fun setPhotoFraming(uri: String, framing: PhotoFraming) = viewModelScope.launch {
        repository.setPhotoFraming(uri, framing)
    }

    /**
     * SEC-02 fix: deletes private copies AND releases all persisted ContentResolver URI grants.
     */
    fun clearPhotos() = viewModelScope.launch(Dispatchers.IO) {
        val app = getApplication<Application>()
        val resolver = app.contentResolver
        val existingUris = repository.preferencesFlow.first().photoUris

        val photosDir = File(app.filesDir, "standby_photos")
        photosDir.listFiles()?.forEach { runCatching { it.delete() } }

        // Release any persisted URI permissions granted to this app
        val toRelease = buildSet {
            existingUris.forEach { raw ->
                runCatching { raw.toUri() }.getOrNull()?.let { add(it) }
            }
            runCatching { resolver.persistedUriPermissions }.getOrNull()?.forEach { perm ->
                add(perm.uri)
            }
        }
        toRelease.forEach { uri ->
            runCatching {
                resolver.releasePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
        repository.setPhotoUris(emptyList())
        repository.clearPhotoFraming()
    }

    private suspend fun deleteLocalPhotoFilesAndGrants(uriStrings: List<String>) = withContext(Dispatchers.IO) {
        val app = getApplication<Application>()
        val resolver = app.contentResolver
        val photosDir = File(app.filesDir, "standby_photos").canonicalFile
        uriStrings.forEach { raw ->
            val parsed = runCatching { raw.toUri() }.getOrNull() ?: return@forEach
            if (parsed.scheme == "file") {
                val path = parsed.path
                if (!path.isNullOrBlank()) {
                    runCatching {
                        val file = File(path).canonicalFile
                        if (file.parentFile == photosDir && file.exists()) {
                            file.delete()
                        }
                    }
                }
            } else {
                runCatching {
                    resolver.releasePersistableUriPermission(
                        parsed,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }
        }
    }

    // --- Interactive Focus Timer & Stopwatch controls (backed by monotonic StandByToolsStore) ---

    fun toggleTimer() {
        toolsEngine.toggleTimer()
        ensureToolsTickerIfNeeded()
    }

    fun resetTimer() {
        toolsEngine.resetTimer()
        ensureToolsTickerIfNeeded()
    }

    fun adjustTimerMinutes(deltaMinutes: Int) {
        toolsEngine.adjustTimerMinutes(deltaMinutes)
        ensureToolsTickerIfNeeded()
    }

    fun toggleStopwatch() {
        toolsEngine.toggleStopwatch()
        ensureToolsTickerIfNeeded()
    }

    fun resetStopwatch() {
        toolsEngine.resetStopwatch()
        ensureToolsTickerIfNeeded()
    }

    private enum class DarkIntent {
        IMMEDIATE_DARK,
        IMMEDIATE_BRIGHT,
        DEBOUNCE_DARK,
        DEBOUNCE_BRIGHT
    }

    private data class LoadedPrefs(
        val prefs: StandByPreferences,
        val loaded: Boolean
    )

    private data class WeatherFetchConfig(
        val loaded: Boolean,
        val weatherEnabled: Boolean,
        val city: String,
        val lat: Double,
        val lon: Double
    )

    companion object {
        const val MAX_SAVED_PHOTOS = 30

        fun isWeatherWidgetActive(prefs: StandByPreferences): Boolean =
            WidgetType.WEATHER in prefs.leftWidgetOrder || WidgetType.WEATHER in prefs.rightWidgetOrder
    }

    private data class LiveHubBundle(
        val nowPlaying: NowPlayingState,
        val latestAlert: LiveAlertItem?,
        val listenerConnected: Boolean,
        val monitorRunning: Boolean
    )
}
