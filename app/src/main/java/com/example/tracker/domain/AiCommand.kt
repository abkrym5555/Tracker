package com.example.expensetracker.domain

sealed interface AiCommand {

    data class AddExpense(val title: String, val amount: Double) : AiCommand

    data class SetBudget(val amount: Double) : AiCommand

    data object DeleteLast : AiCommand
}
