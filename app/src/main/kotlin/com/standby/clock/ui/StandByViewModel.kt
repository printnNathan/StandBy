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
import com.standby.clock.data.StandByMode
import com.standby.clock.data.StandByPreferences
import com.standby.clock.data.StandByPreferencesRepository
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
    /** True when the environment is steadily dark (after debounce) and dimming should engage */
    val isDarkDimActive: Boolean = false,
    /** True only when dark/night mode AND the user explicitly enabled red color tint */
    val isNightModeActive: Boolean = false,
    val isMonitorRunning: Boolean = false
)

class StandByViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = StandByPreferencesRepository(application)
    private val sensorMonitor = StandBySensorMonitor(application)

    private val _tools = MutableStateFlow(InteractiveToolsState())
    val tools: StateFlow<InteractiveToolsState> = _tools.asStateFlow()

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

    private val _lastStableDark = MutableStateFlow(false)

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
                        // Wait 2.5s before dimming, 1.4s before brightening back up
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

    val uiState: StateFlow<StandByUiState> = combine(
        prefsFlow,
        sensorsFlow,
        _tools,
        debouncedDarkFlow,
        StandBySessionTracker.isMonitorRunning
    ) { prefs, sensors, toolsState, isDark, monitorRunning ->
        val redTintActive = isDark && prefs.redTintInNightMode
        StandByUiState(
            preferences = prefs,
            sensors = sensors,
            tools = toolsState,
            isDarkDimActive = isDark,
            isNightModeActive = redTintActive,
            isMonitorRunning = monitorRunning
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
                    // Fallback to direct URI with persistable permission if decoding fails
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

    fun clearPhotos() = viewModelScope.launch {
        withContext(Dispatchers.IO) {
            val photosDir = File(getApplication<Application>().filesDir, "standby_photos")
            photosDir.listFiles()?.forEach { runCatching { it.delete() } }
        }
        repository.setPhotoUris(emptyList())
    }

    private fun copyAndOptimizePhoto(
        resolver: android.content.ContentResolver,
        uri: Uri,
        targetDir: File
    ): String? = runCatching {
        // Read bounds first to avoid OOM on high-MP phone cameras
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
}
