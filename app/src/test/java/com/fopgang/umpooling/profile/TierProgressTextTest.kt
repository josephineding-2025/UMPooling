package com.fopgang.umpooling.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class TierProgressTextTest {
    @Test fun smallRemaindersAreNeverShownAsZero() {
        assertEquals("0.01", co2Left(0.01))
        assertEquals("0.01", co2Left(0.004))
        assertEquals("4.50", co2Left(4.5))
        assertEquals("4.51", co2Left(4.501))
    }
}
