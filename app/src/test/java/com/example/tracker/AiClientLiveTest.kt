package com.example.tracker

import com.example.expensetracker.data.AiClient
import com.example.expensetracker.data.AiReply
import com.example.expensetracker.domain.AiCommand
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class AiClientLiveTest {

    @Test
    fun `returns a real command from gemini`() = runBlocking {
        val key = System.getenv("GEMINI_API_KEY")
        assumeTrue("GEMINI_API_KEY مش متحدد — الاختبار ده بيتخطّى", !key.isNullOrBlank())

        val client = AiClient(key!!)
        val systemPrompt = """
            You are the controller of an Android expense tracker app.
            You may perform exactly three actions: ADD|title|amount, SET_BUDGET|amount, DELETE_LAST
            When the user reports spending money, answer in one short English sentence,
            then the command after ||.
            Current state: budget ${'$'}1,000.0, spent ${'$'}305.0.
        """.trimIndent()

        val reply = client.getResponse(
            systemPrompt = systemPrompt,
            history = emptyList(),
            userMessage = "I spent 80 on groceries"
        )

        assertTrue("expected success but got $reply", reply is AiReply.Success)
        val success = reply as AiReply.Success
        assertTrue("empty visible text", success.visible.isNotBlank())
        assertTrue("expected ADD command but got ${success.command}", success.command is AiCommand.AddExpense)

        val add = success.command as AiCommand.AddExpense
        assertTrue("bad amount: ${add.amount}", add.amount > 0.0)
    }
}
