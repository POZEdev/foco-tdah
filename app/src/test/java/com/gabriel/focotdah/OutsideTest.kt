package com.gabriel.focotdah

import com.gabriel.focotdah.domain.Group
import com.gabriel.focotdah.domain.Outside
import com.gabriel.focotdah.domain.Rules
import org.junit.Assert.assertEquals
import org.junit.Test

class OutsideTest {
    private fun act(g: Group, limit: Int? = null) = Outside.action(Rules.entryFor(g, true, limit))

    @Test fun freeGroupsDoNothing() {
        assertEquals(Outside.Action.NONE, act(Group.BANK))
        assertEquals(Outside.Action.NONE, act(Group.NAV))
        assertEquals(Outside.Action.NONE, act(Group.OPEN))
    }

    @Test fun distractionsAskPurpose() {
        assertEquals(Outside.Action.PURPOSE, act(Group.VIDEO))
        assertEquals(Outside.Action.PURPOSE, act(Group.SHOP))
    }

    @Test fun freeLimitWins() {
        assertEquals(Outside.Action.NONE, act(Group.VIDEO, 0))
    }
}
