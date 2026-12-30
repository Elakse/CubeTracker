package com.elakse.cube.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TimesTest {
    @Test fun `a running clock always has two decimals`() {
        for ((ms, text) in listOf(0L to "0.00", 5L to "0.00", 5500L to "5.50", 5509L to "5.50", 9999L to "9.99", 12_000L to "12.00", 59_999L to "59.99", 62_340L to "1:02.34", 600_000L to "10:00.00")) assertEquals(text, Times.running(ms))
    }
}
