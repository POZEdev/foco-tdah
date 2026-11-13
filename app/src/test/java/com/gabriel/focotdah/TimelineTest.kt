package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Timeline
import com.gabriel.focotdah.domain.Todo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineTest {
    private val todos = listOf(Todo("a", "Inglês", 20, ""), Todo("b", "Piano", 10, ""))
    private val base = Timeline.base(true, 17)

    @Test fun beforeWorkEndsSuggestsFromFiveThirty() {
        val n = Timeline.night(14 * 60, base, todos, null)
        val tasks = n.slots.filter { !it.anchor }
        assertEquals("17:30", Timeline.clock(tasks[0].start))
        assertEquals("18:00", Timeline.clock(tasks[1].start))
        assertFalse(tasks.any { it.shifted || it.current })
        assertEquals(290, n.free)
        assertEquals(290, n.plannedFree)
        assertEquals(listOf("Inglês", "Piano", "Fim de dia", "Dormir"), n.slots.map { it.title })
    }

    @Test fun lateStartCascades() {
        val n = Timeline.night(18 * 60 + 7, base, todos, null)
        val tasks = n.slots.filter { !it.anchor }
        assertEquals("18:10", Timeline.clock(tasks[0].start))
        assertEquals("17:30", Timeline.clock(tasks[0].planned))
        assertTrue(tasks[0].shifted)
        assertTrue(tasks[0].current)
        assertEquals("18:40", Timeline.clock(tasks[1].start))
        assertEquals("18:00", Timeline.clock(tasks[1].planned))
        assertEquals(250, n.free)
        assertEquals(290, n.plannedFree)
    }

    @Test fun activeTaskIsCurrent() {
        val n = Timeline.night(18 * 60, base, todos, "b")
        assertTrue(n.slots.first { it.id == "b" }.current)
        assertFalse(n.slots.first { it.id == "a" }.current)
    }

    @Test fun tooMuchPassesSleep() {
        val big = listOf(Todo("x", "Longa", 300, ""), Todo("y", "Outra", 300, ""))
        val n = Timeline.night(14 * 60, base, big, null)
        assertTrue(n.over)
        assertEquals(0, n.free)
    }

    @Test fun formats() {
        assertEquals("2h55", Timeline.dur(175))
        assertEquals("2h05", Timeline.dur(125))
        assertEquals("2h", Timeline.dur(120))
        assertEquals("45 min", Timeline.dur(45))
        assertEquals("09:00", Timeline.clock(Timeline.base(false, 17)))
    }
}
