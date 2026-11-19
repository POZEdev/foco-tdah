package com.gabriel.focotdah.domain

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertTrue
import org.junit.Test

class UsageReportExtrasTest {
    private val zone = ZoneId.of("UTC")
    private fun ms(s: String) = Instant.parse(s).toEpochMilli()

    @Test fun reportHasPerDayAndFirstLastUse() {
        val uses = listOf(
            Use("com.whatsapp", ms("2026-11-18T08:00:00Z"), ms("2026-11-18T08:10:00Z")),
            Use("com.x", ms("2026-11-18T09:00:00Z"), ms("2026-11-18T09:30:00Z")),
            Use("com.whatsapp", ms("2026-11-17T10:00:00Z"), ms("2026-11-17T10:05:00Z"))
        )
        val text = UsageReport.build(uses, emptyList(), ms("2026-11-18T12:00:00Z"), zone, 8, 17, { it })
        assertTrue(text, text.contains("POR DIA (7 dias)"))
        assertTrue(text, text.contains("qua 18/11"))
        assertTrue(text, text.contains("ter 17/11"))
        assertTrue(text, text.contains("Primeiro uso hoje: 08h00 · último: 09h30"))
        assertTrue(text, text.contains("WhatsApp 1 aberturas"))
    }
}
