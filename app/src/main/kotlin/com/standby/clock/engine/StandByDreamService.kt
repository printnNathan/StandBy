package com.standby.clock.engine

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.service.dreams.DreamService
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.standby.clock.ui.StandByViewModel
import com.standby.clock.ui.standby.StandByExperienceScreen
import com.standby.clock.ui.theme.StandByTheme

/**
 * Official Android Screen Saver (DreamService) implementation.
 * Automatically activates when the device is charging/docked and idle (Play Store friendly).
 */
class StandByDreamService : DreamService(), LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    // SEC-08 fix: default to locked=true in DreamService so private data/alerts never leak on startup
    private val isDeviceLockedState = mutableStateOf(true)
    private val isDeviceSecureState = mutableStateOf(true)
    private var lockReceiverRegistered = false

    private val lockStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshLockState()
        }
    }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isInteractive = true
        isFullscreen = true
        isScreenBright = true
        refreshLockState()
        registerKeyguardObserver()

        window?.let { win ->
            win.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            WindowCompat.setDecorFitsSystemWindows(win, false)
            WindowInsetsControllerCompat(win, win.decorView).apply {
                hide(WindowInsetsCompat.Type.systemBars())
                systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
            win.decorView.setViewTreeLifecycleOwner(this)
            win.decorView.setViewTreeSavedStateRegistryOwner(this)
            win.decorView.setViewTreeViewModelStoreOwner(this)
        }

        val viewModel = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[StandByViewModel::class.java]

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@StandByDreamService)
            setViewTreeSavedStateRegistryOwner(this@StandByDreamService)
            setViewTreeViewModelStoreOwner(this@StandByDreamService)
            setContent {
                val state by viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(state.isDarkDimActive, state.preferences.dimBrightnessInNightMode) {
                    applyDreamBrightness(
                        dim = state.isDarkDimActive && state.preferences.dimBrightnessInNightMode
                    )
                }

                StandByTheme(darkTheme = true) {
                    StandByExperienceScreen(
                        uiState = state,
                        isDeviceLocked = isDeviceLockedState.value,
                        isDeviceSecure = isDeviceSecureState.value,
                        allowImmediatePortraitFallback = true,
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
                        onPickPhotos = null, // Photo picker requires Activity context
                        onExit = { finish() }
                    )
                }
            }
        }

        setContentView(composeView)
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        refreshLockState()
        StandBySessionTracker.isStandByVisible = true
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        StandBySessionTracker.isStandByVisible = false
        // SEC-08 fix: clear cached alert when Dream stops so stale alerts never reappear
        StandByMediaAndAlertsHub.dismissCurrentAlert()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        unregisterKeyguardObserver()
        StandByMediaAndAlertsHub.dismissCurrentAlert()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDetachedFromWindow()
    }

    private fun refreshLockState() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        // Fail-closed: if KeyguardManager is unavailable, treat Dream as locked & secure
        isDeviceLockedState.value = km?.isKeyguardLocked ?: true
        isDeviceSecureState.value = km?.isDeviceSecure ?: true
    }

    private fun registerKeyguardObserver() {
        if (!lockReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(this, lockStateReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            lockReceiverRegistered = true
        }
    }

    private fun unregisterKeyguardObserver() {
        if (lockReceiverRegistered) {
            runCatching { unregisterReceiver(lockStateReceiver) }
            lockReceiverRegistered = false
        }
    }

    private fun applyDreamBrightness(dim: Boolean) {
        val win = window ?: return
        val params = win.attributes
        params.screenBrightness = if (dim) 0.06f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        win.attributes = params
    }
}
