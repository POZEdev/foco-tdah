package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.NotifPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotifPolicyTest {
    @Test fun everyGroupIsHeldByDefault() {
        for (g in Group.values()) assertTrue(NotifPolicy.holds(g, null))
    }

    @Test fun userChoiceWins() {
        assertFalse(NotifPolicy.holds(Group.COMM, false))
        assertFalse(NotifPolicy.holds(Group.BANK, false))
        assertTrue(NotifPolicy.holds(Group.VIDEO, true))
    }
}
