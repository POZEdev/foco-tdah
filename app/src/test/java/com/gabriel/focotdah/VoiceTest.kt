package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Said
import com.gabriel.focotdah.domain.Voice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceTest {
    private val apps = listOf(
        Pair("yt", "YouTube"), Pair("ml", "Mercado Livre"), Pair("wa", "WhatsApp"), Pair("cl", "Claude")
    )

    @Test fun ideaGoesToTheBulb() {
        assertEquals(Said.Idea("perguntar ao avô sobre o forro"), Voice.parse("Ideia, perguntar ao avô sobre o forro", apps))
        assertEquals(Said.Idea("comprar fralda"), Voice.parse("anota comprar fralda", apps))
    }

    @Test fun appAndPurpose() {
        assertEquals(Said.App("yt", "ver o culto de hoje", false), Voice.parse("YouTube, ver o culto de hoje", apps))
        assertEquals(Said.App("ml", "comprar torneira do chuveiro", false),
            Voice.parse("abrir o Mercado Livre pra comprar torneira do chuveiro", apps))
        assertEquals(Said.App("wa", "responder a Ana", false), Voice.parse("WhatsApp responder a Ana", apps))
    }

    @Test fun justOpenAndOnlyApp() {
        assertEquals(Said.App("yt", "", true), Voice.parse("YouTube, só abrir", apps))
        assertEquals(Said.App("cl", "", false), Voice.parse("Claude", apps))
    }

    @Test fun unknown() {
        assertTrue(Voice.parse("bom dia", apps) is Said.Unknown)
    }

    @Test fun searchDropsActionWords() {
        assertEquals("culto de hoje", Voice.query("ver o culto de hoje"))
        assertEquals("torneira do chuveiro", Voice.query("comprar torneira do chuveiro"))
        assertEquals("ver", Voice.query("ver"))
    }
}
