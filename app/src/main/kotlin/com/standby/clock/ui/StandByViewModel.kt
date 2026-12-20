package com.standby.clock.ui

import android.app.Application
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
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
import com.standby.clock.engine.StandByMediaAndAlertsHub
import com.standby.clock.engine.StandByMonitorService
import com.standby.clock.engine.StandBySensorMonitor
import com.standby.clock.engine.StandBySessionTracker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
import java.io.FileOutputStream
import java.util.UUID

data class InteractiveToolsState(
    val timerTotalSeconds: Int = 25 * 60,
    val timerRemainingSeconds: Int = 25 * 60,
    val isTimerRunning: Boolean = false,
    val stopwatchMillis: Long = 0L,
    val isStopwatchRunning: Boolean = false
)

data class StandByUiState(
    val preferences: StandByPreferences = StandByPreferences(),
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

    private val _tools = MutableStateFlow(InteractiveToolsState())
    val tools: StateFlow<InteractiveToolsState> = _tools.asStateFlow()

    private val _weather = MutableStateFlow(WeatherState(isLoading = true))
    private val _lastStableDark = MutableStateFlow(false)

    private val prefsFlow = repository.preferencesFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StandByPreferences()
    )

    private val sensorsFlow = sensorMonitor.observeDeviceState().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DeviceSensorState()
    )

    // Debounced + hysteresis ambient light detector so brief hand shadows never cause abrupt flashing
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val debouncedDarkFlow: StateFlow<Boolean> = combine(prefsFlow, sensorsFlow) { prefs, sensors ->
        Triple(prefs.nightModeOption, prefs.nightModeLuxThreshold, sensors)
    }.distinctUntilChanged().transformLatest { (option, threshold, sensors) ->
        when (option) {
            NightModeOption.ALWAYS_ON -> emit(true)
            NightModeOption.OFF -> emit(false)
            NightModeOption.AUTO -> {
                if (!sensors.hasLightSensor) {
                    emit(false)
                } else {
                    val currentlyDark = _lastStableDark.value
                    val hysteresisExit = threshold + 8f
                    val wantsDark = if (currentlyDark) {
                        sensors.ambientLux < hysteresisExit
                    } else {
                        sensors.ambientLux <= threshold
                    }
                    if (wantsDark != currentlyDark) {
                        delay(if (wantsDark) 2_500L else 1_400L)
                        _lastStableDark.value = wantsDark
                        emit(wantsDark)
                    } else {
                        emit(currentlyDark)
                    }
                }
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
        prefsFlow,
        sensorsFlow,
        _tools,
        _weather,
        debouncedDarkFlow,
        liveHubFlow
    ) { values ->
        val prefs = values[0] as StandByPreferences
        val sensors = values[1] as DeviceSensorState
        val toolsState = values[2] as InteractiveToolsState
        val weatherState = values[3] as WeatherState
        val isDark = values[4] as Boolean
        val hub = values[5] as LiveHubBundle
        val redTintActive = isDark && prefs.redTintInNightMode
        StandByUiState(
            preferences = prefs,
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
        initialValue = StandByUiState()
    )

    init {
        // Focus timer ticker (1 second resolution)
        viewModelScope.launch {
            while (true) {
                delay(1_000L)
                _tools.update { state ->
                    if (state.isTimerRunning && state.timerRemainingSeconds > 0) {
                        val next = state.timerRemainingSeconds - 1
                        state.copy(
                            timerRemainingSeconds = next,
                            isTimerRunning = next > 0
                        )
                    } else {
                        state
                    }
                }
            }
        }

        // Stopwatch ticker (100ms resolution for smooth tenths)
        viewModelScope.launch {
            while (true) {
                delay(100L)
                _tools.update { state ->
                    if (state.isStopwatchRunning) {
                        state.copy(stopwatchMillis = state.stopwatchMillis + 100L)
                    } else {
                        state
                    }
                }
            }
        }

        // Live Weather fetcher: refreshes when city changes and periodically every 20 minutes
        viewModelScope.launch {
            prefsFlow
                .map { Triple(it.weatherCityName, it.weatherLat, it.weatherLon) }
                .distinctUntilChanged()
                .collect { (city, lat, lon) ->
                    refreshWeatherNow(city, lat, lon)
                }
        }
        viewModelScope.launch {
            while (true) {
                delay(20 * 60 * 1_000L)
                val p = prefsFlow.value
                refreshWeatherNow(p.weatherCityName, p.weatherLat, p.weatherLon)
            }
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
        val current = if (isLeftStack) prefsFlow.value.leftWidgetOrder else prefsFlow.value.rightWidgetOrder
        val updated = if (widget in current) {
            if (current.size <= 1) current else current - widget
        } else {
            current + widget
        }
        if (isLeftStack) repository.setLeftWidgetOrder(updated)
        else repository.setRightWidgetOrder(updated)
    }

    fun moveWidgetInStack(isLeftStack: Boolean, widget: WidgetType, moveUp: Boolean) = viewModelScope.launch {
        val current = (if (isLeftStack) prefsFlow.value.leftWidgetOrder else prefsFlow.value.rightWidgetOrder).toMutableList()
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

    fun setDefaultMode(mode: StandByMode) = viewModelScope.launch {
        repository.setDefaultMode(mode)
    }

    fun setClockStyle(style: ClockStyle) = viewModelScope.launch {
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

    fun setAutoLaunchOnLandscapeCharge(enabled: Boolean) = viewModelScope.launch {
        repository.setAutoLaunchOnLandscapeCharge(enabled)
    }

    fun setLiveAlertsEnabled(enabled: Boolean) = viewModelScope.launch {
        repository.setLiveAlertsEnabled(enabled)
    }

    fun setHideAlertContentWhenLocked(enabled: Boolean) = viewModelScope.launch {
        repository.setHideAlertContentWhenLocked(enabled)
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

    fun syncMonitorService(hasOverlayPermission: Boolean) {
        val app = getApplication<Application>()
        if (uiState.value.preferences.backgroundAutoTriggerEnabled && hasOverlayPermission) {
            StandByMonitorService.start(app)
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

    fun savePickedPhotos(uris: List<Uri>, onCompleted: (() -> Unit)? = null) = viewModelScope.launch {
        val savedPaths = withContext(Dispatchers.IO) {
            val app = getApplication<Application>()
            val resolver = app.contentResolver
            val photosDir = File(app.filesDir, "standby_photos").apply { mkdirs() }

            uris.mapNotNull { uri ->
                copyAndOptimizePhoto(resolver, uri, photosDir) ?: run {
                    runCatching {
                        resolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    uri.toString()
                }
            }
        }

        if (savedPaths.isNotEmpty()) {
            val existing = repository.preferencesFlow.first().photoUris
            val merged = (existing + savedPaths).distinct().takeLast(30)
            repository.setPhotoUris(merged)
        }
        onCompleted?.invoke()
    }

    fun setPhotoFraming(uri: String, framing: PhotoFraming) = viewModelScope.launch {
        repository.setPhotoFraming(uri, framing)
    }

    fun clearPhotos() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            val photosDir = File(getApplication<Application>().filesDir, "standby_photos")
            photosDir.listFiles()?.forEach { runCatching { it.delete() } }
        }
        repository.setPhotoUris(emptyList())
        repository.clearPhotoFraming()
    }

    private fun copyAndOptimizePhoto(
        resolver: android.content.ContentResolver,
        uri: Uri,
        targetDir: File
    ): String? = runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val maxDim = 1920
        var sampleSize = 1
        while (boundsOpts.outWidth / sampleSize > maxDim * 2 || boundsOpts.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val outFile = File(targetDir, "photo_${UUID.randomUUID()}.jpg")
        FileOutputStream(outFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        bitmap.recycle()
        Uri.fromFile(outFile).toString()
    }.getOrNull()

    // --- Interactive Focus Timer controls ---

    fun toggleTimer() {
        _tools.update { state ->
            if (state.timerRemainingSeconds <= 0) {
                state.copy(timerRemainingSeconds = state.timerTotalSeconds, isTimerRunning = true)
            } else {
                state.copy(isTimerRunning = !state.isTimerRunning)
            }
        }
    }

    fun resetTimer() {
        _tools.update { it.copy(timerRemainingSeconds = it.timerTotalSeconds, isTimerRunning = false) }
    }

    fun adjustTimerMinutes(deltaMinutes: Int) {
        _tools.update { state ->
            val newTotal = (state.timerTotalSeconds + deltaMinutes * 60).coerceIn(60, 120 * 60)
            state.copy(
                timerTotalSeconds = newTotal,
                timerRemainingSeconds = newTotal,
                isTimerRunning = false
            )
        }
    }

    // --- Interactive Stopwatch controls ---

    fun toggleStopwatch() {
        _tools.update { it.copy(isStopwatchRunning = !it.isStopwatchRunning) }
    }

    fun resetStopwatch() {
        _tools.update { it.copy(stopwatchMillis = 0L, isStopwatchRunning = false) }
    }

    private data class LiveHubBundle(
        val nowPlaying: NowPlayingState,
        val latestAlert: LiveAlertItem?,
        val listenerConnected: Boolean,
        val monitorRunning: Boolean
    )
}
