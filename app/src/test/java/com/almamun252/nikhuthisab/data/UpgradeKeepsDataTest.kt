package com.almamun252.nikhuthisab.data

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.almamun252.nikhuthisab.savedTransactions
import com.almamun252.nikhuthisab.utils.BackupRestoreManager
import com.almamun252.nikhuthisab.utils.RestoreResult
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Installing a new version over 4.5.0 (schema 9) must leave every stored value as it was. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class UpgradeKeepsDataTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val file = app.getDatabasePath("nikhut_hisab_database")

    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        closeApp()
        file.parentFile!!.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            VERSION_9.forEach(old::execSQL)
            old.version = 9
        }
    }

    @After fun closeApp() {
        val instance = AppDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }
        (instance.get(null) as AppDatabase?)?.close()
        instance.set(null, null)
        app.deleteDatabase(file.name)
    }

    /** table → rows → column values, read without Room */
    private fun contents(): Map<String, List<Map<String, String?>>> =
        SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            TABLES.associateWith { table ->
                db.rawQuery("SELECT * FROM $table ORDER BY id", null).use { c ->
                    generateSequence { if (c.moveToNext()) c else null }
                        .map { row -> row.columnNames.indices.associate { row.getColumnName(it) to row.getString(it) } }
                        .toList()
                }
            }
        }

    @Test fun everyValueSurvivesTheUpgrade() {
        val before = contents()
        assertEquals(listOf(5, 1, 1, 2, 2, 2), TABLES.map { before.getValue(it).size })

        val db = AppDatabase.getDatabase(app) // the same code path as the real app
        assertEquals(5, db.savedTransactions().size)
        db.savedTransactions().forEach { assertNull(it.amountExpression) }
        db.close()

        val after = contents().mapValues { (_, rows) -> rows.map { it - "amountExpression" } }
        assertEquals(before, after)
    }

    @Test fun aFailedUpgradeLeavesTheOldDataUntouched() {
        val before = contents()
        val broken = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE transactions ADD COLUMN amountExpression TEXT")
                database.execSQL("DELETE FROM transactions")
                throw IllegalStateException("stopped half way")
            }
        }
        val db = Room.databaseBuilder(app, AppDatabase::class.java, file.name).addMigrations(broken).build()
        assertThrows(IllegalStateException::class.java) { db.openHelper.writableDatabase }
        db.close()
        assertEquals(before, contents())
    }

    @Test fun backupFromTheOldVersionRestoresCompletely() = runBlocking {
        val manager = BackupRestoreManager(app)
        val before = AppDatabase.getDatabase(app).savedTransactions()
        val json = JsonParser.parseString(manager.toJson(manager.createBackup())).asJsonObject
        for (list in listOf("transactions", "roughTransactions", "shoppingItems")) {
            json.getAsJsonArray(list).forEach { it.asJsonObject.remove("amountExpression") }
        }
        assertEquals(RestoreResult.SUCCESS, manager.restoreFromJson(json.toString()))
        assertEquals(before, AppDatabase.getDatabase(app).savedTransactions())
    }

    @Test fun calculationSurvivesBackupAndRestore() = runBlocking {
        val db = AppDatabase.getDatabase(app)
        val first = db.savedTransactions().first()
        db.transactionDao().updateTransaction(first.copy(amount = 290.0, amountExpression = "170+70+50"))
        val before = db.savedTransactions()
        val manager = BackupRestoreManager(app)
        val json = manager.toJson(manager.createBackup())
        db.transactionDao().clearAllTransactions()
        assertEquals(RestoreResult.SUCCESS, manager.restoreFromJson(json))
        assertEquals(before, db.savedTransactions())
    }

    private companion object {
        val TABLES = listOf("transactions", "budgets", "rough_transactions", "shopping_list", "accounts", "custom_categories")

        // What 4.5.0 creates on a fresh install, with sample records
        val VERSION_9 = listOf(
            "CREATE TABLE `transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `amount` REAL NOT NULL, `type` TEXT NOT NULL, `category` TEXT NOT NULL, `date` INTEGER NOT NULL, `note` TEXT, `dueDate` INTEGER, `settledAmount` REAL NOT NULL, `userId` TEXT NOT NULL, `isSynced` INTEGER NOT NULL, `isDeleted` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, `isDebtSettlement` INTEGER NOT NULL, `accountId` INTEGER NOT NULL, `toAccountId` INTEGER, `debtId` INTEGER)",
            "CREATE TABLE `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `category` TEXT NOT NULL, `limitAmount` REAL NOT NULL, `monthYear` TEXT NOT NULL, `isSynced` INTEGER NOT NULL)",
            "CREATE TABLE `rough_transactions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `amount` REAL NOT NULL, `category` TEXT NOT NULL, `note` TEXT NOT NULL, `date` INTEGER NOT NULL, `isMovedToMain` INTEGER NOT NULL)",
            "CREATE TABLE `shopping_list` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `estimatedPrice` REAL NOT NULL, `actualPrice` REAL NOT NULL, `note` TEXT NOT NULL, `isPurchased` INTEGER NOT NULL, `isMovedToMain` INTEGER NOT NULL, `dateAdded` INTEGER NOT NULL)",
            "CREATE TABLE `accounts` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `icon` TEXT NOT NULL, `color` INTEGER NOT NULL, `openingBalance` REAL NOT NULL, `includeInMain` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL)",
            "CREATE TABLE `custom_categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `isIncome` INTEGER NOT NULL, `isHidden` INTEGER NOT NULL)",
            "INSERT INTO accounts VALUES (1, '', 'cash', 4279286145, 0, 1, 0), (2, 'কাপড়ের দোকান', 'business', 4279548070, 1500.5, 0, 1)",
            "INSERT INTO custom_categories VALUES (1, 'বাচ্চার খরচ', 0, 0), (2, 'ভাড়া পাই', 1, 1)",
            "INSERT INTO budgets VALUES (1, 'খাবার', 5000.0, '12-2026', 0)",
            "INSERT INTO rough_transactions VALUES (4, 'চা', 20.0, 'খাবার', 'নোট', 1760000000001, 1)",
            "INSERT INTO shopping_list VALUES (1, 'চাল', 600.0, 0.0, '', 0, 0, 1760000000002), (2, 'ডিম', 150.0, 145.5, 'ক, খ', 1, 1, 1760000000003)",
            "INSERT INTO transactions VALUES (3, 'বেতন', 32000.0, 'Income', 'বেতন', 1760000000004, NULL, NULL, 0, '', 0, 0, 11, 0, 1, NULL, NULL)",
            "INSERT INTO transactions VALUES (5, '-', 166.67, 'Expense', 'বাচ্চার খরচ', 1760000000005, 'খেলনা', NULL, 0, '', 0, 0, 12, 0, 2, NULL, NULL)",
            "INSERT INTO transactions VALUES (7, 'করিম', 5000.0, 'Lending', 'ধার দিয়েছি', 1760000000006, NULL, 1790000000000, 2000.0, '', 0, 0, 13, 0, 1, NULL, NULL)",
            "INSERT INTO transactions VALUES (8, 'করিম (ধার ফেরত)', 2000.0, 'Income', 'ধার/লোন', 1760000000007, 'x', NULL, 0, '', 0, 0, 14, 1, 2, NULL, 7)",
            "INSERT INTO transactions VALUES (9, 'ক্যাশ → দোকান', 700.0, 'Transfer', 'টাকা সরান', 1760000000008, NULL, NULL, 0, '', 0, 0, 15, 0, 1, 2, NULL)",
        )
    }
}
