package com.gabriel.focotdah

import com.gabriel.focotdah.domain.DoneEntry
import com.gabriel.focotdah.domain.GoalEntry
import com.gabriel.focotdah.domain.History
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val fri = LocalDate.of(2026, 11, 13)
    private fun ms(d: LocalDate, h: Int, m: Int = 0): Long = d.atTime(h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun weeksStartOnMonday() {
        assertEquals(LocalDate.of(2026, 11, 9), History.weekStart(fri, 0))
        assertEquals(LocalDate.of(2026, 11, 2), History.weekStart(fri, 1))
        assertEquals(LocalDate.of(2026, 11, 9), History.weekStart(LocalDate.of(2026, 11, 9), 0))
    }

    @Test fun perDayAndOnDay() {
        val thu = LocalDate.of(2026, 11, 12)
        val log = listOf(
            DoneEntry("a", ms(thu, 19), 20, "Inglês"),
            DoneEntry("b", ms(thu, 18), 20),
            DoneEntry("c", ms(LocalDate.of(2026, 11, 5), 18), 30)
        )
        val per = History.perDay(log, History.weekStart(fri, 0), zone)
        assertEquals(40, per[3])
        assertEquals(40, per.sum())
        assertEquals(listOf("b", "a"), History.onDay(log, thu, zone).map { it.id })
        assertEquals(1, History.weeksBack(log, fri, zone))
    }

    @Test fun heatUsesStartHour() {
        val log = listOf(DoneEntry("a", ms(fri, 19, 10), 20))
        val grid = History.heat(log, fri, 4, zone)
        assertEquals(20, grid[4][18])
        assertEquals(18, History.peakHour(grid))
    }

    @Test fun goalTime() {
        val s = ms(fri, 18, 49)
        val open = GoalEntry(s, "yt", "YouTube", "igreja", 10)
        assertEquals(6, History.used(open, s + 6 * 60_000L))
        assertEquals(10, History.used(open, s + 60 * 60_000L))
        assertFalse(History.over(open, s + 6 * 60_000L))
        val ext = open.copy(extra = 10, end = s + 24 * 60_000L)
        assertEquals(24, History.used(ext, s + 90 * 60_000L))
        assertTrue(History.over(ext, s))
    }
}
