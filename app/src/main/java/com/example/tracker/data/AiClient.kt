package com.example.expensetracker.data

import android.util.Log
import com.example.expensetracker.domain.AiCommand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed interface AiReply {
    data class Success(val visible: String, val command: AiCommand?) : AiReply
    data class Failure(val message: String) : AiReply
}


class AiClient(private val apiKey: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    suspend fun getResponse(
        systemPrompt: String,
        history: List<String>,
        userMessage: String
    ): AiReply = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext AiReply.Failure("No API key. Add gemini.api.key to local.properties")
        }

        val body = JSONObject().apply {
            put(
                "system_instruction",
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", systemPrompt)))
            )
            put("contents", JSONArray().apply {
                history.forEach { line ->
                    put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", line)))
                    )
                }
                put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
                )
            })
            put("generationConfig", JSONObject().put("temperature", 0.2))
        }

        val request = Request.Builder()
            .url("$BASE_URL$MODEL:generateContent?key=$apiKey")
            .post(body.toString().toRequestBody(JSON))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                val payload = response.body?.string().orEmpty()

                if (!response.isSuccessful) {
                    Log.e(TAG, "HTTP ${response.code}: $payload")
                    val reason = runCatching {
                        JSONObject(payload).getJSONObject("error").getString("message")
                    }.getOrNull() ?: "HTTP ${response.code}"
                    return@withContext AiReply.Failure("AI error: $reason")
                }

                val text = extractText(payload)
                    ?: return@withContext AiReply.Failure("AI returned an empty response")

                val (visible, command) = parseCommand(text)
                AiReply.Success(
                    visible = visible.ifBlank { "Done." },
                    command = command
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "request failed", e)
            AiReply.Failure("Network error: ${e.message ?: "unknown"}")
        }
    }

   
    private fun extractText(payload: String): String? = runCatching {
        val parts = JSONObject(payload)
            .getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")

        buildString {
            for (i in 0 until parts.length()) {
                parts.getJSONObject(i).optString("text").let { append(it) }
            }
        }.trim()
    }.getOrNull()

  
    fun parseCommand(raw: String): Pair<String, AiCommand?> {
        val separator = raw.indexOf("||")
        if (separator < 0) return raw.trim() to null

        val visible = raw.substring(0, separator).trim()
        val fields = raw.substring(separator + 2)
            .trim()
            .split("|")
            .map { it.trim() }

        val command = when (fields.firstOrNull()?.uppercase()) {
            "ADD" -> {
                val title = fields.getOrNull(1).orEmpty()
                val amount = fields.getOrNull(2)?.toDoubleOrNull()
                if (title.isNotBlank() && amount != null && amount > 0) {
                    AiCommand.AddExpense(title, amount)
                } else null
            }

            "SET_BUDGET" -> fields.getOrNull(1)?.toDoubleOrNull()
                ?.takeIf { it > 0 }
                ?.let { AiCommand.SetBudget(it) }

            "DELETE_LAST" -> AiCommand.DeleteLast

            else -> null
        }

        return visible to command
    }

    private companion object {
        const val TAG = "AiClient"
        const val MODEL = "gemini-3.5-flash-lite"
        const val BASE_URL = "https://generativelanguage.googleapis.com/v1beta/models/"
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
