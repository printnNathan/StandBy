package com.standby.clock.engine

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.standby.clock.MainActivity
import com.standby.clock.R
import com.standby.clock.StandByActivity
import com.standby.clock.data.StandByPreferences
import com.standby.clock.data.StandByPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Always-ready background monitor that replicates iPhone StandBy auto-activation:
 * - Zero sensor usage while unplugged (saves battery).
 * - Uses OrientationClassifier so a flat phone on a table never triggers (BUG-02).
 * - Per-hold launch latch ensures pressing Power / Home / Recents never relaunches in a loop
 *   (BUG-01, BUG-06) until the phone returns to portrait or is unplugged.
 * - Renews the charging partial wake lock across overnight 8h+ sessions (BUG-05).
 */
class StandByMonitorService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var sensorManager: SensorManager
    private lateinit var powerManager: PowerManager
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var preferencesRepository: StandByPreferencesRepository

    private var currentPrefs: StandByPreferences = StandByPreferences()
    private var isCharging: Boolean = false
    private var isSensorRegistered: Boolean = false
    private var hasOrientationSensor: Boolean = true
    private var naturallyLandscapeDevice: Boolean = false
    private var chargingPartialWakeLock: PowerManager.WakeLock? = null

    private var initializedFilter = false
    private var smoothX = 0f
    private var smoothY = 9.8f
    private var smoothZ = 0f

    private var triggerDebounceJob: Job? = null
    private var isInValidTriggerPosition: Boolean = false
    private var hasLaunchedForCurrentHold: Boolean = false
    private var detectedLandscapeOrientation: Int = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE

    private val powerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_POWER_CONNECTED -> updateChargingState(true)
                Intent.ACTION_POWER_DISCONNECTED -> updateChargingState(false)
                Intent.ACTION_BATTERY_CHANGED -> {
                    val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
                    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                    val charging = plugged != 0 ||
                        status == BatteryManager.BATTERY_STATUS_CHARGING ||
                        status == BatteryManager.BATTERY_STATUS_FULL
                    updateChargingState(charging)
                }
                Intent.ACTION_SCREEN_OFF -> {
                    // BUG-01 fix: if StandBy was already open/launched in this landscape hold,
                    // user pressed Power to turn the screen off -> stay off until moved to portrait/unplugged!
                    if (hasLaunchedForCurrentHold || StandBySessionTracker.isStandByVisible) {
                        StandBySessionTracker.onManuallyDismissed()
                        triggerDebounceJob?.cancel()
                    } else if (
                        isCharging &&
                        isInValidTriggerPosition &&
                        !StandBySessionTracker.dismissedWhileChargingLandscape
                    ) {
                        // User locked the phone while already charging sideways (StandBy hadn't opened yet)
                        scheduleStandByLaunch()
                    }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as SensorManager
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        keyguardManager = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        preferencesRepository = StandByPreferencesRepository(applicationContext)
        naturallyLandscapeDevice = OrientationClassifier.isNaturallyLandscapeDevice(applicationContext)

        ensureNotificationChannel()
        startForegroundSafely()
        StandBySessionTracker.setMonitorRunning(true)

        // Immediately re-arm when StandByActivity auto-exits on portrait rotation
        StandBySessionTracker.registerPortraitResetListener {
            triggerDebounceJob?.cancel()
            isInValidTriggerPosition = false
            hasLaunchedForCurrentHold = false
            initializedFilter = false
            smoothX = 0f
            smoothY = 9.8f
            smoothZ = 0f
        }

        serviceScope.launch {
            preferencesRepository.preferencesFlow.collect { prefs ->
                currentPrefs = prefs
                if (!prefs.backgroundAutoTriggerEnabled) {
                    stopSelf()
                }
            }
        }

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(this, powerReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)

        val sticky = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val initialPlugged = sticky?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val initialStatus = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val initialCharging = initialPlugged != 0 ||
            initialStatus == BatteryManager.BATTERY_STATUS_CHARGING ||
            initialStatus == BatteryManager.BATTERY_STATUS_FULL
        updateChargingState(initialCharging)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        StandBySessionTracker.registerPortraitResetListener(null)
        StandBySessionTracker.setMonitorRunning(false)
        triggerDebounceJob?.cancel()
        unregisterOrientationSensor()
        releaseChargingWakeLock()
        runCatching { unregisterReceiver(powerReceiver) }
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun updateChargingState(charging: Boolean) {
        if (charging) {
            isCharging = true
            // BUG-05 fix: always renew wake lock if expired during overnight (>8h) charging
            if (chargingPartialWakeLock?.isHeld != true) {
                acquireChargingWakeLock()
            }
            // BUG-09 fix: only attempt registration if device actually has an orientation sensor
            if (!isSensorRegistered && hasOrientationSensor) {
                registerOrientationSensor()
            }
        } else {
            if (!isCharging && !isSensorRegistered && chargingPartialWakeLock == null) return
            isCharging = false
            triggerDebounceJob?.cancel()
            isInValidTriggerPosition = false
            hasLaunchedForCurrentHold = false
            initializedFilter = false
            StandBySessionTracker.resetDismissLatch()
            unregisterOrientationSensor()
            releaseChargingWakeLock()
        }
    }

    private fun registerOrientationSensor() {
        if (isSensorRegistered) return
        val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY, true)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER, true)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor == null) {
            hasOrientationSensor = false
            return
        }
        isSensorRegistered = sensorManager.registerListener(
            this,
            sensor,
            SensorManager.SENSOR_DELAY_NORMAL,
            250_000 // 250ms batching latency to reduce CPU wakeups (PERF-04)
        )
    }

    private fun unregisterOrientationSensor() {
        if (!isSensorRegistered) return
        sensorManager.unregisterListener(this)
        isSensorRegistered = false
    }

    private fun acquireChargingWakeLock() {
        if (chargingPartialWakeLock?.isHeld == true) return
        chargingPartialWakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "StandBy:ChargingOrientationMonitor"
        ).apply {
            setReferenceCounted(false)
            acquire(8 * 60 * 60 * 1000L)
        }
    }

    private fun releaseChargingWakeLock() {
        chargingPartialWakeLock?.let { wl ->
            if (wl.isHeld) runCatching { wl.release() }
        }
        chargingPartialWakeLock = null
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!isCharging || !currentPrefs.backgroundAutoTriggerEnabled) return

        val alpha = 0.40f
        if (!initializedFilter) {
            smoothX = event.values[0]
            smoothY = event.values[1]
            smoothZ = event.values[2]
            initializedFilter = true
        } else {
            smoothX += alpha * (event.values[0] - smoothX)
            smoothY += alpha * (event.values[1] - smoothY)
            smoothZ += alpha * (event.values[2] - smoothZ)
        }

        val classification = OrientationClassifier.classify(
            x = smoothX,
            y = smoothY,
            z = smoothZ,
            wasLandscape = isInValidTriggerPosition,
            isNaturallyLandscapeDevice = naturallyLandscapeDevice
        )

        val positionValid = classification.isLandscape &&
            (!currentPrefs.requireProppedUpAngle || classification.isProppedUp)

        if (classification.isLandscape) {
            detectedLandscapeOrientation = classification.preferredLandscapeOrientation
        }

        if (positionValid) {
            val enteredFreshly = !isInValidTriggerPosition
            isInValidTriggerPosition = true
            // BUG-01 / BUG-01b / BUG-06 fix: never relaunch once already launched in this hold
            if (
                enteredFreshly &&
                !hasLaunchedForCurrentHold &&
                !StandBySessionTracker.isStandByVisible &&
                !StandBySessionTracker.dismissedWhileChargingLandscape
            ) {
                scheduleStandByLaunch()
            }
        } else {
            if (isInValidTriggerPosition) {
                isInValidTriggerPosition = false
                triggerDebounceJob?.cancel()
            }
            // Re-arm once rotated back to portrait or laid flat
            if (classification.isClearlyPortrait || classification.tiltAngleDegrees < 18) {
                hasLaunchedForCurrentHold = false
                StandBySessionTracker.resetDismissLatch()
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun scheduleStandByLaunch() {
        triggerDebounceJob?.cancel()
        triggerDebounceJob = serviceScope.launch {
            delay(800L)
            if (!isCharging || !isInValidTriggerPosition) return@launch
            if (hasLaunchedForCurrentHold) return@launch
            if (StandBySessionTracker.isStandByVisible) return@launch
            if (StandBySessionTracker.isMainAppForeground) return@launch
            if (StandBySessionTracker.dismissedWhileChargingLandscape) return@launch

            val isLockedOrScreenOff = keyguardManager.isKeyguardLocked || !powerManager.isInteractive
            if (currentPrefs.onlyWhenLocked && !isLockedOrScreenOff) {
                return@launch
            }

            if (!Settings.canDrawOverlays(this@StandByMonitorService)) {
                return@launch
            }

            hasLaunchedForCurrentHold = true
            wakeAndLaunchStandBy()
        }
    }

    private fun wakeAndLaunchStandBy() {
        @Suppress("DEPRECATION")
        val screenWakeLock = powerManager.newWakeLock(
            PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                PowerManager.ACQUIRE_CAUSES_WAKEUP or
                PowerManager.ON_AFTER_RELEASE,
            "StandBy:WakeScreenForStandBy"
        )
        runCatching { screenWakeLock.acquire(3_500L) }

        val launchIntent = Intent(this, StandByActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )
            putExtra(StandByActivity.EXTRA_AUTO_LAUNCHED, true)
            putExtra(StandByActivity.EXTRA_INITIAL_ORIENTATION, detectedLandscapeOrientation)
        }
        runCatching { startActivity(launchIntent) }
    }

    private fun startForegroundSafely() {
        val notification = buildSilentNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "StandBy Automático",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Detecta quando o celular está carregando na horizontal para ativar o StandBy automaticamente."
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_SECRET
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildSilentNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_standby)
            .setContentTitle("StandBy pronto")
            .setContentText("Conecte o carregador e vire o celular na horizontal.")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setSilent(true)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "standby_auto_monitor_channel"
        private const val NOTIFICATION_ID = 1701
        const val ACTION_STOP = "com.standby.clock.action.STOP_MONITOR"

        fun start(context: Context) {
            val intent = Intent(context, StandByMonitorService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, StandByMonitorService::class.java))
        }
    }
}
