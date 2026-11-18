package com.gabriel.focotdah.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class UsageReportTest {
    private val z = ZoneId.of("UTC")
    private fun ms(y: Int, mo: Int, d: Int, h: Int, mi: Int) = ZonedDateTime.of(y, mo, d, h, mi, 0, 0, z).toInstant().toEpochMilli()

    @Test fun opensMergeCloseUses() {
        val a = Use("w", ms(2026, 11, 17, 9, 0), ms(2026, 11, 17, 9, 5))
        val b = Use("w", ms(2026, 11, 17, 9, 5) + 20_000, ms(2026, 11, 17, 9, 8))
        val c = Use("w", ms(2026, 11, 17, 10, 0), ms(2026, 11, 17, 10, 2))
        assertEquals(2, UsageReport.opens(listOf(c, a, b)))
    }

    @Test fun splitCrossesHourAndWork() {
        // terça 16:30 até 17:30: 30 min dentro do expediente, 30 fora
        val u = Use("w", ms(2026, 11, 17, 16, 30), ms(2026, 11, 17, 17, 30))
        val s = UsageReport.split(listOf(u), z, 8, 17)
        assertEquals(60 * 60_000L, s.totalMs)
        assertEquals(30 * 60_000L, s.workMs)
        assertEquals(30 * 60_000L, s.byHour[16])
        assertEquals(30 * 60_000L, s.byHour[17])
    }

    @Test fun weekendIsNotWork() {
        val u = Use("w", ms(2026, 11, 21, 10, 0), ms(2026, 11, 21, 11, 0)) // sábado
        assertEquals(0L, UsageReport.split(listOf(u), z, 8, 17).workMs)
    }

    @Test fun clipCutsEdges() {
        val u = Use("w", 100, 500)
        val r = UsageReport.clip(listOf(u), 200, 300)
        assertEquals(1, r.size)
        assertEquals(200L, r[0].startMs)
        assertEquals(300L, r[0].endMs)
        assertTrue(UsageReport.clip(listOf(u), 600, 700).isEmpty())
    }

    @Test fun fmtShowsHours() {
        assertEquals("45 min", UsageReport.fmt(45 * 60_000L))
        assertEquals("2h05", UsageReport.fmt(125 * 60_000L))
    }

    @Test fun buildMentionsWhatsapp() {
        val now = ms(2026, 11, 17, 18, 0)
        val u = Use("com.whatsapp", ms(2026, 11, 17, 9, 0), ms(2026, 11, 17, 9, 10))
        val t = UsageReport.build(listOf(u), emptyList(), now, z, 8, 17, { "WhatsApp" })
        assertTrue(t.contains("WhatsApp: 1 aberturas, 10 min, dentro do expediente 10 min (100%)"))
        assertTrue(t.contains("HOJE"))
    }

    @Test fun buildEmptyAsksPermission() {
        val t = UsageReport.build(emptyList(), emptyList(), 0L, z, 8, 17, { it })
        assertTrue(t.contains("Acesso ao uso"))
    }
}
