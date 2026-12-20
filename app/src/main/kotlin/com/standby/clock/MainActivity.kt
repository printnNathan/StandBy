package com.standby.clock

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.standby.clock.data.StandByMode
import com.standby.clock.engine.StandByNotificationListenerService
import com.standby.clock.ui.StandByViewModel
import com.standby.clock.ui.dashboard.SetupDashboardScreen
import com.standby.clock.ui.theme.StandByTheme

class MainActivity : ComponentActivity() {

    private val viewModel: StandByViewModel by viewModels()
    private val hasOverlayPermission = mutableStateOf(false)
    private val hasNotificationPermission = mutableStateOf(true)
    private val hasNotificationAccess = mutableStateOf(false)

    private val photoPickerRequestNonce = mutableIntStateOf(0)
    private val returnToStandByAfterPick = mutableStateOf(false)
    private val isPickingPhotos = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        refreshPermissions()
        handleIncomingIntent(intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val overlayGranted = hasOverlayPermission.value
            val notificationsGranted = hasNotificationPermission.value
            val notificationAccessGranted = hasNotificationAccess.value
            val pickerNonce = photoPickerRequestNonce.intValue
            val pickingNow = isPickingPhotos.value

            val handlePickedUris: (List<Uri>) -> Unit = { uris ->
                isPickingPhotos.value = false
                val shouldReturn = returnToStandByAfterPick.value
                returnToStandByAfterPick.value = false
                if (uris.isNotEmpty()) {
                    viewModel.savePickedPhotos(uris) {
                        if (shouldReturn) {
                            viewModel.setDefaultMode(StandByMode.PHOTOS)
                            launchStandByMode(autoLaunched = false)
                        }
                    }
                }
            }

            val photoPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20),
                onResult = handlePickedUris
            )

            val fallbackDocumentPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenMultipleDocuments(),
                onResult = handlePickedUris
            )

            val launchPhotoPicker: () -> Unit = {
                isPickingPhotos.value = true
                runCatching {
                    photoPickerLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }.onFailure {
                    runCatching {
                        fallbackDocumentPickerLauncher.launch(arrayOf("image/*"))
                    }.onFailure {
                        isPickingPhotos.value = false
                        returnToStandByAfterPick.value = false
                    }
                }
            }

            // Trigger photo picker cleanly when routed from StandByActivity (including after lockscreen unlock)
            LaunchedEffect(pickerNonce) {
                if (pickerNonce > 0) {
                    launchPhotoPicker()
                }
            }

            val notificationPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted ->
                hasNotificationPermission.value = granted
                if (overlayGranted && state.preferences.backgroundAutoTriggerEnabled) {
                    viewModel.syncMonitorService(true)
                }
            }

            // Ensure monitor service is running whenever permission + toggle are ON
            LaunchedEffect(overlayGranted, state.preferences.backgroundAutoTriggerEnabled) {
                if (overlayGranted && state.preferences.backgroundAutoTriggerEnabled) {
                    viewModel.syncMonitorService(true)
                }
            }

            // Auto-launch full-screen StandBy when charging + horizontal inside the app
            // (paused while user is actively picking photos!)
            var wasTriggered by remember { mutableStateOf(false) }
            LaunchedEffect(
                pickingNow,
                state.preferences.autoLaunchOnLandscapeCharge,
                state.preferences.requireProppedUpAngle,
                state.sensors.isCharging,
                state.sensors.isLandscape,
                state.sensors.isProppedUp
            ) {
                if (pickingNow) return@LaunchedEffect
                val positionOk = state.sensors.isLandscape &&
                    (!state.preferences.requireProppedUpAngle || state.sensors.isProppedUp)
                val trigger = state.preferences.autoLaunchOnLandscapeCharge &&
                    state.sensors.isCharging &&
                    positionOk
                if (trigger && !wasTriggered) {
                    wasTriggered = true
                    launchStandByMode(autoLaunched = true)
                } else if (!trigger) {
                    wasTriggered = false
                }
            }

            StandByTheme(darkTheme = true) {
                SetupDashboardScreen(
                    uiState = state,
                    hasOverlayPermission = overlayGranted,
                    hasNotificationPermission = notificationsGranted,
                    hasNotificationAccess = notificationAccessGranted,
                    onLaunchStandBy = { launchStandByMode(autoLaunched = false) },
                    onRequestOverlayPermission = ::openOverlayPermissionSettings,
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    onOpenNotificationAccessSettings = ::openNotificationAccessSettings,
                    onOpenBatterySettings = ::openAppInfoSettings,
                    onOpenDreamSettings = ::openSystemDreamSettings,
                    onSetBackgroundAutoTrigger = { enabled ->
                        if (enabled && !overlayGranted) {
                            openOverlayPermissionSettings()
                        } else {
                            if (enabled && !notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            viewModel.setBackgroundAutoTriggerEnabled(enabled, overlayGranted)
                        }
                    },
                    onSetOnlyWhenLocked = viewModel::setOnlyWhenLocked,
                    onSetAutoExit = viewModel::setAutoExitOnUnplugOrPortrait,
                    onSetRequireProppedUp = viewModel::setRequireProppedUpAngle,
                    onSetLiveAlertsEnabled = viewModel::setLiveAlertsEnabled,
                    onSetHideAlertContentWhenLocked = viewModel::setHideAlertContentWhenLocked,
                    onSelectWeatherCity = viewModel::selectWeatherCity,
                    onSearchWeatherCity = viewModel::searchAndSetWeatherCity,
                    onToggleWidgetInStack = viewModel::toggleWidgetInStack,
                    onMoveWidgetInStack = viewModel::moveWidgetInStack,
                    onSelectMode = viewModel::setDefaultMode,
                    onSelectClockStyle = viewModel::setClockStyle,
                    onSelectAccent = viewModel::setAccentTheme,
                    onSetNightModeOption = viewModel::setNightModeOption,
                    onSetNightModeLux = viewModel::setNightModeLuxThreshold,
                    onSetRedTintInNightMode = viewModel::setRedTintInNightMode,
                    onSet24Hour = viewModel::setUse24HourFormat,
                    onSetShowSeconds = viewModel::setShowSeconds,
                    onSetOledProtection = viewModel::setOledBurnInProtection,
                    onSetDimNightMode = viewModel::setDimBrightnessInNightMode,
                    onSetAutoLaunchInApp = viewModel::setAutoLaunchOnLandscapeCharge,
                    onPickPhotos = {
                        returnToStandByAfterPick.value = false
                        launchPhotoPicker()
                    },
                    onClearPhotos = viewModel::clearPhotos
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
        if (hasOverlayPermission.value) {
            viewModel.syncMonitorService(true)
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_PHOTO_PICKER, false) == true) {
            returnToStandByAfterPick.value = intent.getBooleanExtra(EXTRA_RETURN_TO_STANDBY, false)
            intent.removeExtra(EXTRA_OPEN_PHOTO_PICKER)
            intent.removeExtra(EXTRA_RETURN_TO_STANDBY)
            photoPickerRequestNonce.intValue += 1
        }
    }

    private fun refreshPermissions() {
        hasOverlayPermission.value = Settings.canDrawOverlays(this)
        hasNotificationAccess.value = StandByNotificationListenerService.isNotificationAccessEnabled(this)
        hasNotificationPermission.value = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun openNotificationAccessSettings() {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        runCatching { startActivity(intent) }
    }

    private fun launchStandByMode(autoLaunched: Boolean = false) {
        val intent = Intent(this, StandByActivity::class.java).apply {
            putExtra(StandByActivity.EXTRA_AUTO_LAUNCHED, autoLaunched)
        }
        startActivity(intent)
    }

    private fun openOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }
    }

    private fun openAppInfoSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.parse("package:$packageName")
        )
        runCatching { startActivity(intent) }
    }

    private fun openSystemDreamSettings() {
        val dreamIntent = Intent(Settings.ACTION_DREAM_SETTINGS)
        val fallbackIntent = Intent(Settings.ACTION_DISPLAY_SETTINGS)
        runCatching {
            startActivity(dreamIntent)
        }.onFailure {
            runCatching { startActivity(fallbackIntent) }
        }
    }

    companion object {
        const val EXTRA_OPEN_PHOTO_PICKER = "extra_open_photo_picker"
        const val EXTRA_RETURN_TO_STANDBY = "extra_return_to_standby"
    }
}
