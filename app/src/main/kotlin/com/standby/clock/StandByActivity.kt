package com.standby.clock

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.standby.clock.engine.StandByMediaAndAlertsHub
import com.standby.clock.engine.StandBySessionTracker
import com.standby.clock.ui.StandByViewModel
import com.standby.clock.ui.standby.StandByExperienceScreen
import com.standby.clock.ui.theme.StandByTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class StandByActivity : ComponentActivity() {

    private val viewModel: StandByViewModel by viewModels()
    private val wasAutoLaunched = mutableStateOf(false)
    private val sessionRevision = mutableIntStateOf(0)
    private val isExitingState = mutableStateOf(false)
    private val isDeviceLockedState = mutableStateOf(false)
    private val isDeviceSecureState = mutableStateOf(false)
    private var brightnessAnimator: ValueAnimator? = null
    private var exitingByAutoTrigger = false
    private var lockStateReceiverRegistered = false

    private val lockStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshLockState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applyInitialLandscapeOrientation(intent)
        super.onCreate(savedInstanceState)

        configureSmoothWindowTransitions()
        wasAutoLaunched.value = intent?.getBooleanExtra(EXTRA_AUTO_LAUNCHED, false) == true
        refreshLockState()
        registerKeyguardObserver()
        configureStandByWindow()
        enableEdgeToEdge()

        // BUG-09 fix: register Back callback once in onCreate reading current activity state
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                triggerSmoothManualExit()
            }
        })

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val autoLaunched = wasAutoLaunched.value
            val revision = sessionRevision.intValue

            // Relax from locked single-side landscape to sensorLandscape after transition completes
            LaunchedEffect(revision) {
                delay(650L)
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }

            // Silky-smooth 1.4s brightness transition when environment stays steadily dark/bright
            LaunchedEffect(state.isDarkDimActive, state.preferences.dimBrightnessInNightMode) {
                animateWindowBrightness(
                    dim = state.isDarkDimActive && state.preferences.dimBrightnessInNightMode
                )
            }

            // BUG-03 fix: NEVER trigger auto-exit before DataStore preferences AND the first real
            // orientation sensor reading have arrived!
            var sawLandscape by remember(revision) { mutableStateOf(false) }
            var sawCharging by remember(revision) { mutableStateOf(false) }

            LaunchedEffect(state.sensors.hasOrientationReading, state.sensors.isLandscape, state.sensors.isCharging) {
                if (state.sensors.hasOrientationReading && state.sensors.isLandscape) sawLandscape = true
                if (state.sensors.isCharging) sawCharging = true
            }

            LaunchedEffect(
                autoLaunched,
                sawLandscape,
                sawCharging,
                state.preferencesLoaded,
                state.preferences.autoExitOnUnplugOrPortrait,
                state.sensors.hasOrientationReading,
                state.sensors.isCharging,
                state.sensors.isLandscape
            ) {
                if (!state.preferencesLoaded || !state.preferences.autoExitOnUnplugOrPortrait) {
                    isExitingState.value = false
                    return@LaunchedEffect
                }
                if (!state.sensors.hasOrientationReading) {
                    return@LaunchedEffect
                }

                val shouldExitUnplug = (sawCharging || autoLaunched) && !state.sensors.isCharging
                val shouldExitPortrait = (sawLandscape || autoLaunched) && !state.sensors.isLandscape

                if (shouldExitUnplug || shouldExitPortrait) {
                    delay(140L)
                    isExitingState.value = true
                    delay(390L)
                    exitingByAutoTrigger = true
                    if (shouldExitPortrait) {
                        StandBySessionTracker.onAutoExitedToPortrait()
                    } else {
                        StandBySessionTracker.resetDismissLatch()
                    }
                    finishWithSmoothTransition()
                } else {
                    isExitingState.value = false
                }
            }

            StandByTheme(darkTheme = true) {
                StandByExperienceScreen(
                    uiState = state,
                    isExiting = isExitingState.value,
                    isDeviceLocked = isDeviceLockedState.value,
                    isDeviceSecure = isDeviceSecureState.value,
                    allowImmediatePortraitFallback = false,
                    onRequestUnlock = ::requestUnlockThen,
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
                    onExit = ::triggerSmoothManualExit
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyInitialLandscapeOrientation(intent)
        wasAutoLaunched.value = intent.getBooleanExtra(EXTRA_AUTO_LAUNCHED, false)
        isExitingState.value = false
        exitingByAutoTrigger = false
        sessionRevision.intValue += 1
        refreshLockState()
    }

    override fun onResume() {
        super.onResume()
        StandBySessionTracker.isStandByVisible = true
        exitingByAutoTrigger = false
        refreshLockState()
        hideSystemBars()
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // BUG-06 fix: leaving via Home / Recents counts as manual dismissal
        if (!exitingByAutoTrigger) {
            StandBySessionTracker.onManuallyDismissed()
        }
    }

    override fun onPause() {
        StandBySessionTracker.isStandByVisible = false
        // SEC-08 fix: clear any displayed notification alert so it never leaks into a later session or Dream
        StandByMediaAndAlertsHub.dismissCurrentAlert()
        super.onPause()
    }

    override fun onStop() {
        if (!exitingByAutoTrigger && !isChangingConfigurations) {
            StandBySessionTracker.onManuallyDismissed()
        }
        super.onStop()
    }

    override fun onDestroy() {
        unregisterKeyguardObserver()
        brightnessAnimator?.cancel()
        brightnessAnimator = null
        super.onDestroy()
    }

    private fun registerKeyguardObserver() {
        if (!lockStateReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(this, lockStateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            lockStateReceiverRegistered = true
        }
    }

    private fun unregisterKeyguardObserver() {
        if (lockStateReceiverRegistered) {
            runCatching { unregisterReceiver(lockStateReceiver) }
            lockStateReceiverRegistered = false
        }
    }

    private fun refreshLockState() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        isDeviceLockedState.value = km.isKeyguardLocked
        isDeviceSecureState.value = km.isDeviceSecure
    }

    private fun triggerSmoothManualExit() {
        if (isExitingState.value) return
        isExitingState.value = true
        lifecycleScope.launch {
            delay(300L)
            StandBySessionTracker.onManuallyDismissed()
            finishWithSmoothTransition()
        }
    }

    private fun requestUnlockThen(onUnlocked: () -> Unit) {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (!km.isKeyguardLocked) {
            refreshLockState()
            onUnlocked()
            return
        }
        km.requestDismissKeyguard(
            this,
            object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() {
                    runOnUiThread {
                        refreshLockState()
                        onUnlocked()
                    }
                }
            }
        )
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

    private fun requestPhotoSelectionFromStandBy() {
        requestUnlockThen { openMainActivityPhotoPicker() }
    }

    private fun openMainActivityPhotoPicker() {
        StandBySessionTracker.onManuallyDismissed()
        // SEC-10 fix: route through non-exported PhotoPickerBridgeActivity instead of exported MainActivity
        val intent = Intent(this, PhotoPickerBridgeActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra(PhotoPickerBridgeActivity.EXTRA_RETURN_TO_STANDBY, true)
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

        val currentOverride = window.attributes.screenBrightness
        val startBrightness = if (currentOverride in 0.01f..1f) currentOverride else 0.55f
        val targetBrightness = if (dim) 0.12f else 0.55f

        if (!dim && currentOverride < 0f) {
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
