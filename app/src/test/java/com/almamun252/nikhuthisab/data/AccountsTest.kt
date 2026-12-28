package com.almamun252.nikhuthisab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.almamun252.nikhuthisab.clearForTest
import com.almamun252.nikhuthisab.model.Account
import com.almamun252.nikhuthisab.model.AccountFilter
import com.almamun252.nikhuthisab.model.AccountsState
import com.almamun252.nikhuthisab.model.BackupData
import com.almamun252.nikhuthisab.model.Transaction
import com.almamun252.nikhuthisab.model.accountBalances
import com.almamun252.nikhuthisab.savedTransactions
import com.almamun252.nikhuthisab.tx
import com.almamun252.nikhuthisab.utils.BackupRestoreManager
import com.almamun252.nikhuthisab.utils.RestoreResult
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AccountsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val db = AppDatabase.getDatabase(app)

    private val cash = Account(id = 1)
    private val bkash = Account(id = 2, name = "bKash", openingBalance = 500.0)
    private val shop = Account(id = 3, name = "Shop", includeInMain = false)
    private val all = listOf(cash, bkash, shop)

    private fun state(vararg transactions: Transaction, accounts: List<Account> = all) =
        AccountsState(accounts, accountBalances(accounts, transactions.toList()))

    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db.clearForTest()
    }

    private fun saveAccounts() = runBlocking { all.forEach { db.accountDao().insert(it) } }
    private fun savedAccounts() = runBlocking { db.accountDao().getAll().first() }

    @Test fun eachAccountKeepsItsOwnMoney() {
        val s = state(
            tx("Salary", 5000.0, "Income", id = 1),
            tx("Recharge", 100.0, "Expense", id = 2, account = 2),
            tx("Sales", 9000.0, "Income", id = 3, account = 3),
            tx("Stock", 4000.0, "Expense", id = 4, account = 3)
        )
        assertEquals(mapOf(1 to 5000.0, 2 to 400.0, 3 to 5000.0), s.balances)
        assertEquals(5400.0, s.mainBalance, 0.0)
    }

    @Test fun tickingAnAccountOnlyChangesTheMainBalance() {
        val sale = tx("Sales", 9000.0, "Income", id = 1, account = 3)
        assertEquals(500.0, state(sale).mainBalance, 0.0)
        val ticked = state(sale, accounts = listOf(cash, bkash, shop.copy(includeInMain = true)))
        assertEquals(9500.0, ticked.mainBalance, 0.0)
        assertEquals(9000.0, ticked.balanceOf(3), 0.0)
    }

    @Test fun transferMovesMoneyWithoutIncomeOrExpense() {
        val move = tx("Shop → Cash", 700.0, "Transfer", id = 2, account = 3, to = 1)
        val s = state(tx("Sales", 1000.0, "Income", id = 1, account = 3), move)
        assertEquals(300.0, s.balanceOf(3), 0.0)
        assertEquals(700.0, s.balanceOf(1), 0.0)
        assertEquals(1200.0, s.mainBalance, 0.0)
        assertTrue(s.matches(move, 1) && s.matches(move, 3) && s.matches(move, AccountFilter.MAIN))
        assertFalse(s.matches(move, 2))
    }

    @Test fun debtRepaidThroughAnotherAccount() {
        val s = state(
            tx("Salary", 5000.0, "Income", id = 1),
            tx("Karim", 1000.0, "Lending", id = 2, settled = 700.0),
            tx("Karim", 400.0, "Income", id = 3, isSettlement = true, account = 2, debt = 2)
        )
        // 300 of the 700 was repaid before accounts existed, so it went back to Cash
        assertEquals(4300.0, s.balanceOf(1), 0.0)
        assertEquals(900.0, s.balanceOf(2), 0.0)
    }

    @Test fun borrowingRepaidThroughAnotherAccount() {
        val s = state(
            tx("Rahim", 1000.0, "Borrowing", id = 1, settled = 1000.0),
            tx("Rahim", 1000.0, "Expense", id = 2, isSettlement = true, account = 2, debt = 1)
        )
        assertEquals(1000.0, s.balanceOf(1), 0.0)
        assertEquals(-500.0, s.balanceOf(2), 0.0)
    }

    @Test fun deletedDebtOrRepaymentIsNotCountedTwice() {
        val payment = tx("Karim", 1000.0, "Income", id = 3, isSettlement = true, account = 2, debt = 2)
        assertEquals(500.0, state(payment).mainBalance, 0.0)
        assertEquals(500.0, state(tx("Karim", 1000.0, "Lending", id = 2, settled = 1000.0)).mainBalance, 0.0)
    }

    @Test fun lastUsedAccountIsPreselectedUnlessHidden() {
        assertEquals(2, AccountsState(all, lastAccountId = 2).defaultAccountId)
        val hidden = listOf(cash, bkash.copy(isArchived = true), shop)
        assertEquals(1, AccountsState(hidden, lastAccountId = 2).defaultAccountId)
    }

    @Test fun usedAccountsAndCashCannotBeDeleted() = runBlocking {
        saveAccounts()
        db.transactionDao().insertTransaction(tx("Move", 10.0, "Transfer", account = 1, to = 2))
        assertFalse(db.accountDao().deleteIfUnused(cash))
        assertFalse(db.accountDao().deleteIfUnused(bkash))
        assertTrue(db.accountDao().deleteIfUnused(shop))
        assertEquals(listOf(1, 2), savedAccounts().map { it.id })
    }

    @Test fun backupRestoresAccountsAndTransfers() = runBlocking {
        saveAccounts()
        db.transactionDao().insertTransaction(tx("Sales", 1000.0, "Income", id = 1, account = 3))
        db.transactionDao().insertTransaction(tx("Move", 10.0, "Transfer", id = 2, account = 3, to = 2))
        val before = db.savedTransactions()
        val manager = BackupRestoreManager(app)
        val json = manager.toJson(manager.createBackup())
        db.clearForTest()
        assertEquals(RestoreResult.SUCCESS, manager.restoreFromJson(json))
        assertEquals(all, savedAccounts())
        assertEquals(before, db.savedTransactions())
    }

    @Test fun backupFromBeforeAccountsGoesToCash() = runBlocking {
        saveAccounts()
        val old = Gson().toJsonTree(BackupData(transactions = listOf(tx("Salary", 5000.0, "Income", id = 1)))) as JsonObject
        old.remove("accounts")
        old.getAsJsonArray("transactions").forEach { it.asJsonObject.remove("accountId") }
        assertEquals(RestoreResult.SUCCESS, BackupRestoreManager(app).restoreFromJson(old.toString()))
        assertEquals(listOf(cash), savedAccounts())
        assertEquals(listOf(1), db.savedTransactions().map { it.accountId })
    }

    @Test fun freshInstallHasCashButNothingToBackUp() = runBlocking {
        assertEquals(listOf(cash), savedAccounts())
        assertEquals(0, BackupRestoreManager(app).createBackup().recordCount())
    }
}
