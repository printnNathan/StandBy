package com.standby.clock.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import androidx.core.content.ContextCompat
import com.standby.clock.data.ChargeType
import com.standby.clock.data.DeviceSensorState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Reverse-engineered StandBy hardware sensor monitor:
 * 1. Battery / Charging state (USB, AC, Wireless) via ACTION_BATTERY_CHANGED
 * 2. Landscape + Upright Stand Tilt via OrientationClassifier (prevents flat-on-table false positives)
 * 3. Ambient Light (lux) via TYPE_LIGHT sensor for automatic smooth Night Mode dimming
 */
class StandBySensorMonitor(private val context: Context) {

    fun observeDeviceState(): Flow<DeviceSensorState> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)
        val naturallyLandscape = OrientationClassifier.isNaturallyLandscapeDevice(context)

        var currentState = readInitialBatteryState(context).copy(
            hasLightSensor = lightSensor != null,
            hasOrientationReading = false
        )
        trySend(currentState)

        val batteryReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                if (intent == null) return
                val updated = parseBatteryIntent(intent, currentState)
                currentState = updated
                trySend(currentState)
            }
        }

        val batteryFilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        ContextCompat.registerReceiver(
            context,
            batteryReceiver,
            batteryFilter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        var initializedFilter = false
        var smoothX = 0f
        var smoothY = 9.8f
        var smoothZ = 0f
        val alpha = 0.35f

        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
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
                            wasLandscape = currentState.isLandscape,
                            isNaturallyLandscapeDevice = naturallyLandscape
                        )

                        if (
                            !currentState.hasOrientationReading ||
                            currentState.isLandscape != classification.isLandscape ||
                            currentState.isProppedUp != classification.isProppedUp ||
                            abs(currentState.tiltAngleDegrees - classification.tiltAngleDegrees) >= 3
                        ) {
                            currentState = currentState.copy(
                                isLandscape = classification.isLandscape,
                                isProppedUp = classification.isProppedUp,
                                tiltAngleDegrees = classification.tiltAngleDegrees,
                                hasOrientationReading = true
                            )
                            trySend(currentState)
                        }
                    }

                    Sensor.TYPE_LIGHT -> {
                        val lux = event.values[0].coerceAtLeast(0f)
                        if (abs(currentState.ambientLux - lux) >= 1f || lux < 15f) {
                            currentState = currentState.copy(ambientLux = lux)
                            trySend(currentState)
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        gravitySensor?.let {
            sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
        lightSensor?.let {
            sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_NORMAL)
        }

        awaitClose {
            runCatching { context.unregisterReceiver(batteryReceiver) }
            sensorManager.unregisterListener(sensorListener)
        }
    }.distinctUntilChanged()

    private fun readInitialBatteryState(context: Context): DeviceSensorState {
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        return if (sticky != null) {
            parseBatteryIntent(sticky, DeviceSensorState())
        } else {
            DeviceSensorState()
        }
    }

    private fun parseBatteryIntent(
        intent: Intent,
        base: DeviceSensorState
    ): DeviceSensorState {
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)

        val percent = if (level >= 0) ((level * 100f) / scale).roundToInt().coerceIn(0, 100) else base.batteryLevel
        val isCharging = plugged != 0 ||
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val chargeType = when {
            (plugged and BatteryManager.BATTERY_PLUGGED_WIRELESS) != 0 -> ChargeType.WIRELESS
            (plugged and BatteryManager.BATTERY_PLUGGED_AC) != 0 -> ChargeType.AC
            (plugged and BatteryManager.BATTERY_PLUGGED_USB) != 0 -> ChargeType.USB
            isCharging -> ChargeType.AC
            else -> ChargeType.NONE
        }

        return base.copy(
            isCharging = isCharging,
            chargeType = chargeType,
            batteryLevel = percent
        )
    }
}
