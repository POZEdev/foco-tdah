package com.gabriel.focotdah.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyTest {
    @Test fun defaultTextExistsForEveryone() {
        for (p in Family.ALL) {
            assertTrue(Family.defaultText(p.key).startsWith("Bom dia"))
        }
        assertTrue(Family.defaultText("mae").contains("mãe"))
    }

    @Test fun customTextWinsWhenFilled() {
        assertEquals("Oi!", Family.textFor("pai", "  Oi! "))
        assertEquals(Family.defaultText("pai"), Family.textFor("pai", "   "))
    }

    @Test fun brotherIsMatched() {
        assertTrue(Family.matches("Irmão", "irmao"))
        assertFalse(Family.matches("Irmão", "pai"))
    }

    @Test fun grandparentsAreNotMixed() {
        assertTrue(Family.matches("Avô", "avom"))
        assertFalse(Family.matches("Avô", "avof"))
        assertTrue(Family.matches("Vó Maria", "avof"))
        assertFalse(Family.matches("Vó Maria", "avom"))
    }

    @Test fun matchesWholeWordsOnly() {
        assertTrue(Family.matches("Mãe", "mae"))
        assertTrue(Family.matches("Papai", "pai"))
        assertFalse(Family.matches("Pairo", "pai"))
        assertFalse(Family.matches("Ana", "mae"))
    }

    @Test fun morningOrder() {
        assertEquals(listOf("mae", "pai", "avom", "avof", "irmao"), Family.MORNING)
        assertEquals("pai e mãe", Family.terms(listOf("pai", "mae")))
    }

    @Test fun windowDueInsideGrace() {
        val w = Family.dueWindow(9 * 60 + 40, 0)
        assertEquals(0, w!!.first)
        assertEquals(listOf("pai", "mae"), w.second.who)
    }

    @Test fun windowNotDueBeforeOrAfter() {
        assertNull(Family.dueWindow(9 * 60 + 29, 0))
        assertNull(Family.dueWindow(10 * 60 + 16, 0))
    }

    @Test fun windowSkippedWhenAlreadyDone() {
        assertNull(Family.dueWindow(11 * 60 + 5, 1 shl 1))
        assertEquals(3, Family.dueWindow(15 * 60 + 50, 0)!!.first)
    }
}
