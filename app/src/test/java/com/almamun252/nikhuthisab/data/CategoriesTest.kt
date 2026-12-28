package com.almamun252.nikhuthisab.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.WorkManagerTestInitHelper
import com.almamun252.nikhuthisab.clearForTest
import com.almamun252.nikhuthisab.model.Budget
import com.almamun252.nikhuthisab.model.CustomCategory
import com.almamun252.nikhuthisab.model.RoughTransaction
import com.almamun252.nikhuthisab.model.categoryOptions
import com.almamun252.nikhuthisab.savedTransactions
import com.almamun252.nikhuthisab.tx
import com.almamun252.nikhuthisab.utils.BackupRestoreManager
import com.almamun252.nikhuthisab.utils.RestoreResult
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
class CategoriesTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val db = AppDatabase.getDatabase(app)
    private val dao = db.categoryDao()

    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app)
        db.clearForTest()
    }

    private suspend fun saved() = dao.getAll().first()

    private fun options(custom: List<CustomCategory>, used: List<String> = emptyList(), isIncome: Boolean = false) =
        categoryOptions(listOf("Food"), custom, used, isIncome, "Other")

    @Test fun ownCategoriesAppearOnlyForTheirType() {
        val custom = listOf(CustomCategory(1, "Kids"), CustomCategory(2, "Rent received", isIncome = true))
        assertEquals(listOf("Food", "Kids", "Other"), options(custom, used = listOf("Kids", "Food")))
        assertEquals(listOf("Food", "Rent received", "Other"), options(custom, isIncome = true))
    }

    @Test fun deletedCategoryLeavesTheListEvenWhenRecordsUseIt() {
        val custom = listOf(CustomCategory(1, "Kids", isHidden = true))
        assertEquals(listOf("Food", "Other"), options(custom, used = listOf("Kids")))
    }

    @Test fun addingADeletedNameBringsItBack() = runBlocking {
        dao.add("Kids", false)
        dao.insert(saved().single().copy(isHidden = true))
        dao.add("Kids", false)
        assertEquals(listOf("Kids" to false), saved().map { it.name to it.isHidden })
    }

    @Test fun renamingUpdatesRecordsBudgetsAndRoughEntries() = runBlocking {
        dao.add("Kids", false)
        db.transactionDao().insertTransaction(tx("Toy", 100.0, "Expense", id = 1, category = "Kids"))
        db.transactionDao().insertTransaction(tx("Gift", 50.0, "Income", id = 2, category = "Kids"))
        db.budgetDao().insertBudget(Budget(category = "Kids", limitAmount = 500.0, monthYear = "01-2026"))
        db.roughDao().insertRough(RoughTransaction(title = "Snack", amount = 5.0, category = "Kids", note = "", date = 1))

        assertTrue(dao.rename(saved().single(), "Children"))

        assertEquals(listOf("Children"), saved().map { it.name })
        assertEquals(mapOf(1 to "Children", 2 to "Kids"), db.savedTransactions().associate { it.id to it.category })
        assertEquals(listOf("Children"), db.budgetDao().getAllBudgets().first().map { it.category })
        assertEquals(listOf("Children"), db.roughDao().getAllRough().first().map { it.category })
    }

    @Test fun renamingToAnotherOwnCategoryIsRefused() = runBlocking {
        dao.add("Kids", false)
        dao.add("Shop", false)
        assertFalse(dao.rename(saved().first(), "Shop"))
        assertEquals(listOf("Kids", "Shop"), saved().map { it.name })
    }

    @Test fun backupKeepsOwnCategories() = runBlocking {
        dao.add("Kids", false)
        dao.add("Shop", true)
        val before = saved()
        val manager = BackupRestoreManager(app)
        val json = manager.toJson(manager.createBackup())
        db.clearForTest()
        assertEquals(RestoreResult.SUCCESS, manager.restoreFromJson(json))
        assertEquals(before, saved())
    }
}
