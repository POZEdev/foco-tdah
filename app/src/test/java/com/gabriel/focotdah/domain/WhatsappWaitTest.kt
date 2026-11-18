package com.gabriel.focotdah.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class WhatsappWaitTest {
    private val wa = "com.whatsapp"

    @Test fun workHoursWaits() {
        assertEquals(Entry.WAIT, Rules.gate(wa, Entry.DIRECT_WITH_LIMIT, null, false, true))
    }

    @Test fun outsideWorkKeepsPurpose() {
        assertEquals(Entry.PURPOSE, Rules.gate(wa, Entry.DIRECT_WITH_LIMIT, null, false, false))
    }

    @Test fun liberatedOpensDirect() {
        assertEquals(Entry.DIRECT, Rules.gate(wa, Entry.DIRECT_WITH_LIMIT, null, true, true))
    }

    @Test fun businessAppIsAlsoWhatsapp() {
        assertEquals(Entry.WAIT, Rules.gate("com.whatsapp.w4b", Entry.DIRECT_WITH_LIMIT, null, false, true))
    }

    @Test fun otherAppsUnchanged() {
        assertEquals(Entry.DIRECT_WITH_LIMIT, Rules.gate("org.telegram.messenger", Entry.DIRECT_WITH_LIMIT, null, false, true))
    }

    @Test fun explicitLimitWins() {
        assertEquals(Entry.DIRECT_WITH_LIMIT, Rules.gate(wa, Entry.DIRECT_WITH_LIMIT, 15, false, true))
    }

    @Test fun outsideActionWait() {
        assertEquals(Outside.Action.WAIT, Outside.action(Entry.WAIT))
    }
}
