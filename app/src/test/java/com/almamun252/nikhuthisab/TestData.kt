package com.almamun252.nikhuthisab

import com.almamun252.nikhuthisab.data.AppDatabase
import com.almamun252.nikhuthisab.model.Transaction
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

const val DAY = 86_400_000L

fun tx(
    title: String, amount: Double, type: String, id: Int = 0,
    settled: Double = 0.0, due: Long? = null, date: Long = 1_760_000_000_000L + id,
    category: String = "Other", note: String? = null, isSettlement: Boolean = false
) = Transaction(
    id = id, title = title, amount = amount, type = type, category = category, date = date,
    note = note, dueDate = due, settledAmount = settled, isDebtSettlement = isSettlement
)

fun AppDatabase.clearForTest() = runBlocking {
    transactionDao().clearAllTransactions()
    budgetDao().clearAllBudgets()
    roughDao().clearAllRough()
    shoppingDao().clearAll()
}

fun AppDatabase.savedTransactions() = runBlocking { transactionDao().getAllTransactions().first() }
