package com.gabriel.focotdah

import com.gabriel.focotdah.device.Quicks
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickTest {
    @Test fun phoneGetsCountryCode() {
        assertEquals("5511987654321", Quicks.phone("(11) 98765-4321"))
        assertEquals("5511987654321", Quicks.phone("+55 11 98765-4321"))
        assertEquals("5524998765432", Quicks.phone("024 99876-5432"))
    }
}
