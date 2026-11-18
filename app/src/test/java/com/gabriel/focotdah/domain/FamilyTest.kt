package com.gabriel.focotdah.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyTest {
    @Test fun morningTextUsesTerm() {
        assertEquals("Oi, bom dia, tudo bem com você, mãe? Te amo.", Family.morningText("mãe"))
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
        assertEquals(listOf("mae", "pai", "avom", "avof"), Family.MORNING)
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
