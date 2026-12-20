package com.standby.clock

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.standby.clock.engine.StandBySessionTracker
import com.standby.clock.ui.StandByViewModel
import com.standby.clock.ui.standby.StandByExperienceScreen
import com.standby.clock.ui.theme.StandByTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class StandByActivity : ComponentActivity() {

    private val viewModel: StandByViewModel by viewModels()
    private val wasAutoLaunched = mutableStateOf(false)
    private val sessionRevision = mutableStateOf(0)
    private val isDeviceLockedState = mutableStateOf(false)
    private var brightnessAnimator: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // Lock onto the exact detected landscape side BEFORE first layout frame
        applyInitialLandscapeOrientation(intent)
        super.onCreate(savedInstanceState)

        configureSmoothWindowTransitions()
        wasAutoLaunched.value = intent?.getBooleanExtra(EXTRA_AUTO_LAUNCHED, false) == true
        configureStandByWindow()
        enableEdgeToEdge()

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val autoLaunched = wasAutoLaunched.value
            val revision = sessionRevision.value
            val scope = rememberCoroutineScope()
            var isExiting by remember(revision) { mutableStateOf(false) }

            val triggerSmoothManualExit: () -> Unit = {
                if (!isExiting) {
                    isExiting = true
                    scope.launch {
                        delay(300L)
                        StandBySessionTracker.onManuallyDismissed()
                        finishWithSmoothTransition()
                    }
                }
            }

            // Override system Back button to use the same smooth scale+fade exit
            LaunchedEffect(Unit) {
                onBackPressedDispatcher.addCallback(
                    this@StandByActivity,
                    object : OnBackPressedCallback(true) {
                        override fun handleOnBackPressed() {
                            triggerSmoothManualExit()
                        }
                    }
                )
            }

            // Relax from locked single-side landscape to sensorLandscape after transition completes
            LaunchedEffect(Unit) {
                delay(650L)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }

            // Silky-smooth 1.4s brightness transition when environment stays steadily dark/bright
            LaunchedEffect(state.isDarkDimActive, state.preferences.dimBrightnessInNightMode) {
                animateWindowBrightness(
                    dim = state.isDarkDimActive && state.preferences.dimBrightnessInNightMode
                )
            }

            // Track whether we observed landscape / charging in this session so rotating back to
            // portrait ALWAYS exits reliably with a buttery melt-to-black choreography
            var sawLandscape by remember(revision) { mutableStateOf(autoLaunched) }
            var sawCharging by remember(revision) { mutableStateOf(autoLaunched) }

            LaunchedEffect(state.sensors.isLandscape, state.sensors.isCharging) {
                if (state.sensors.isLandscape) sawLandscape = true
                if (state.sensors.isCharging) sawCharging = true
            }

            LaunchedEffect(
                autoLaunched,
                sawLandscape,
                sawCharging,
                state.preferences.autoExitOnUnplugOrPortrait,
                state.sensors.isCharging,
                state.sensors.isLandscape
            ) {
                if (!state.preferences.autoExitOnUnplugOrPortrait) {
                    isExiting = false
                    return@LaunchedEffect
                }

                val shouldExitUnplug = sawCharging && !state.sensors.isCharging
                val shouldExitPortrait = sawLandscape && !state.sensors.isLandscape

                if (shouldExitUnplug || shouldExitPortrait) {
                    // Brief 140ms debounce to ignore tiny hand tremors
                    delay(140L)
                    // Start smooth scale-down + fade-out to pure OLED black
                    isExiting = true
                    // Wait for the 340ms melt-to-black animation + 50ms clean black settle
                    delay(390L)
                    if (shouldExitPortrait) {
                        StandBySessionTracker.onAutoExitedToPortrait()
                    } else {
                        StandBySessionTracker.resetDismissLatch()
                    }
                    finishWithSmoothTransition()
                } else {
                    // If user lays phone back horizontal mid-transition, smoothly spring back in!
                    isExiting = false
                }
            }

            StandByTheme(darkTheme = true) {
                StandByExperienceScreen(
                    uiState = state,
                    isExiting = isExiting,
                    isDeviceLocked = isDeviceLockedState.value,
                    onSelectClockStyle = viewModel::setClockStyle,
                    onSelectAccent = viewModel::setAccentTheme,
                    onSelectMode = viewModel::setDefaultMode,
                    onSetNightModeOption = viewModel::setNightModeOption,
                    onSetRedTintInNightMode = viewModel::setRedTintInNightMode,
                    onSet24Hour = viewModel::setUse24HourFormat,
                    onSetShowSeconds = viewModel::setShowSeconds,
                    onSetOledProtection = viewModel::setOledBurnInProtection,
                    onSelectAmbientWallpaper = viewModel::setAmbientWallpaperIndex,
                    onSetPhotoFraming = viewModel::setPhotoFraming,
                    onToggleTimer = viewModel::toggleTimer,
                    onResetTimer = viewModel::resetTimer,
                    onAdjustTimerMinutes = viewModel::adjustTimerMinutes,
                    onToggleStopwatch = viewModel::toggleStopwatch,
                    onResetStopwatch = viewModel::resetStopwatch,
                    onToggleMediaPlayPause = viewModel::toggleMediaPlayPause,
                    onSkipMediaNext = viewModel::skipMediaNext,
                    onSkipMediaPrevious = viewModel::skipMediaPrevious,
                    onDismissLiveAlert = viewModel::dismissLiveAlert,
                    onPickPhotos = { requestPhotoSelectionFromStandBy() },
                    onClearPhotos = viewModel::clearPhotos,
                    onExit = triggerSmoothManualExit
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyInitialLandscapeOrientation(intent)
        wasAutoLaunched.value = intent.getBooleanExtra(EXTRA_AUTO_LAUNCHED, false)
        sessionRevision.value += 1
    }

    override fun onResume() {
        super.onResume()
        StandBySessionTracker.isStandByVisible = true
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        isDeviceLockedState.value = km.isKeyguardLocked
        hideSystemBars()
    }

    override fun onPause() {
        StandBySessionTracker.isStandByVisible = false
        super.onPause()
    }

    override fun onDestroy() {
        brightnessAnimator?.cancel()
        brightnessAnimator = null
        super.onDestroy()
    }

    private fun configureSmoothWindowTransitions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(
                OVERRIDE_TRANSITION_OPEN,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
            overrideActivityTransition(
                OVERRIDE_TRANSITION_CLOSE,
                android.R.anim.fade_in,
                android.R.anim.fade_out
            )
        }
    }

    private fun finishWithSmoothTransition() {
        finish()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            @Suppress("DEPRECATION")
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
    }

    /**
     * Android's system Photo Picker cannot run over a locked screen (security restriction),
     * and singleInstance activities conflict with startActivityForResult.
     * When locked, cleanly prompt native unlock first, then route to MainActivity to open
     * the Photo Picker and return right back to StandBy with the new photos.
     */
    private fun requestPhotoSelectionFromStandBy() {
        val keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (keyguardManager.isKeyguardLocked) {
            keyguardManager.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        runOnUiThread { openMainActivityPhotoPicker() }
                    }
                }
            )
        } else {
            openMainActivityPhotoPicker()
        }
    }

    private fun openMainActivityPhotoPicker() {
        StandBySessionTracker.onManuallyDismissed()
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_OPEN_PHOTO_PICKER, true)
            putExtra(MainActivity.EXTRA_RETURN_TO_STANDBY, true)
        }
        startActivity(intent)
        finishWithSmoothTransition()
    }

    private fun applyInitialLandscapeOrientation(intent: Intent?) {
        val initial = intent?.getIntExtra(
            EXTRA_INITIAL_ORIENTATION,
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        ) ?: ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        requestedOrientation = initial
    }

    private fun animateWindowBrightness(dim: Boolean) {
        brightnessAnimator?.cancel()

        val systemBrightness = readSystemBrightnessFraction()
        val currentOverride = window.attributes.screenBrightness
        val startBrightness = if (currentOverride in 0.01f..1f) currentOverride else systemBrightness
        val targetBrightness = if (dim) 0.12f else systemBrightness

        if (kotlin.math.abs(startBrightness - targetBrightness) < 0.01f) {
            if (!dim) {
                val params = window.attributes
                params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                window.attributes = params
            }
            return
        }

        brightnessAnimator = ValueAnimator.ofFloat(startBrightness, targetBrightness).apply {
            duration = 1_400L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener { anim ->
                val value = (anim.animatedValue as Float).coerceIn(0.05f, 1f)
                val params = window.attributes
                params.screenBrightness = value
                window.attributes = params
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (!dim) {
                        val params = window.attributes
                        params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        window.attributes = params
                    }
                }
            })
            start()
        }
    }

    private fun readSystemBrightnessFraction(): Float {
        val raw = runCatching {
            Settings.System.getInt(contentResolver, Settings.System.SCREEN_BRIGHTNESS, 140)
        }.getOrDefault(140)
        return (raw / 255f).coerceIn(0.20f, 0.90f)
    }

    private fun configureStandByWindow() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    companion object {
        const val EXTRA_AUTO_LAUNCHED = "extra_auto_launched"
        const val EXTRA_INITIAL_ORIENTATION = "extra_initial_orientation"
    }
}
