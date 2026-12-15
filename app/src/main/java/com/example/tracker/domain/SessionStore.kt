package com.example.tracker.domain

interface SessionStore {
    fun budgetFor(username: String): Double
    fun saveBudget(value: Double)
}
