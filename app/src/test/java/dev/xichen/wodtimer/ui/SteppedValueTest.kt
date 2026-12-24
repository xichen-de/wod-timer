package dev.xichen.wodtimer.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class SteppedValueTest {
    private fun up(value: Long) = steppedValue(value, step = 5, up = true, min = 1, max = 60)
    private fun down(value: Long) = steppedValue(value, step = 5, up = false, min = 1, max = 60)

    @Test fun `steps between multiples`() {
        assertEquals(25L, up(20))
        assertEquals(15L, down(20))
    }

    @Test fun `odd values return to a multiple`() {
        assertEquals(50L, up(47))
        assertEquals(45L, down(47))
    }

    @Test fun `limits are respected`() {
        assertEquals(60L, up(58))
        assertEquals(60L, up(60))
        assertEquals(1L, down(5))
        assertEquals(1L, down(1))
    }
}
