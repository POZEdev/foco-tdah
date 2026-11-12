package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Defaults
import com.gabriel.focotdah.domain.Planner
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertTrue
import org.junit.Test

class AfterWorkTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val thursdayMorning = LocalDateTime.of(2026, 11, 12, 11, 30)

    private fun ms(t: LocalDateTime): Long = t.atZone(zone).toInstant().toEpochMilli()

    @Test
    fun offWorkTasksAreHeldDuringWork() {
        val st = Planner.stateFrom(emptyList(), emptyMap(), thursdayMorning, zone)
        val later = Planner.afterWork(Defaults.todos(), thursdayMorning, st, ms(thursdayMorning), true)
        assertTrue(later.any { it.id == "ingles" })
        assertTrue(later.none { it.id == "valdilene" })
    }

    @Test
    fun nothingIsHeldOutsideWork() {
        val st = Planner.stateFrom(emptyList(), emptyMap(), thursdayMorning, zone)
        val later = Planner.afterWork(Defaults.todos(), thursdayMorning, st, ms(thursdayMorning), false)
        assertTrue(later.isEmpty())
    }
}
