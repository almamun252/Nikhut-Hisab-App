package com.almamun252.nikhuthisab.worker

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.almamun252.nikhuthisab.DAY
import com.almamun252.nikhuthisab.clearForTest
import com.almamun252.nikhuthisab.data.AppDatabase
import com.almamun252.nikhuthisab.model.BackupData
import com.almamun252.nikhuthisab.savedTransactions
import com.almamun252.nikhuthisab.tx
import com.almamun252.nikhuthisab.utils.BackupRestoreManager
import com.almamun252.nikhuthisab.utils.RestoreResult
import com.almamun252.nikhuthisab.viewmodel.TransactionViewModel
import com.google.gson.Gson
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** Debt reminders through add, edit, repay, delete, update and restore. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class DebtReminderTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val due = System.currentTimeMillis() + 5 * DAY
    private lateinit var db: AppDatabase
    private lateinit var viewModel: TransactionViewModel

    @Before fun setUp() {
        WorkManagerTestInitHelper.initializeTestWorkManager(app, Configuration.Builder().build())
        db = AppDatabase.getDatabase(app)
        db.clearForTest()
        viewModel = TransactionViewModel(app)
    }

    private fun Job.finish() {
        val end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10)
        while (!isCompleted && System.nanoTime() < end) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        }
        assertTrue("save finished", isCompleted)
    }

    private fun pending(): List<WorkInfo> = WorkManager.getInstance(app)
        .getWorkInfosByTag(NotificationWorker::class.java.name).get()
        .filter { !it.state.isFinished && "daily_8pm_reminder_v2" !in it.tags }

    private fun reminderActive(id: Int) = WorkManager.getInstance(app)
        .getWorkInfosForUniqueWork("reminder_$id").get().any { !it.state.isFinished }

    private fun addDebt(dueDate: Long? = due) = run {
        viewModel.insertTransaction(tx("Karim", 1000.0, "Lending", due = dueDate)).finish()
        db.savedTransactions().single()
    }

    @Test fun addingADebtSchedulesUnderItsDatabaseId() {
        val saved = addDebt()
        assertTrue(reminderActive(saved.id))
        assertEquals(1, pending().size)
    }

    @Test fun editingKeepsExactlyOneReminder() {
        val saved = addDebt()
        viewModel.updateTransaction(saved.copy(amount = 1200.0)).finish()
        assertEquals(listOf(1200.0), db.savedTransactions().map { it.amount })
        assertTrue(reminderActive(saved.id))
        assertEquals(1, pending().size)
    }

    @Test fun removingTheDeadlineCancels() {
        val saved = addDebt()
        viewModel.updateTransaction(saved.copy(dueDate = null)).finish()
        assertEquals(0, pending().size)
    }

    @Test fun partialRepaymentKeepsAndFullRepaymentCancels() {
        val saved = addDebt()
        val half = saved.copy(settledAmount = 400.0)
        viewModel.recordRepayment(half, tx("Karim", 400.0, "Income", isSettlement = true)).finish()
        assertTrue(reminderActive(saved.id))
        viewModel.recordRepayment(saved.copy(settledAmount = 1000.0), tx("Karim", 600.0, "Income", isSettlement = true)).finish()
        assertEquals(0, pending().size)
        assertEquals(3, db.savedTransactions().size)
    }

    @Test fun partialRepaymentNearTheDeadlineDoesNotNotifyAgain() {
        val soon = tx("Karim", 1000.0, "Lending", id = 5, due = System.currentTimeMillis() + DAY / 2)
        runBlocking { db.transactionDao().insertTransaction(soon) }
        viewModel.recordRepayment(soon.copy(settledAmount = 1.0), tx("Karim", 1.0, "Income", isSettlement = true)).finish()
        assertEquals(0, pending().size)
    }

    @Test fun deletingCancels() {
        val saved = addDebt()
        viewModel.deleteTransaction(saved).finish()
        assertEquals(0, pending().size)
    }

    @Test fun updateFromOldVersionReplacesUnreachableReminders() {
        runBlocking {
            db.transactionDao().insertTransaction(tx("Karim", 1000.0, "Lending", id = 7, due = due))
            // Left by 4.2.1 for a debt that has since been deleted
            WorkManager.getInstance(app).enqueueUniqueWork(
                "reminder_-123456", ExistingWorkPolicy.REPLACE,
                OneTimeWorkRequestBuilder<NotificationWorker>().setInitialDelay(3, TimeUnit.DAYS).build()
            ).result.get()
            ReminderScheduler.scheduleDailyReminder(app)
            ReminderScheduler.rebuildLegacyDebtReminders(app)
        }
        assertTrue(reminderActive(7))
        assertEquals(1, pending().size)
        val daily = WorkManager.getInstance(app).getWorkInfosByTag("daily_8pm_reminder_v2").get()
        assertEquals("daily reminder survives", 1, daily.count { !it.state.isFinished })
    }

    private fun restore(json: String) = runBlocking { BackupRestoreManager(app).restoreFromJson(json) }

    @Test fun restoreReplacesPhoneDataAndReminders() {
        val old = addDebt()
        val backup = BackupData(
            listOf(
                tx("Rahim", 700.0, "Borrowing", id = 50, due = due),
                tx("Karim (ধার ফেরত)", 100.0, "Income", id = 51, category = "ধার/লোন", note = "আংশিক/সম্পূর্ণ ধার নিষ্পত্তি")
            )
        )
        // A 4.2.1 backup has no isDebtSettlement field
        val json = Gson().toJson(backup).replace(",\"isDebtSettlement\":false", "")
        assertTrue("isDebtSettlement" !in json)

        assertEquals(RestoreResult.SUCCESS, restore(json))
        val saved = db.savedTransactions().associateBy { it.id }
        assertEquals(setOf(50, 51), saved.keys)
        assertTrue(saved.getValue(51).isDebtSettlement)
        assertTrue(reminderActive(50))
        assertTrue(!reminderActive(old.id))
    }

    @Test fun failedOrEmptyRestoreKeepsPhoneData() {
        val saved = addDebt()
        val halfBroken = """{"transactions":[{"id":1,"title":"ok","amount":1.0,"type":"Income","category":"c","date":1,"settledAmount":0.0,"userId":"","isSynced":false,"isDeleted":false,"updatedAt":1},{"id":2}]}"""
        assertEquals(RestoreResult.FAILED, restore(halfBroken))
        assertEquals(RestoreResult.FAILED, restore("{broken"))
        assertEquals(RestoreResult.EMPTY_BACKUP, restore(Gson().toJson(BackupData())))
        assertEquals(RestoreResult.EMPTY_BACKUP, restore(""))
        assertEquals(listOf(saved), db.savedTransactions())
        assertTrue(reminderActive(saved.id))
    }

    @Test fun backupRoundTripKeepsEveryField() {
        addDebt()
        viewModel.insertTransaction(tx("Karim", 5.0, "Income", isSettlement = true)).finish()
        val before = db.savedTransactions()
        val manager = BackupRestoreManager(app)
        val json = runBlocking { manager.toJson(manager.createBackup()) }
        db.clearForTest()
        assertEquals(RestoreResult.SUCCESS, restore(json))
        assertEquals(before, db.savedTransactions())
    }
}
