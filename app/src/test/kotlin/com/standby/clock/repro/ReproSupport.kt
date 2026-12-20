package com.standby.clock.repro

import android.app.Application
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.os.BatteryManager
import android.os.Looper
import com.standby.clock.StandByActivity
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.SensorEventBuilder
import java.time.Duration

/** Helpers shared by the Robolectric regression & reproduction tests. */
internal object ReproSupport {

    fun chargingIntent(): Intent = Intent(Intent.ACTION_BATTERY_CHANGED).apply {
        putExtra(BatteryManager.EXTRA_PLUGGED, BatteryManager.BATTERY_PLUGGED_AC)
        putExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_CHARGING)
        putExtra(BatteryManager.EXTRA_LEVEL, 50)
        putExtra(BatteryManager.EXTRA_SCALE, 100)
    }

    fun event(sensor: Sensor, vararg values: Float): SensorEvent =
        SensorEventBuilder.newBuilder()
            .setSensor(sensor)
            .setValues(values)
            .setTimestamp(System.nanoTime())
            .build()

    fun idle() = shadowOf(Looper.getMainLooper()).idle()

    fun idleFor(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    /** Drains every activity start recorded so far and returns the StandByActivity ones. */
    fun drainStandByLaunches(app: Application): List<Intent> {
        val all = mutableListOf<Intent>()
        while (true) {
            val next = shadowOf(app).nextStartedActivity ?: break
            all += next
        }
        return all.filter { it.component?.className == StandByActivity::class.java.name }
    }
}
