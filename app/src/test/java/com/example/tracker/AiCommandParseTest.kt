package com.example.tracker

import com.example.expensetracker.data.AiClient
import com.example.expensetracker.domain.AiCommand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiCommandParseTest {

    private val client = AiClient(apiKey = "test")

    @Test
    fun `parses real gemini reply with ADD command`() {
        val raw = "I've recorded 250 for groceries. ||ADD|groceries|250.0"

        val (visible, command) = client.parseCommand(raw)

        assertEquals("I've recorded 250 for groceries.", visible)
        assertTrue(command is AiCommand.AddExpense)

        val add = command as AiCommand.AddExpense
        assertEquals("groceries", add.title)
        assertEquals(250.0, add.amount, 0.001)
    }

    @Test
    fun `tolerates a space after the separator`() {
        val (visible, command) = client.parseCommand("I have added your expense. || ADD|Groceries|80.0")

        assertEquals("I have added your expense.", visible)
        val add = command as AiCommand.AddExpense
        assertEquals("Groceries", add.title)
        assertEquals(80.0, add.amount, 0.001)
    }

    @Test
    fun `parses set budget command`() {
        val (visible, command) = client.parseCommand("Budget updated.||SET_BUDGET|2000")

        assertEquals("Budget updated.", visible)
        assertEquals(2000.0, (command as AiCommand.SetBudget).amount, 0.001)
    }

    @Test
    fun `parses delete last command`() {
        val (visible, command) = client.parseCommand("Removed it.||DELETE_LAST")

        assertEquals("Removed it.", visible)
        assertEquals(AiCommand.DeleteLast, command)
    }

    @Test
    fun `plain answer has no command`() {
        val (visible, command) = client.parseCommand("You have 200 left this month.")

        assertEquals("You have 200 left this month.", visible)
        assertNull(command)
    }

    @Test
    fun `unknown command is ignored`() {
        val (visible, command) = client.parseCommand("Sure.||FORMAT_DISK")

        assertEquals("Sure.", visible)
        assertNull(command)
    }

    @Test
    fun `invalid amount does not create an expense`() {
        val (_, command) = client.parseCommand("Sure.||ADD|Coffee|abc")

        assertNull(command)
    }
}
