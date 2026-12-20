package com.standby.clock.repro

import android.app.Application
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.PowerManager
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.standby.clock.data.StandByPreferencesRepository
import com.standby.clock.engine.StandByMonitorService
import com.standby.clock.engine.StandBySessionTracker
import com.standby.clock.repro.ReproSupport.chargingIntent
import com.standby.clock.repro.ReproSupport.drainStandByLaunches
import com.standby.clock.repro.ReproSupport.event
import com.standby.clock.repro.ReproSupport.idle
import com.standby.clock.repro.ReproSupport.idleFor
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSensor
import org.robolectric.shadows.ShadowSettings

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class MonitorServiceReproTest {

    private lateinit var app: Application
    private lateinit var controller: ServiceController<StandByMonitorService>
    private lateinit var service: StandByMonitorService
    private val accel: Sensor = ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER)

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        StandBySessionTracker.isStandByVisible = false
        StandBySessionTracker.isMainAppForeground = false
        StandBySessionTracker.resetDismissLatch()
        ShadowSettings.setCanDrawOverlays(true)
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(chargingIntent())
        shadowOf(app.getSystemService(PowerManager::class.java)).setIsInteractive(false)
        shadowOf(app.getSystemService(SensorManager::class.java)).addSensor(accel)

        controller = Robolectric.buildService(StandByMonitorService::class.java).create()
        service = controller.get()
        idle()
        drainStandByLaunches(app)
    }

    @After
    fun tearDown() {
        controller.destroy()
    }

    private fun feed(x: Float, y: Float, z: Float, times: Int = 20) {
        repeat(times) { service.onSensorChanged(event(accel, x, y, z)) }
    }

    @Test
    fun bug02_doesNotLaunchWhenPhoneLiesFlatOnTable() {
        feed(0.25f, 0.08f, 9.79f)
        idleFor(1_000)

        val launches = drainStandByLaunches(app)
        assertEquals(
            "StandBy must NOT open with the phone lying flat. Launches: ${launches.size}",
            0,
            launches.size
        )
    }

    @Test
    fun bug01_userCanTurnScreenOffWhileStandByIsOpen() {
        feed(9.3f, 0.4f, 3.0f)
        idleFor(1_000)
        assertEquals("precondition: StandBy opens once on a stand", 1, drainStandByLaunches(app).size)

        StandBySessionTracker.isStandByVisible = true
        feed(9.3f, 0.4f, 3.0f, times = 5)
        idleFor(1_000)

        StandBySessionTracker.isStandByVisible = false
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        idleFor(1_000)

        val relaunches = drainStandByLaunches(app)
        assertEquals(
            "After the user turns the screen off, the service must not relaunch StandBy. Relaunches: ${relaunches.size}",
            0,
            relaunches.size
        )
    }

    @Test
    fun bug01b_nextSensorEventAfterPauseMustNotRelaunch() {
        feed(9.3f, 0.4f, 3.0f)
        idleFor(1_000)
        drainStandByLaunches(app)

        StandBySessionTracker.isStandByVisible = true
        idleFor(500)
        StandBySessionTracker.isStandByVisible = false
        feed(9.3f, 0.4f, 3.0f, times = 5)
        idleFor(1_000)

        val relaunches = drainStandByLaunches(app)
        assertEquals(
            "A plain sensor event after onPause must not relaunch StandBy. Relaunches: ${relaunches.size}",
            0,
            relaunches.size
        )
    }

    @Test
    fun bug06_userLeavingViaHomeMustNotRelaunchWhenOnlyWhenLockedDisabled() {
        runBlocking { StandByPreferencesRepository(app).setOnlyWhenLocked(false) }
        idle()
        shadowOf(app.getSystemService(PowerManager::class.java)).setIsInteractive(true)

        feed(9.3f, 0.4f, 3.0f)
        idleFor(1_000)
        assertEquals(1, drainStandByLaunches(app).size)

        // User presses Home -> StandBy pauses and sets manual dismiss latch
        StandBySessionTracker.isStandByVisible = false
        StandBySessionTracker.onManuallyDismissed()
        feed(9.3f, 0.4f, 3.0f, times = 10)
        idleFor(1_500)

        assertEquals(0, drainStandByLaunches(app).size)
    }

    @Test
    fun bug05_chargingWakeLockIsKeptAfterEightHoursOnCharger() {
        val field = StandByMonitorService::class.java
            .getDeclaredField("chargingPartialWakeLock")
            .apply { isAccessible = true }
        val initial = field.get(service) as PowerManager.WakeLock?
        assertTrue("precondition: wake lock held while charging", initial?.isHeld == true)

        idleFor(8L * 60 * 60 * 1000 + 60_000)
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(chargingIntent())
        idle()

        val current = field.get(service) as PowerManager.WakeLock?
        assertTrue(
            "Still on the charger after 8h: wake lock must be renewed. isHeld=${current?.isHeld}",
            current?.isHeld == true
        )
    }
}
