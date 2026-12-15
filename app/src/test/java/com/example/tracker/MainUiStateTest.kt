package com.example.tracker

import com.example.tracker.data.Expense
import com.example.tracker.ui.main.MainUiState
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

class MainUiStateTest {

    private fun expense(amount: Double) = Expense(
        categoryId = 1,
        title = "test",
        amount = amount
    )

    private fun stateOf(budget: Double, vararg amounts: Double) = MainUiState(
        username = "nour",
        budget = budget,
        expenses = amounts.map { expense(it) },
        isLoading = false
    )

    @Test
    fun `over budget by 200 when budget 1000 and spent 1200`() {
        val state = stateOf(1000.0, 1200.0)

        assertEquals(1200.0, state.totalSpent, 0.001)
        assertEquals(-200.0, state.remaining, 0.001)
        assertTrue(state.isOverBudget)
        assertEquals(120.0, state.percent, 0.001)
        assertEquals(1.0f, state.progressFraction, 0.001f)
    }

    @Test
    fun `half budget used`() {
        val state = stateOf(1000.0, 500.0)

        assertEquals(500.0, state.remaining, 0.001)
        assertFalse(state.isOverBudget)
        assertEquals(50.0, state.percent, 0.001)
        assertEquals(0.5f, state.progressFraction, 0.001f)
    }

    @Test
    fun `no budget means no over budget and zero percent`() {
        val state = stateOf(0.0, 1200.0)

        assertFalse(state.isOverBudget)
        assertEquals(0.0, state.percent, 0.001)
        assertEquals(0.0f, state.progressFraction, 0.001f)
    }

    @Test
    fun `progress bar never exceeds fully`() {
        val state = stateOf(100.0, 900.0)

        assertEquals(900.0, state.percent, 0.001)
        assertEquals(1.0f, state.progressFraction, 0.001f)
    }

    @Test
    fun `sums all expenses`() {
        val state = stateOf(500.0, 10.0, 20.5, 30.25)

        assertEquals(60.75, state.totalSpent, 0.001)
        assertFalse(state.isOverBudget)
    }

    companion object {
        @BeforeClass
        @JvmStatic
        fun suiteStart() {
            println("MainUiStateTest: starting")
        }

        @AfterClass
        @JvmStatic
        fun suiteEnd() {
            println("MainUiStateTest: finished")
        }
    }
}
