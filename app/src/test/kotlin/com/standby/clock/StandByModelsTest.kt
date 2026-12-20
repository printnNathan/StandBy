package com.standby.clock

import com.standby.clock.data.ChargeType
import com.standby.clock.data.DeviceSensorState
import com.standby.clock.data.StandByPalettes
import com.standby.clock.ui.standby.formatAmPm
import com.standby.clock.ui.standby.formatHours
import com.standby.clock.ui.standby.formatMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class StandByModelsTest {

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
    fun timeFormatting_supports24hAnd12h() {
        val midnight = LocalDateTime.of(2026, 12, 20, 0, 5, 9)
        assertEquals("00", midnight.formatHours(use24Hour = true))
        assertEquals("12", midnight.formatHours(use24Hour = false))
        assertEquals("05", midnight.formatMinutes())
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
    }
}
