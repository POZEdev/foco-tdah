package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Countdown
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class CountdownTest {
    @Test fun days() {
        assertEquals(16, Countdown.daysUntil(LocalDate.of(2026, 11, 12), LocalDate.of(2026, 11, 28)))
    }

    @Test fun text() {
        assertEquals("amanhã: x", Countdown.until("x", LocalDate.of(2026, 11, 27), LocalDate.of(2026, 11, 28)))
        assertEquals("", Countdown.until("x", LocalDate.of(2026, 11, 29), LocalDate.of(2026, 11, 28)))
    }

    @Test fun age() {
        val b = LocalDate.of(2026, 12, 1)
        assertEquals("", Countdown.age(b, LocalDate.of(2026, 11, 30)))
        assertEquals("3 dias", Countdown.age(b, LocalDate.of(2026, 12, 4)))
        assertEquals("2 semanas e 1 dia", Countdown.age(b, LocalDate.of(2026, 12, 16)))
    }
}
