package com.gabriel.focotdah

import com.gabriel.focotdah.domain.DoneEntry
import com.gabriel.focotdah.domain.Planner
import com.gabriel.focotdah.domain.Todo
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeeklyGoalTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val sat = LocalDate.of(2026, 11, 14)
    private fun ms(d: LocalDate): Long = d.atTime(19, 0).atZone(zone).toInstant().toEpochMilli()
    private val ex = Todo("ex", "Exercício", 20, "", timesPerWeek = 3)

    @Test fun showsUntilGoalIsMet() {
        val now = sat.atTime(20, 0)
        val two = listOf(DoneEntry("ex", ms(sat.minusDays(3)), 20), DoneEntry("ex", ms(sat.minusDays(2)), 20))
        assertFalse(Planner.isDone(ex, Planner.stateFrom(two, emptyMap(), now, zone)))
        val three = two + DoneEntry("ex", ms(sat.minusDays(1)), 20)
        assertTrue(Planner.isDone(ex, Planner.stateFrom(three, emptyMap(), now, zone)))
    }

    @Test fun doneTodayHidesForToday() {
        val now = sat.atTime(20, 0)
        val one = listOf(DoneEntry("ex", ms(sat), 20))
        assertTrue(Planner.isDone(ex, Planner.stateFrom(one, emptyMap(), now, zone)))
        assertFalse(Planner.isDone(ex, Planner.stateFrom(one, emptyMap(), sat.plusDays(1).atTime(20, 0), zone)))
    }
}
