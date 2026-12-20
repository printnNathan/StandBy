package com.standby.clock.engine

import android.app.KeyguardManager
import android.content.Context
import android.service.dreams.DreamService
import android.view.WindowManager
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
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
                    val km = getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
                    StandByExperienceScreen(
                        uiState = state,
                        isDeviceLocked = km?.isKeyguardLocked == true,
                        isDeviceSecure = km?.isDeviceSecure == true,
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
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    override fun onDreamingStopped() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        super.onDreamingStopped()
    }

    override fun onDetachedFromWindow() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDetachedFromWindow()
    }

    private fun applyDreamBrightness(dim: Boolean) {
        val win = window ?: return
        val params = win.attributes
        params.screenBrightness = if (dim) 0.06f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        win.attributes = params
    }
}
