package com.example.tracker.domain

import org.json.JSONArray
import org.json.JSONObject

object ReportJson {

    fun build(
        username: String,
        budget: Double,
        totalSpent: Double,
        remaining: Double,
        expenses: List<Pair<String, Double>>
    ): String {
        val items = JSONArray()
        expenses.forEach { (title, amount) ->
            items.put(JSONObject().put("title", title).put("amount", amount))
        }

        return JSONObject()
            .put("username", username)
            .put("budget", budget)
            .put("totalSpent", totalSpent)
            .put("remaining", remaining)
            .put("expenses", items)
            .toString()
    }
}
