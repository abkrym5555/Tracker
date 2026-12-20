package com.example.tracker.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.tracker.BuildConfig
import com.example.expensetracker.data.AiClient
import com.example.expensetracker.data.AiReply
import com.example.tracker.data.AppDatabase
import com.example.tracker.data.Category
import com.example.tracker.data.Expense
import com.example.tracker.data.SessionPrefs
import com.example.expensetracker.domain.AiCommand
import com.example.tracker.domain.BudgetService
import com.example.tracker.domain.ReportJson
import com.example.tracker.ui.common.money
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


data class MainUiState(
    val username: String = "",
    val budget: Double = 0.0,
    val expenses: List<Expense> = emptyList(),
    val isLoading: Boolean = true,
    val mustReauthenticate: Boolean = false,
    val aiBusy: Boolean = false,
    val aiReply: String = ""
) {
    val totalSpent: Double get() = expenses.sumOf { it.amount }
    val remaining: Double get() = budget - totalSpent


    val isOverBudget: Boolean get() = budget > 0.0 && totalSpent > budget


    val percent: Double get() = if (budget > 0.0) (totalSpent / budget) * 100.0 else 0.0


    val progressFraction: Float get() = (percent / 100.0).coerceIn(0.0, 1.0).toFloat()
}

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val db = AppDatabase.getInstance(app)
    private val session = SessionPrefs(app)
    private val budgetService = BudgetService(session)
    private val ai = AiClient(BuildConfig.GEMINI_API_KEY)

    private val _state = MutableStateFlow(
        MainUiState(username = session.username, budget = session.budgetFor())
    )
    val state: StateFlow<MainUiState> = _state.asStateFlow()

    private var userId: Int = session.userId


    fun refresh() {
        val username = session.username
        if (username.isEmpty()) {
            _state.update { it.copy(mustReauthenticate = true, isLoading = false) }
            return
        }

        viewModelScope.launch {
            val uid = resolveUserId(username)
            if (uid == 0) {
                _state.update { it.copy(mustReauthenticate = true, isLoading = false) }
                return@launch
            }

            val expenses = withContext(Dispatchers.IO) {
                ensureDefaultCategory()
                db.appDao().getExpensesForUser(uid)
            }

            _state.update {
                it.copy(
                    username = username,
                    budget = session.budgetFor(username),
                    expenses = expenses,
                    isLoading = false
                )
            }
        }
    }


    fun saveBudget(rawValue: String): String? {
        val error = budgetService.setBudget(rawValue)
        if (error == null) {
            _state.update { it.copy(budget = budgetService.currentBudget(session.username)) }
        }
        return error
    }


    fun addExpense(title: String, rawAmount: String): String? {
        val cleanTitle = title.trim()
        val amount = rawAmount.trim().replace(',', '.').toDoubleOrNull()

        if (cleanTitle.isEmpty()) return "Enter a title"
        if (amount == null || amount <= 0.0) return "Enter a valid amount"

        viewModelScope.launch {
            val uid = resolveUserId(session.username)
            if (uid == 0) {
                _state.update { it.copy(mustReauthenticate = true) }
                return@launch
            }
            withContext(Dispatchers.IO) {
                val categoryId = ensureDefaultCategory()
                db.appDao().insertExpense(
                    Expense(
                        userId = uid,
                        categoryId = categoryId,
                        title = cleanTitle,
                        amount = amount
                    )
                )
            }
            refresh()
        }
        return null
    }

    fun logout() {

        session.clearSession()
        _state.update { it.copy(mustReauthenticate = true) }
    }

    fun askAi(rawMessage: String) {
        val message = rawMessage.trim()
        if (message.isEmpty() || _state.value.aiBusy) return

        _state.update { it.copy(aiBusy = true, aiReply = "") }

        viewModelScope.launch {
            when (val reply = ai.getResponse(systemPrompt(), session.aiHistory(), message)) {
                is AiReply.Failure -> _state.update {
                    it.copy(aiBusy = false, aiReply = reply.message)
                }

                is AiReply.Success -> {
                    val action = perform(reply.command)
                    session.addAiMessage(message)
                    session.addAiMessage(reply.visible)

                    _state.update {
                        it.copy(
                            aiBusy = false,
                            aiReply = listOfNotNull(reply.visible.ifBlank { null }, action)
                                .joinToString("  ·  ")
                        )
                    }
                }
            }
        }
    }

    private suspend fun perform(command: AiCommand?): String? = when (command) {
        null -> null

        is AiCommand.AddExpense -> {
            if (insertExpenseNow(command.title, command.amount)) {
                refresh()
                "Added ${command.title} for ${money(command.amount)}"
            } else {
                "Could not save the expense"
            }
        }

        is AiCommand.SetBudget -> {
            val error = saveBudget(command.amount.toString())
            if (error == null) "Budget set to ${money(command.amount)}" else error
        }

        AiCommand.DeleteLast -> {
            val last = _state.value.expenses.firstOrNull()
            if (last == null) {
                "Nothing to delete"
            } else {
                withContext(Dispatchers.IO) { db.appDao().deleteExpense(last) }
                refresh()
                "Deleted ${last.title} (${money(last.amount)})"
            }
        }
    }

    private suspend fun insertExpenseNow(title: String, amount: Double): Boolean {
        val uid = resolveUserId(session.username)
        if (uid == 0) {
            _state.update { it.copy(mustReauthenticate = true) }
            return false
        }
        withContext(Dispatchers.IO) {
            val categoryId = ensureDefaultCategory()
            db.appDao().insertExpense(
                Expense(userId = uid, categoryId = categoryId, title = title, amount = amount)
            )
        }
        return true
    }

    private fun systemPrompt(): String {
        val current = _state.value
        val recent = current.expenses.take(5)
            .joinToString { "${it.title} ${money(it.amount)}" }
            .ifEmpty { "none" }

        return buildString {
            appendLine("You are the controller of an Android expense tracker app.")
            appendLine("You may perform exactly three actions:")
            appendLine("ADD|title|amount")
            appendLine("SET_BUDGET|amount")
            appendLine("DELETE_LAST")
            appendLine("Always answer in English with one short sentence.")
            appendLine("When the user asks for an action, put the command after your sentence separated by ||.")
            appendLine("Use ADD whenever the user reports spending money.")
            appendLine("Use SET_BUDGET when the user wants to change the budget.")
            appendLine("Use DELETE_LAST when the user wants to undo the last expense.")
            appendLine("For questions, answer without a command. Never invent expenses.")
            appendLine("Current budget: ${money(current.budget)}")
            appendLine("Total spent: ${money(current.totalSpent)}")
            appendLine("Remaining: ${money(current.remaining)}")
            appendLine("Recent expenses: $recent")
        }
    }

    fun summaryText(): String {
        val s = _state.value
        return buildString {
            appendLine("Expense Tracker summary")
            appendLine("Budget: ${money(s.budget)}")
            appendLine("Total spent: ${money(s.totalSpent)}")
            appendLine("Remaining: ${money(s.remaining)}")
            if (s.isOverBudget) appendLine("Over budget by: ${money(s.totalSpent - s.budget)}")
            append("Transactions: ${s.expenses.size}")
        }
    }

    fun reportJson(): String {
        val s = _state.value
        return ReportJson.build(
            username = s.username,
            budget = s.budget,
            totalSpent = s.totalSpent,
            remaining = s.remaining,
            expenses = s.expenses.map { it.title to it.amount }
        )
    }

    private suspend fun resolveUserId(username: String): Int {
        if (userId != 0) return userId
        val found = withContext(Dispatchers.IO) {
            db.appDao().getUserByUsername(username)?.id ?: 0
        }
        if (found != 0) {
            userId = found
            session.saveUserId(found)
        }
        return found
    }


    private suspend fun ensureDefaultCategory(): Int {
        val categories = db.appDao().getAllCategories()
        return categories.firstOrNull()?.id
            ?: db.appDao().insertCategory(Category(name = "General")).toInt()
    }
}
