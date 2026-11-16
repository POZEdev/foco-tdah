package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Entry
import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Rules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesTest {
    @Test
    fun banksNeverAskForPurpose() {
        assertFalse(Rules.needsPurpose(Group.BANK, true))
        assertFalse(Rules.needsPurpose(Group.BANK, false))
        assertEquals(Entry.DIRECT, Rules.entryFor(Group.BANK, true))
        assertEquals(0, Rules.purposeDelaySeconds(Group.BANK))
    }

    @Test
    fun lockOnAsksForEveryNonBankGroup() {
        for (g in Group.values()) {
            if (!Rules.isFree(g)) assertTrue(g.name, Rules.needsPurpose(g, true))
        }
    }

    @Test
    fun navigationIsNeverLocked() {
        assertFalse(Rules.needsPurpose(Group.NAV, true))
        assertEquals(Entry.DIRECT, Rules.entryFor(Group.NAV, true))
        assertEquals(0, Rules.purposeDelaySeconds(Group.NAV))
        assertEquals(Group.NAV, Rules.classify("com.waze"))
    }

    @Test
    fun openGroupAndPerAppLimits() {
        assertEquals(Group.OPEN, Rules.classify("dev.imranr.obtainium"))
        assertEquals(Entry.DIRECT, Rules.entryFor(Group.OPEN, true))
        assertEquals(Entry.DIRECT, Rules.entryFor(Group.VIDEO, true, 0))
        assertEquals(Entry.DIRECT_WITH_LIMIT, Rules.entryFor(Group.TOOLS, false, 15))
        assertEquals(Entry.PURPOSE, Rules.entryFor(Group.VIDEO, false, 15))
        assertEquals(Entry.PURPOSE, Rules.entryFor(Group.TOOLS, true, null))
        assertEquals(15, Rules.limitMinutes(true, 15))
        assertEquals(5, Rules.limitMinutes(true, null))
    }

    @Test
    fun lockOffAsksOnlyForDistractions() {
        assertTrue(Rules.needsPurpose(Group.VIDEO, false))
        assertTrue(Rules.needsPurpose(Group.SHOP, false))
        assertFalse(Rules.needsPurpose(Group.COMM, false))
        assertFalse(Rules.needsPurpose(Group.TOOLS, false))
        assertEquals(Entry.DIRECT_WITH_LIMIT, Rules.entryFor(Group.COMM, false))
        assertEquals(Entry.PURPOSE, Rules.entryFor(Group.COMM, true))
    }

    @Test
    fun whatsappAloneAsksForPurposeUnlessLiberated() {
        val wa = "com.whatsapp"
        val base = Rules.entryFor(Group.COMM, false, null)
        assertEquals(Entry.DIRECT_WITH_LIMIT, base)
        assertEquals(Entry.PURPOSE, Rules.gate(wa, base, null, false))
        assertEquals(Entry.DIRECT, Rules.gate(wa, base, null, true))
        // limite escolhido para o app e outros apps de comunicação não mudam
        assertEquals(Entry.DIRECT_WITH_LIMIT, Rules.gate(wa, Rules.entryFor(Group.COMM, false, 15), 15, false))
        assertEquals(Entry.DIRECT_WITH_LIMIT, Rules.gate("com.google.android.gm", base, null, false))
        assertEquals(Entry.DIRECT, Rules.gate(wa, Rules.entryFor(Group.COMM, false, 0), 0, false))
    }

    @Test
    fun delaysAreShortForUsefulAppsAndLongForDistractions() {
        assertEquals(10, Rules.purposeDelaySeconds(Group.VIDEO))
        assertEquals(3, Rules.purposeDelaySeconds(Group.TOOLS))
        assertEquals(3, Rules.purposeDelaySeconds(Group.COMM))
    }
}
