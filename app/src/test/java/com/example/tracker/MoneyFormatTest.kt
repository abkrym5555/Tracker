package com.example.tracker

import com.example.tracker.ui.common.money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MoneyFormatTest {

    @Test
    fun `formats plain amount`() {
        assertEquals("$0.0", money(0.0))
    }

    @Test
    fun `adds thousands separator`() {
        assertEquals("$1,200.5", money(1200.5))
    }

    @Test
    fun `formats negative amount with leading minus`() {
        assertEquals("-$200.0", money(-200.0))
    }

    @Test
    fun `keeps two decimals when needed`() {
        assertEquals("$1,234,567.89", money(1_234_567.89))
    }

    @Test
    fun `not equals check`() {
        assertNotEquals(money(100.0), money(-100.0))
        assertNotEquals("$100", money(-100.0))
    }
}
