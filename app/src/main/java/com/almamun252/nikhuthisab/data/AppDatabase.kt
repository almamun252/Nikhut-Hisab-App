package com.almamun252.nikhuthisab.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.almamun252.nikhuthisab.model.Account
import com.almamun252.nikhuthisab.model.Budget
import com.almamun252.nikhuthisab.model.CustomCategory
import com.almamun252.nikhuthisab.model.DebtSettlementText
import com.almamun252.nikhuthisab.model.RoughTransaction
import com.almamun252.nikhuthisab.model.ShoppingItem
import com.almamun252.nikhuthisab.model.Transaction

// ভার্সন 10 করা হলো
@Database(entities = [Transaction::class, Budget::class, RoughTransaction::class, ShoppingItem::class, Account::class, CustomCategory::class], version = 10, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {

    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun roughDao(): RoughDao
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun shoppingDao(): ShoppingDao // নতুন ডাও যুক্ত করা হলো

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        // মাইগ্রেশন (১ থেকে ২)
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE transactions ADD COLUMN userId TEXT NOT NULL DEFAULT ''")
                database.execSQL("ALTER TABLE transactions ADD COLUMN isSynced INTEGER NOT NULL DEFAULT 0")
                database.execSQL("ALTER TABLE transactions ADD COLUMN isDeleted INTEGER NOT NULL DEFAULT 0")
                val currentTime = System.currentTimeMillis()
                database.execSQL("ALTER TABLE transactions ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT $currentTime")
            }
        }

        // মাইগ্রেশন (২ থেকে ৩) - বাজেট টেবিল
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `budgets` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `category` TEXT NOT NULL, 
                        `limitAmount` REAL NOT NULL, 
                        `monthYear` TEXT NOT NULL, 
                        `isSynced` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        // মাইগ্রেশন (৩ থেকে ৪) - রাফ খাতা টেবিল
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `rough_transactions` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `title` TEXT NOT NULL, 
                        `amount` REAL NOT NULL, 
                        `date` INTEGER NOT NULL, 
                        `isMovedToMain` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        // মাইগ্রেশন (৪ থেকে ৫) - ক্যাটাগরি এবং নোট যোগ করা
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE rough_transactions ADD COLUMN category TEXT NOT NULL DEFAULT 'অন্যান্য'")
                database.execSQL("ALTER TABLE rough_transactions ADD COLUMN note TEXT NOT NULL DEFAULT ''")
            }
        }

        // নতুন মাইগ্রেশন (৫ থেকে ৬) - বাজারের ফর্দ টেবিল তৈরি করার জন্য
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shopping_list` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, 
                        `name` TEXT NOT NULL, 
                        `estimatedPrice` REAL NOT NULL DEFAULT 0.0, 
                        `actualPrice` REAL NOT NULL DEFAULT 0.0, 
                        `note` TEXT NOT NULL DEFAULT '', 
                        `isPurchased` INTEGER NOT NULL DEFAULT 0,
                        `isMovedToMain` INTEGER NOT NULL DEFAULT 0,
                        `dateAdded` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        // মাইগ্রেশন (৬ থেকে ৭) - ধার শোধের এন্ট্রি আলাদা করে চিহ্নিত করা, যাতে ব্যালেন্সে দুবার গোনা না হয়
        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL("ALTER TABLE transactions ADD COLUMN isDebtSettlement INTEGER NOT NULL DEFAULT 0")
                val (loanBn, loanEn) = DebtSettlementText.LOAN_CATEGORIES
                database.execSQL(
                    """
                    UPDATE transactions SET isDebtSettlement = 1
                    WHERE type IN ('Income', 'Expense') AND (
                        note = ?
                        OR (category IN (?, ?) AND (
                            (type = 'Income' AND title LIKE '%' || ?)
                            OR (type = 'Expense' AND title LIKE '%' || ?)
                        ))
                    )
                    """.trimIndent(),
                    arrayOf<Any>(
                        DebtSettlementText.NOTE, loanBn, loanEn,
                        DebtSettlementText.LENDING_SUFFIX, DebtSettlementText.BORROWING_SUFFIX
                    )
                )
            }
        }

        // মাইগ্রেশন (৭ থেকে ৮) - অ্যাকাউন্ট। আগের সব লেনদেন "ক্যাশ"-এ থাকবে, তাই ব্যালেন্স বদলাবে না
        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `accounts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `icon` TEXT NOT NULL,
                        `color` INTEGER NOT NULL,
                        `openingBalance` REAL NOT NULL,
                        `includeInMain` INTEGER NOT NULL,
                        `isArchived` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                database.execSQL(Account.INSERT_DEFAULT_SQL)
                database.execSQL("ALTER TABLE transactions ADD COLUMN accountId INTEGER NOT NULL DEFAULT ${Account.DEFAULT_ID}")
                database.execSQL("ALTER TABLE transactions ADD COLUMN toAccountId INTEGER")
                database.execSQL("ALTER TABLE transactions ADD COLUMN debtId INTEGER")
            }
        }

        // মাইগ্রেশন (৮ থেকে ৯) - নিজের বানানো ক্যাটাগরি
        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(database: SupportSQLiteDatabase) {
                database.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `custom_categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `isIncome` INTEGER NOT NULL,
                        `isHidden` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        // মাইগ্রেশন (৯ থেকে ১০) - টাকার ঘরে লেখা হিসাব, এডিটের সময় সেভাবেই দেখানোর জন্য
        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(database: SupportSQLiteDatabase) {
                for (table in listOf("transactions", "rough_transactions", "shopping_list")) {
                    database.execSQL("ALTER TABLE $table ADD COLUMN amountExpression TEXT")
                }
            }
        }

        // নতুন ইনস্টলে "ক্যাশ" অ্যাকাউন্ট তৈরি করা
        val CREATE_DEFAULT_ACCOUNT = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) = db.execSQL(Account.INSERT_DEFAULT_SQL)
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE?.let { return it }
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "nikhut_hisab_database"
                )
                    // এখানে নতুন MIGRATION_9_10 যুক্ত করা হলো
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10)
                    .addCallback(CREATE_DEFAULT_ACCOUNT)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}