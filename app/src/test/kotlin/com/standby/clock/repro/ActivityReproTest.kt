package com.standby.clock.repro

import android.app.Application
import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.standby.clock.MainActivity
import com.standby.clock.StandByActivity
import com.standby.clock.data.StandByPreferencesRepository
import com.standby.clock.engine.StandByMonitorService
import com.standby.clock.engine.StandBySessionTracker
import com.standby.clock.repro.ReproSupport.chargingIntent
import com.standby.clock.repro.ReproSupport.idle
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowChoreographer
import org.robolectric.shadows.ShadowSettings
import java.time.Duration

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w800dp-h360dp-land")
class ActivityReproTest {

    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        ShadowChoreographer.setPaused(true)
        ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
        StandBySessionTracker.isStandByVisible = false
        StandBySessionTracker.isMainAppForeground = false
        StandBySessionTracker.resetDismissLatch()
        @Suppress("DEPRECATION")
        app.sendStickyBroadcast(chargingIntent())
    }

    private fun pumpRealTime(totalMs: Long, stopWhen: () -> Boolean = { false }) {
        val end = System.currentTimeMillis() + totalMs
        while (System.currentTimeMillis() < end && !stopWhen()) {
            Thread.sleep(20)
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(20))
        }
    }

    @Test
    fun bug03_autoLaunchedStandByMustNotCloseBeforeFirstOrientationReading() {
        val intent = Intent(app, StandByActivity::class.java)
            .putExtra(StandByActivity.EXTRA_AUTO_LAUNCHED, true)
            .putExtra(StandByActivity.EXTRA_INITIAL_ORIENTATION, ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        val controller = Robolectric.buildActivity(StandByActivity::class.java, intent).setup()
        val activity = controller.get()

        pumpRealTime(2_500) { activity.isFinishing }

        assertFalse(
            "Auto-launched StandBy closed itself before any orientation reading arrived",
            activity.isFinishing
        )
    }

    @Test
    fun bug13_mainActivityDoesNotStartMonitorWhenUserDisabledIt() {
        runBlocking { StandByPreferencesRepository(app).setBackgroundAutoTriggerEnabled(false) }
        ShadowSettings.setCanDrawOverlays(true)

        Robolectric.buildActivity(MainActivity::class.java).setup()
        idle()

        var started: Intent? = shadowOf(app).nextStartedService
        while (started != null && started.component?.className != StandByMonitorService::class.java.name) {
            started = shadowOf(app).nextStartedService
        }
        assertNull(
            "MainActivity.onResume started StandByMonitorService although the user disabled it",
            started
        )
    }
}
