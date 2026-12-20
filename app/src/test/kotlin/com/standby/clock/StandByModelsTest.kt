package com.standby.clock

import com.standby.clock.data.ChargeType
import com.standby.clock.data.DeviceSensorState
import com.standby.clock.data.NightModeOption
import com.standby.clock.data.StandByPalettes
import com.standby.clock.data.StandByPreferences
import com.standby.clock.engine.StandBySessionTracker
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

class StandByModelsTest {

    @Before
    fun resetSessionTracker() {
        StandBySessionTracker.isStandByVisible = false
        StandBySessionTracker.resetDismissLatch()
        StandBySessionTracker.registerPortraitResetListener(null)
    }

    @Test
    fun shouldTriggerStandBy_onlyWhenChargingLandscapeAndProppedUp() {
        val flatChargingLandscape = DeviceSensorState(
            isCharging = true,
            chargeType = ChargeType.AC,
            isLandscape = true,
            isProppedUp = false
        )
        assertFalse(flatChargingLandscape.shouldTriggerStandBy)

        val uprightNotCharging = DeviceSensorState(
            isCharging = false,
            chargeType = ChargeType.NONE,
            isLandscape = true,
            isProppedUp = true
        )
        assertFalse(uprightNotCharging.shouldTriggerStandBy)

        val uprightPortraitCharging = DeviceSensorState(
            isCharging = true,
            chargeType = ChargeType.WIRELESS,
            isLandscape = false,
            isProppedUp = true
        )
        assertFalse(uprightPortraitCharging.shouldTriggerStandBy)

        val validStandBy = DeviceSensorState(
            isCharging = true,
            chargeType = ChargeType.WIRELESS,
            isLandscape = true,
            isProppedUp = true,
            tiltAngleDegrees = 68
        )
        assertTrue(validStandBy.isStandByPosition)
        assertTrue(validStandBy.shouldTriggerStandBy)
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
    fun defaultPreferences_preserveUserColorAndPreventVideoInterruption() {
        val defaults = StandByPreferences()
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
}
