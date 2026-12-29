package com.almamun252.nikhuthisab.data

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.almamun252.nikhuthisab.model.Account
import com.almamun252.nikhuthisab.model.DebtSettlementText
import com.almamun252.nikhuthisab.model.accountBalances
import com.almamun252.nikhuthisab.savedTransactions
import com.almamun252.nikhuthisab.tx
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BalanceTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun withDb(block: suspend (TransactionDao) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(app, AppDatabase::class.java).build()
        try { runBlocking { block(db.transactionDao()) } } finally { db.close() }
    }

    private suspend fun TransactionDao.balance() = getAllTransactions().first().let { accountBalances(listOf(Account(id = 1)), it).values.sum() }

    @Test fun emptyLedgerIsZero() = withDb { assertEquals(0.0, it.balance(), 0.0) }

    @Test fun lendingAndGettingItBackLeavesBalanceUnchanged() = withDb { dao ->
        dao.insertTransaction(tx("Salary", 5000.0, "Income", id = 1))
        val debt = tx("Karim", 1000.0, "Lending", id = 2)
        dao.insertTransaction(debt)
        assertEquals(4000.0, dao.balance(), 0.0)

        val half = debt.copy(settledAmount = 400.0)
        dao.recordRepayment(half, tx("Karim", 400.0, "Income", isSettlement = true))
        assertEquals(4400.0, dao.balance(), 0.0)

        dao.recordRepayment(half.copy(settledAmount = 1000.0), tx("Karim", 600.0, "Income", isSettlement = true))
        assertEquals(5000.0, dao.balance(), 0.0)
    }

    @Test fun borrowingAndPayingBackLeavesBalanceUnchanged() = withDb { dao ->
        dao.insertTransaction(tx("Salary", 5000.0, "Income", id = 1))
        val debt = tx("Rahim", 2000.0, "Borrowing", id = 2)
        dao.insertTransaction(debt)
        assertEquals(7000.0, dao.balance(), 0.0)
        dao.recordRepayment(debt.copy(settledAmount = 2000.0), tx("Rahim", 2000.0, "Expense", isSettlement = true))
        assertEquals(5000.0, dao.balance(), 0.0)
    }

    @Test fun expenseOnCreditIsPaidOnce() = withDb { dao ->
        dao.insertTransaction(tx("Salary", 5000.0, "Income", id = 1))
        dao.insertTransaction(tx("Groceries", 500.0, "Expense", id = 2))
        val debt = tx("Shop", 500.0, "Borrowing", id = 3)
        dao.insertTransaction(debt)
        assertEquals(5000.0, dao.balance(), 0.0)
        dao.recordRepayment(debt.copy(settledAmount = 500.0), tx("Shop", 500.0, "Expense", isSettlement = true))
        assertEquals(4500.0, dao.balance(), 0.0)
    }

    @Test fun upgradeFromVersion6KeepsRecordsAndCorrectsBalance() {
        val name = "upgrade-test.db"
        app.getDatabasePath(name).parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(app.getDatabasePath(name), null).use { old ->
            VERSION_6_SCHEMA.forEach(old::execSQL)
            fun row(title: String, amount: Double, type: String, category: String, note: String?, settled: Double) =
                old.execSQL(
                    "INSERT INTO transactions (title, amount, type, category, date, note, settledAmount, userId, isSynced, isDeleted, updatedAt) " +
                        "VALUES (?, ?, ?, ?, 1, ?, ?, '', 0, 0, 1)",
                    arrayOf<Any?>(title, amount, type, category, note, settled)
                )
            row("Salary", 5000.0, "Income", "বেতন", null, 0.0)
            row("Karim", 1000.0, "Lending", "ধার দিয়েছি", null, 1000.0)
            row("Karim (ধার ফেরত)", 600.0, "Income", "ধার/লোন", "আংশিক/সম্পূর্ণ ধার নিষ্পত্তি", 0.0)
            row("Karim (ধার ফেরত)", 400.0, "Income", "Loan/Borrow", "note edited by the user", 0.0)
            // Settled in 4.1.x, which did not add a repayment entry
            row("Rahim", 300.0, "Borrowing", "ধার নিয়েছি", null, 300.0)
            // An ordinary entry in the loan category is not a repayment
            row("Bank interest", 50.0, "Expense", "ধার/লোন", null, 0.0)
            old.version = 6
        }

        val db = Room.databaseBuilder(app, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_6_7, AppDatabase.MIGRATION_7_8, AppDatabase.MIGRATION_8_9, AppDatabase.MIGRATION_9_10).build()
        try {
            val saved = db.savedTransactions()
            assertEquals(6, saved.size)
            assertEquals(listOf(400.0, 600.0), saved.filter { it.isDebtSettlement }.map { it.amount }.sorted())
            // Everything recorded before accounts existed belongs to Cash
            assertEquals(setOf(Account.DEFAULT_ID), saved.map { it.accountId }.toSet())
            assertEquals(listOf(Account(id = 1)), runBlocking { db.accountDao().getAll().first() })
            assertEquals(4950.0, runBlocking { db.transactionDao().balance() }, 0.0)
        } finally { db.close() }
    }

    @Test fun legacyMarkersMatchWhatOlderVersionsWrote() {
        assertEquals("আংশিক/সম্পূর্ণ ধার নিষ্পত্তি", DebtSettlementText.NOTE)
        assertEquals(" (ধার ফেরত)", DebtSettlementText.LENDING_SUFFIX)
        assertEquals(" (ধার পরিশোধ)", DebtSettlementText.BORROWING_SUFFIX)
    }

    private companion object {
        val VERSION_6_SCHEMA = listOf(
            "CREATE TABLE IF NOT EXISTS `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `amount` REAL NOT NULL, `type` TEXT NOT NULL, `category` TEXT NOT NULL, `date` INTEGER NOT NULL, `note` TEXT, `dueDate` INTEGER, `settledAmount` REAL NOT NULL, `userId` TEXT NOT NULL, `isSynced` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `category` TEXT NOT NULL, `limitAmount` REAL NOT NULL, `monthYear` TEXT NOT NULL, `isSynced` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `rough_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `amount` REAL NOT NULL, `category` TEXT NOT NULL, `note` TEXT NOT NULL, `date` INTEGER NOT NULL, `isMovedToMain` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `shopping_list` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `estimatedPrice` REAL NOT NULL, `actualPrice` REAL NOT NULL, `note` TEXT NOT NULL, `isPurchased` INTEGER NOT NULL, `isMovedToMain` INTEGER NOT NULL, `dateAdded` INTEGER NOT NULL)",
        )
    }
}
