package com.standby.clock

import com.standby.clock.data.ChargeType
import com.standby.clock.data.ClockStyle
import com.standby.clock.data.DeviceSensorState
import com.standby.clock.data.NightModeOption
import com.standby.clock.data.PhotoFraming
import com.standby.clock.data.PhotoFramingPreset
import com.standby.clock.data.StandByPalettes
import com.standby.clock.data.StandByPreferences
import com.standby.clock.data.WeatherConditionKind
import com.standby.clock.data.WeatherRepository
import com.standby.clock.data.WidgetType
import com.standby.clock.engine.LiveAlertItem
import com.standby.clock.engine.NowPlayingState
import com.standby.clock.engine.OrientationClassifier
import com.standby.clock.engine.StandByMediaAndAlertsHub
import com.standby.clock.engine.StandBySessionTracker
import com.standby.clock.engine.StandByToolsEngine
import com.standby.clock.ui.standby.formatAmPm
import com.standby.clock.ui.standby.formatHours
import com.standby.clock.ui.standby.formatMinutes
import com.standby.clock.ui.standby.formatSeconds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDateTime
import kotlin.math.abs

class StandByModelsTest {

    @Before
    fun resetSessionTracker() {
        StandBySessionTracker.isStandByVisible = false
        StandBySessionTracker.isMainAppForeground = false
        StandBySessionTracker.resetDismissLatch()
        StandBySessionTracker.registerPortraitResetListener(null)
    }

    @Test
    fun orientationClassifier_rejectsFlatTableAndAcceptsStandAndTablets() {
        // Phone lying flat on table with small camera bump tilt (BUG-02)
        val flat = OrientationClassifier.classify(x = 0.25f, y = 0.08f, z = 9.79f)
        assertFalse(flat.isLandscape)
        assertFalse(flat.isProppedUp)

        // Phone propped on a landscape desk stand
        val stand = OrientationClassifier.classify(x = 9.3f, y = 0.4f, z = 3.0f)
        assertTrue(stand.isLandscape)
        assertTrue(stand.isProppedUp)
        assertFalse(stand.isClearlyPortrait)

        // Phone upright in portrait
        val portrait = OrientationClassifier.classify(x = 0.3f, y = 9.4f, z = 2.6f)
        assertFalse(portrait.isLandscape)
        assertTrue(portrait.isClearlyPortrait)

        // Naturally-landscape tablet propped up horizontally (y ≈ 9.3, COMP-01)
        val tabletLandscape = OrientationClassifier.classify(
            x = 0.4f,
            y = 9.3f,
            z = 3.0f,
            isNaturallyLandscapeDevice = true
        )
        assertTrue(tabletLandscape.isLandscape)
        assertTrue(tabletLandscape.isProppedUp)
    }

    @Test
    fun shouldTriggerStandBy_onlyWhenOrientationReadChargingLandscapeAndProppedUp() {
        val noReadingYet = DeviceSensorState(
            isCharging = true,
            isLandscape = true,
            isProppedUp = true,
            hasOrientationReading = false
        )
        assertFalse(noReadingYet.shouldTriggerStandBy)

        val validStandBy = DeviceSensorState(
            isCharging = true,
            chargeType = ChargeType.WIRELESS,
            isLandscape = true,
            isProppedUp = true,
            tiltAngleDegrees = 68,
            hasOrientationReading = true
        )
        assertTrue(validStandBy.isStandByPosition)
        assertTrue(validStandBy.shouldTriggerStandBy)
    }

    @Test
    fun toolsEngine_monotonicClockHasZeroDriftOverOneHour() {
        // BUG-07 acceptance: fake clock advances 1 full hour -> error < 50 ms
        var fakeElapsedMs = 10_000L
        val engine = StandByToolsEngine(clockMs = { fakeElapsedMs })

        engine.toggleStopwatch()
        engine.adjustTimerMinutes(35) // 60 min total
        engine.toggleTimer()

        val oneHourMs = 60L * 60L * 1_000L
        fakeElapsedMs += oneHourMs
        val snap = engine.refresh()

        assertTrue(abs(snap.stopwatchMillis - oneHourMs) < 50L)
        assertEquals(0, snap.timerRemainingSeconds)
        assertFalse(snap.isTimerRunning)
        assertTrue(snap.isStopwatchRunning)
    }

    @Test
    fun timeFormatting_supports24hAnd12hWithZeroPadding() {
        val midnight = LocalDateTime.of(2026, 12, 20, 0, 5, 9)
        assertEquals("00", midnight.formatHours(use24Hour = true))
        assertEquals("12", midnight.formatHours(use24Hour = false))
        assertEquals("05", midnight.formatMinutes())
        assertEquals("09", midnight.formatSeconds())
        assertEquals("AM", midnight.formatAmPm())

        val evening = LocalDateTime.of(2026, 12, 20, 21, 45, 0)
        assertEquals("21", evening.formatHours(use24Hour = true))
        assertEquals("09", evening.formatHours(use24Hour = false))
        assertEquals("PM", evening.formatAmPm())
    }

    @Test
    fun accentPalette_fallsBackGracefullyOnUnknownId() {
        val fallback = StandByPalettes.byId("nonexistent")
        assertEquals("coral", fallback.id)
        assertEquals("ocean", StandByPalettes.byId("ocean").id)
        assertEquals(7, StandByPalettes.all.size)
    }

    @Test
    fun defaultPreferences_enforceLockscreenPrivacyAndPreserveUserColor() {
        val defaults = StandByPreferences()
        assertFalse("Personal photos must be hidden on locked screen by default (SEC-01)", defaults.showPhotosWhenLocked)
        assertTrue("Alert contents must be hidden on locked screen by default", defaults.hideAlertContentWhenLocked)
        assertFalse("Red tint should be opt-in by default", defaults.redTintInNightMode)
        assertTrue("Should only auto-trigger when locked by default", defaults.onlyWhenLocked)
        assertTrue("Should auto-exit on unplug or portrait by default", defaults.autoExitOnUnplugOrPortrait)
        assertTrue("OLED burn-in protection should be enabled by default", defaults.oledBurnInProtection)
        assertEquals(NightModeOption.AUTO, defaults.nightModeOption)
    }

    @Test
    fun sessionTracker_manualDismissSetsLatchAndPortraitAutoExitResetsAndNotifies() {
        var resetCallbackFired = false
        StandBySessionTracker.registerPortraitResetListener {
            resetCallbackFired = true
        }

        StandBySessionTracker.onManuallyDismissed()
        assertTrue(StandBySessionTracker.dismissedWhileChargingLandscape)

        StandBySessionTracker.onAutoExitedToPortrait()
        assertFalse(StandBySessionTracker.dismissedWhileChargingLandscape)
        assertTrue(resetCallbackFired)
    }

    @Test
    fun weatherWmoMapping_returnsLocalizedLabelsAndKinds() {
        val (clearDayLabel, clearDayKind) = WeatherRepository.mapWmoWeatherCode(0, isDay = true)
        assertEquals("Céu limpo", clearDayLabel)
        assertEquals(WeatherConditionKind.CLEAR_DAY, clearDayKind)

        val (rainLabel, rainKind) = WeatherRepository.mapWmoWeatherCode(63, isDay = true)
        assertEquals("Chuva", rainLabel)
        assertEquals(WeatherConditionKind.RAIN, rainKind)

        val (stormLabel, stormKind) = WeatherRepository.mapWmoWeatherCode(95, isDay = false)
        assertEquals("Tempestade", stormLabel)
        assertEquals(WeatherConditionKind.STORM, stormKind)
    }

    @Test
    fun mediaAndAlertsHub_updatesAndClearsLiveState() {
        StandByMediaAndAlertsHub.setListenerConnected(true)
        StandByMediaAndAlertsHub.updateNowPlaying(
            NowPlayingState(
                hasActiveSession = true,
                title = "Blinding Lights",
                artist = "The Weeknd",
                appName = "Spotify",
                isPlaying = true
            )
        )
        assertTrue(StandByMediaAndAlertsHub.nowPlaying.value.isPlaying)
        assertEquals("Spotify", StandByMediaAndAlertsHub.nowPlaying.value.appName)

        StandByMediaAndAlertsHub.postLiveAlert(
            LiveAlertItem(id = "1", appName = "WhatsApp", title = "Ana", message = "Oi!")
        )
        assertEquals("WhatsApp", StandByMediaAndAlertsHub.latestAlert.value?.appName)

        StandByMediaAndAlertsHub.dismissCurrentAlert()
        assertEquals(null, StandByMediaAndAlertsHub.latestAlert.value)

        StandByMediaAndAlertsHub.setListenerConnected(false)
        assertFalse(StandByMediaAndAlertsHub.nowPlaying.value.hasActiveSession)
    }

    @Test
    fun defaultStacks_andTenClockFaces_areValid() {
        val prefs = StandByPreferences()
        assertTrue(WidgetType.NOW_PLAYING in prefs.leftWidgetOrder)
        assertTrue(WidgetType.WEATHER in prefs.rightWidgetOrder)
        assertEquals(10, ClockStyle.entries.size)
        assertEquals(10, ClockStyle.entries.map { it.displayName }.distinct().size)
        assertTrue(ClockStyle.entries.all { it.subtitle.isNotBlank() })
    }

    @Test
    fun photoFramingPresets_areMutuallyExclusiveAndAutoZoomHorizontalPan() {
        val start = PhotoFraming()

        val bottom = PhotoFramingPreset.BOTTOM.applyTo(start)
        assertEquals(PhotoFramingPreset.BOTTOM, PhotoFramingPreset.match(bottom))
        assertEquals(0f, bottom.biasX)
        assertEquals(1f, bottom.biasY)

        // Switching from Base -> Esquerda must clear biasY (no dual selection) and apply horizontal zoom
        val left = PhotoFramingPreset.LEFT.applyTo(bottom)
        assertEquals(PhotoFramingPreset.LEFT, PhotoFramingPreset.match(left))
        assertEquals(-1f, left.biasX)
        assertEquals(0f, left.biasY)
        assertTrue("Esquerda must zoom >= 1.45x so horizontal pan visibly works in 16:9", left.zoom >= 1.45f)

        val right = PhotoFramingPreset.RIGHT.applyTo(left)
        assertEquals(PhotoFramingPreset.RIGHT, PhotoFramingPreset.match(right))
        assertEquals(1f, right.biasX)
        assertEquals(0f, right.biasY)
        assertTrue(right.zoom >= 1.45f)

        // Centro resets position and zoom
        val center = PhotoFramingPreset.CENTER.applyTo(right)
        assertEquals(PhotoFramingPreset.CENTER, PhotoFramingPreset.match(center))
        assertEquals(0f, center.biasX)
        assertEquals(0f, center.biasY)
        assertEquals(1f, center.zoom)
    }
}
