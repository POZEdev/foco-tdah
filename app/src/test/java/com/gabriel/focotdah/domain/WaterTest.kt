package com.gabriel.focotdah.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WaterTest {
    @Test fun greetingByHour() {
        assertEquals("Bom dia", Water.greeting(8))
        assertEquals("Boa tarde", Water.greeting(12))
        assertEquals("Boa noite", Water.greeting(18))
    }

    @Test fun formatsMlAndLiters() {
        assertEquals("640 ml", Water.fmt(640))
        assertEquals("1,4 L", Water.fmt(1360))
        assertEquals("2,0 L", Water.fmt(2000))
    }

    @Test fun messageBelowGoal() {
        val m = Water.message(15, 640)
        assertTrue(m.contains("Boa tarde"))
        assertTrue(m.contains("Você bebeu 640 ml"))
        assertTrue(m.contains("Faltam 1,4 L"))
    }

    @Test fun messageGoalReached() {
        val m = Water.message(9, 2160)
        assertTrue(m.contains("meta batida"))
        assertFalse(m.contains("Faltam"))
    }

    @Test fun askEveryThirtyMinutes() {
        assertFalse(Water.shouldAsk(1_000_000L + 29 * 60_000L, 1_000_000L))
        assertTrue(Water.shouldAsk(1_000_000L + 30 * 60_000L, 1_000_000L))
    }

    @Test fun hourlyOncePerHourInDay() {
        assertTrue(Water.hourlyDue(10, 2, -1L, 100L))
        assertFalse(Water.hourlyDue(10, 2, 100L * 24 + 10, 100L))
        assertFalse(Water.hourlyDue(10, 30, -1L, 100L))
        assertFalse(Water.hourlyDue(7, 0, -1L, 100L))
        assertFalse(Water.hourlyDue(22, 0, -1L, 100L))
    }
}
