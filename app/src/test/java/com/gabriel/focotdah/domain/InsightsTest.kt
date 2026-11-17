package com.gabriel.focotdah.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsTest {
    private fun s(app: String, planned: Int, actual: Int, at: Long = 0L) = UsedSession(app, planned, actual, at)

    @Test fun warnsWhenUsuallyOverTime() {
        val all = listOf(s("YouTube", 10, 25), s("YouTube", 10, 22), s("YouTube", 10, 30))
        val msg = Insights.onStart(all, "YouTube", 1_000L)!!
        assertTrue(msg.contains("passou do combinado"))
    }

    @Test fun warnsAboutTimeToday() {
        val all = listOf(s("Instagram", 0, 20, 5_000L), s("Instagram", 0, 15, 6_000L))
        val msg = Insights.onStart(all, "Instagram", 1_000L)!!
        assertTrue(msg.contains("35 min"))
    }

    @Test fun warnsAboutManyOpensToday() {
        val all = listOf(s("WhatsApp", 5, 2, 5_000L), s("WhatsApp", 5, 3, 6_000L), s("WhatsApp", 5, 2, 7_000L))
        assertTrue(Insights.onStart(all, "WhatsApp", 1_000L)!!.contains("4ª vez"))
    }

    @Test fun quietWhenNothingToSay() {
        assertNull(Insights.onStart(listOf(s("Spotify", 10, 8, 5_000L)), "Spotify", 1_000L))
        assertNull(Insights.onStart(emptyList(), "Spotify", 1_000L))
    }

    @Test fun finishMessages() {
        assertEquals("Terminou em 6 min dos 10 combinados.", Insights.onFinish(10, 6))
        assertEquals("Passou 7 min do combinado.", Insights.onFinish(10, 17))
        assertNull(Insights.onFinish(10, 12))
        assertNull(Insights.onFinish(0, 12))
    }
}
