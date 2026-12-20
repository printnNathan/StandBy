package com.standby.clock.repro

import android.app.Application
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.standby.clock.data.NightModeOption
import com.standby.clock.repro.ReproSupport.chargingIntent
import com.standby.clock.repro.ReproSupport.event
import com.standby.clock.repro.ReproSupport.idle
import com.standby.clock.repro.ReproSupport.idleFor
import com.standby.clock.ui.StandByViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSensor

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36])
class ViewModelReproTest {

    private lateinit var app: Application
    private lateinit var sensorManager: SensorManager
    private val accel: Sensor = ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER)
    private val light: Sensor = ShadowSensor.newInstance(Sensor.TYPE_LIGHT)
    private val scope = CoroutineScope(Dispatchers.Main.immediate + Job())

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(chargingIntent())
        sensorManager = app.getSystemService(SensorManager::class.java)
        shadowOf(sensorManager).addSensor(accel)
        shadowOf(sensorManager).addSensor(light)
    }

    @After
    fun tearDown() {
        scope.cancel()
    }

    private fun activeViewModel(): StandByViewModel {
        val vm = StandByViewModel(app)
        scope.launch { vm.uiState.collect { } }
        idle()
        return vm
    }

    @Test
    fun bug02b_sensorMonitorDoesNotReportLandscapeWhenFlat() {
        val vm = activeViewModel()
        repeat(15) {
            shadowOf(sensorManager).sendSensorEventToListeners(event(accel, 0.25f, 0.08f, 9.79f))
            idleFor(70)
        }
        assertFalse(
            "Phone lying flat must not count as landscape. isLandscape=${vm.uiState.value.sensors.isLandscape}",
            vm.uiState.value.sensors.isLandscape
        )
    }

    @Test
    fun perf02_nightModeEngagesInDarkRoomWithNormalSensorNoise() {
        val vm = activeViewModel()
        assertEquals(NightModeOption.AUTO, vm.uiState.value.preferences.nightModeOption)

        repeat(20) { i ->
            val lux = if (i % 2 == 0) 4.0f else 4.5f
            shadowOf(sensorManager).sendSensorEventToListeners(event(light, lux, 0f, 0f))
            idleFor(1_000)
        }
        assertTrue(
            "20 s below the lux threshold must engage night dimming despite minor sensor noise",
            vm.uiState.value.isDarkDimActive
        )
    }

    @Test
    fun sec02_clearPhotosReleasesPersistedUriGrants() {
        val vm = StandByViewModel(app)
        val uris = (1..3).map {
            Uri.parse("content://media/picker/0/com.android.providers.media.photopicker/media/$it")
        }
        // Simulate persisted grants held by the app (from fallback or previous app version)
        uris.forEach { uri ->
            app.contentResolver.takePersistableUriPermission(
                uri,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
        runBlocking { vm.savePickedPhotos(uris).join() }
        idle()
        val granted = app.contentResolver.persistedUriPermissions.map { it.uri }
        assertTrue("precondition: URIs were persisted (got $granted)", granted.containsAll(uris))

        runBlocking { vm.clearPhotos().join() }
        idle()
        val stillGranted = app.contentResolver.persistedUriPermissions.map { it.uri }.filter { it in uris }
        assertTrue(
            "After clearPhotos() the app must not hold persistent read access to: $stillGranted",
            stillGranted.isEmpty()
        )
    }

    @Test
    fun control_nightModeEngagesWithSteadyLux() {
        val vm = activeViewModel()
        shadowOf(sensorManager).sendSensorEventToListeners(event(light, 4.0f, 0f, 0f))
        idleFor(3_000)
        assertTrue("steady 4 lux for 3 s should dim", vm.uiState.value.isDarkDimActive)
    }
}
