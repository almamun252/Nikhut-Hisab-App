package com.almamun252.nikhuthisab.utils

import android.content.Context
import androidx.room.withTransaction
import com.almamun252.nikhuthisab.data.AppDatabase
import com.almamun252.nikhuthisab.model.Account
import com.almamun252.nikhuthisab.model.BackupData
import com.almamun252.nikhuthisab.model.withLegacySettlementFlag
import com.almamun252.nikhuthisab.worker.ReminderScheduler
import com.google.gson.Gson
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class RestoreResult { SUCCESS, EMPTY_BACKUP, FAILED }

class BackupRestoreManager(private val context: Context) {

    private val database = AppDatabase.getDatabase(context)
    private val gson = Gson()

    // ১. ডাটাবেসের সকল ডাটা রিড করার ফাংশন
    suspend fun createBackup(): BackupData = withContext(Dispatchers.IO) {
        database.withTransaction {
            // Flow থেকে ডেটা নেওয়ার জন্য .first() ব্যবহার করা হয়েছে
            BackupData(
                transactions = database.transactionDao().getAllTransactions().first(),
                budgets = database.budgetDao().getAllBudgets().first(),
                roughTransactions = database.roughDao().getAllRough().first(),
                shoppingItems = database.shoppingDao().getAllItems().first(),
                accounts = database.accountDao().getAll().first(),
                customCategories = database.categoryDao().getAll().first(),
                backupTimestamp = System.currentTimeMillis()
            )
        }
    }

    suspend fun toJson(backup: BackupData): String = withContext(Dispatchers.Default) { gson.toJson(backup) }

    // ২. গুগল ড্রাইভ থেকে পাওয়া JSON দিয়ে ফোনের সব ডাটা প্রতিস্থাপন করার ফাংশন
    suspend fun restoreFromJson(jsonString: String): RestoreResult = withContext(Dispatchers.IO) {
        try {
            val backup = gson.fromJson(jsonString, BackupData::class.java)
            // খালি ব্যাকআপ দিয়ে ফোনের ডাটা মুছে ফেলা যাবে না
            if (backup == null || backup.recordCount() == 0) {
                return@withContext RestoreResult.EMPTY_BACKUP
            }

            // মুছে ফেলা ও নতুন করে সেভ করা একটাই ট্রানজেকশন: মাঝপথে সমস্যা হলে আগের ডাটাই থেকে যাবে
            database.withTransaction {
                database.transactionDao().clearAllTransactions()
                database.budgetDao().clearAllBudgets()
                database.roughDao().clearAllRough()
                database.shoppingDao().clearAll()
                database.accountDao().clearAll()
                database.categoryDao().clearAll()

                backup.accounts.forEach { database.accountDao().insert(it) }
                database.accountDao().ensureDefault()
                val accountIds = backup.accounts.mapTo(mutableSetOf(Account.DEFAULT_ID)) { it.id }

                backup.transactions.forEach {
                    // 4.4.0-এর আগের ব্যাকআপে অ্যাকাউন্ট নেই, সেগুলো "ক্যাশ"-এ যাবে
                    val accountId = if (it.accountId in accountIds) it.accountId else Account.DEFAULT_ID
                    database.transactionDao().insertTransaction(
                        it.withLegacySettlementFlag().copy(accountId = accountId)
                    )
                }
                backup.customCategories.forEach { database.categoryDao().insert(it) }
                backup.budgets.forEach { database.budgetDao().insertBudget(it) }
                backup.roughTransactions.forEach { database.roughDao().insertRough(it) }
                backup.shoppingItems.forEach { database.shoppingDao().insertItem(it) }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext RestoreResult.FAILED
        }

        // আগের ডাটার রিমাইন্ডার বাদ দিয়ে রিস্টোর করা দেনা-পাওনার রিমাইন্ডার বসানো
        ReminderScheduler.rebuildDebtReminders(context)
        RestoreResult.SUCCESS
    }
}
