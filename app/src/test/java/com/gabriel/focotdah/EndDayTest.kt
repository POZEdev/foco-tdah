package com.gabriel.focotdah

import com.gabriel.focotdah.domain.DoneEntry
import com.gabriel.focotdah.domain.EndDay
import com.gabriel.focotdah.domain.Todo
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EndDayTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val day = LocalDate.of(2026, 11, 13)
    private fun ms(h: Int): Long = day.atTime(h, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun onlyTodayCounts() {
        val todos = listOf(Todo("a", "Inglês", 15, ""), Todo("b", "Piano", 10, ""))
        val log = listOf(
            DoneEntry("b", ms(19), 10),
            DoneEntry("a", ms(8), 15),
            DoneEntry("a", ms(8) - 86_400_000L, 15),
            DoneEntry("x", ms(12), 5)
        )
        val lines = EndDay.doneOn(log, todos, day, zone)
        assertEquals(listOf("Inglês", "Tarefa concluída", "Piano"), lines.map { it.title })
        assertEquals(30, EndDay.totalMinutes(lines))
    }

    @Test fun headlineAndCard() {
        assertEquals("Hoje você fez 3 coisas", EndDay.headline(3))
        assertEquals("Hoje você fez 1 coisa", EndDay.headline(1))
        assertTrue(EndDay.showCard(20, false, false))
        assertFalse(EndDay.showCard(19, false, false))
        assertFalse(EndDay.showCard(22, true, false))
        assertFalse(EndDay.showCard(22, false, true))
    }
}
