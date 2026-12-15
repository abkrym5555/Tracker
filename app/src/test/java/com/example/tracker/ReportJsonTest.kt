package com.example.tracker

import com.example.tracker.domain.ReportJson
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReportJsonTest {

    @Test
    fun `builds the exact shape the flutter app expects`() {
        val raw = ReportJson.build(
            username = "nour",
            budget = 2000.0,
            totalSpent = 305.0,
            remaining = 1695.0,
            expenses = listOf("Coffee" to 15.0, "Groceries" to 290.0)
        )

        val json = JSONObject(raw)

        assertEquals("nour", json.getString("username"))
        assertEquals(2000.0, json.getDouble("budget"), 0.001)
        assertEquals(305.0, json.getDouble("totalSpent"), 0.001)
        assertEquals(1695.0, json.getDouble("remaining"), 0.001)

        val expenses = json.getJSONArray("expenses")
        assertEquals(2, expenses.length())
        assertEquals("Coffee", expenses.getJSONObject(0).getString("title"))
        assertEquals(15.0, expenses.getJSONObject(0).getDouble("amount"), 0.001)
    }

    @Test
    fun `empty expense list is still valid json`() {
        val json = JSONObject(ReportJson.build("nour", 0.0, 0.0, 0.0, emptyList()))

        assertEquals(0, json.getJSONArray("expenses").length())
        assertTrue(json.has("username"))
    }

    @Test
    fun `titles with quotes do not break the json`() {
        val raw = ReportJson.build(
            username = "nour",
            budget = 100.0,
            totalSpent = 10.0,
            remaining = 90.0,
            expenses = listOf("Cafe \"El Fishawy\"" to 10.0)
        )

        val parsed = JSONObject(raw).getJSONArray("expenses").getJSONObject(0)
        assertEquals("Cafe \"El Fishawy\"", parsed.getString("title"))
    }
}
