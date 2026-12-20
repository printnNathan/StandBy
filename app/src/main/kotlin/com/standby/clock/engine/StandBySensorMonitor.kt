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
import com.standby.clock.data.ChargeType
import com.standby.clock.data.DeviceSensorState
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Reverse-engineered StandBy hardware trigger monitor:
 * 1. Battery / Charging state (USB, AC, Wireless) via ACTION_BATTERY_CHANGED
 * 2. Landscape + Upright Stand Tilt via Gravity/Accelerometer sensors
 *    (distinguishes a phone propped up on a desk stand vs lying flat on a table)
 * 3. Ambient Light (lux) via TYPE_LIGHT sensor for automatic crimson Night Mode
 */
class StandBySensorMonitor(private val context: Context) {

    fun observeDeviceState(): Flow<DeviceSensorState> = callbackFlow {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val lightSensor = sensorManager.getDefaultSensor(Sensor.TYPE_LIGHT)

        var currentState = readInitialBatteryState(context).copy(
            hasLightSensor = lightSensor != null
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
        context.registerReceiver(batteryReceiver, batteryFilter)

        // Low-pass filter state for smooth orientation readings without jitter
        var smoothX = 0f
        var smoothY = 9.8f
        var smoothZ = 0f
        val alpha = 0.25f

        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> {
                        smoothX = smoothX + alpha * (event.values[0] - smoothX)
                        smoothY = smoothY + alpha * (event.values[1] - smoothY)
                        smoothZ = smoothZ + alpha * (event.values[2] - smoothZ)

                        val magnitude = sqrt(
                            smoothX * smoothX + smoothY * smoothY + smoothZ * smoothZ
                        ).coerceAtLeast(0.01f)

                        // Angle relative to flat horizontal plane (0° = flat on table, 90° = vertical stand)
                        val cosFromFlat = (abs(smoothZ) / magnitude).coerceIn(0f, 1f)
                        val angleFromVerticalPlane = Math.toDegrees(acos(cosFromFlat.toDouble()))
                        val uprightAngle = (90.0 - angleFromVerticalPlane).roundToInt().coerceIn(0, 90)

                        val isLandscape = abs(smoothX) > abs(smoothY) * 1.15f
                        // Propped up like a MagSafe / bedside dock (tilted at least 25° off flat)
                        val isProppedUp = uprightAngle >= 25

                        if (
                            currentState.isLandscape != isLandscape ||
                            currentState.isProppedUp != isProppedUp ||
                            abs(currentState.tiltAngleDegrees - uprightAngle) >= 3
                        ) {
                            currentState = currentState.copy(
                                isLandscape = isLandscape,
                                isProppedUp = isProppedUp,
                                tiltAngleDegrees = uprightAngle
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
            sensorManager.registerListener(sensorListener, it, SensorManager.SENSOR_DELAY_UI)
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
