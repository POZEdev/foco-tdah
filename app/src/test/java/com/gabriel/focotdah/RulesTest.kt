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
            if (g != Group.BANK && g != Group.NAV) assertTrue(g.name, Rules.needsPurpose(g, true))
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
    fun lockOffAsksOnlyForDistractions() {
        assertTrue(Rules.needsPurpose(Group.VIDEO, false))
        assertTrue(Rules.needsPurpose(Group.SHOP, false))
        assertFalse(Rules.needsPurpose(Group.COMM, false))
        assertFalse(Rules.needsPurpose(Group.TOOLS, false))
        assertEquals(Entry.DIRECT_WITH_LIMIT, Rules.entryFor(Group.COMM, false))
        assertEquals(Entry.PURPOSE, Rules.entryFor(Group.COMM, true))
    }

    @Test
    fun delaysAreShortForUsefulAppsAndLongForDistractions() {
        assertEquals(10, Rules.purposeDelaySeconds(Group.VIDEO))
        assertEquals(3, Rules.purposeDelaySeconds(Group.TOOLS))
        assertEquals(3, Rules.purposeDelaySeconds(Group.COMM))
    }
}
