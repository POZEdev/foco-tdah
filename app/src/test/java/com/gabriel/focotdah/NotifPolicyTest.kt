package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.NotifPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotifPolicyTest {
    @Test fun defaults() {
        assertTrue(NotifPolicy.holds(Group.VIDEO, null))
        assertTrue(NotifPolicy.holds(Group.SHOP, null))
        assertFalse(NotifPolicy.holds(Group.COMM, null))
    }

    @Test fun userChoiceWins() {
        assertTrue(NotifPolicy.holds(Group.COMM, true))
        assertFalse(NotifPolicy.holds(Group.VIDEO, false))
    }

    @Test fun freeGroupsAlwaysPass() {
        assertFalse(NotifPolicy.holds(Group.BANK, true))
        assertFalse(NotifPolicy.holds(Group.NAV, true))
    }
}
