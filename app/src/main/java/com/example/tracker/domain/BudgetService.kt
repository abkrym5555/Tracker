package com.example.tracker.domain

class BudgetService(private val store: SessionStore) {

    fun setBudget(rawValue: String): String? {
        val value = rawValue.trim().replace(',', '.').toDoubleOrNull()
        if (value == null || value <= 0.0) return "Enter a budget greater than 0"

        store.saveBudget(value)
        return null
    }

    fun currentBudget(username: String): Double = store.budgetFor(username)
}
