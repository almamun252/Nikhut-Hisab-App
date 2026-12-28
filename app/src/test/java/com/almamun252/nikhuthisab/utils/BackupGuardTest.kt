package com.almamun252.nikhuthisab.utils

import com.almamun252.nikhuthisab.model.BackupData
import com.almamun252.nikhuthisab.model.ShoppingItem
import com.almamun252.nikhuthisab.tx
import com.google.gson.Gson
import org.junit.Assert.assertEquals
import org.junit.Test

class BackupGuardTest {
    private val ledger = (1..100).map { tx("Entry $it", 10.0, "Expense", id = it) }
    private fun json(data: BackupData) = Gson().toJson(data)

    @Test fun newPhoneWithNoRecordsDoesNotReplaceBackup() =
        assertEquals(BackupCheck.LocalEmpty(100), BackupGuard.check(BackupData(), json(BackupData(ledger))))

    @Test fun newPhoneWithAFewRecordsDoesNotReplaceBackup() {
        val newPhone = BackupData(listOf(tx("Tea", 10.0, "Expense", id = 1, date = 1_790_000_000_000L)))
        assertEquals(BackupCheck.DifferentData(1, 100), BackupGuard.check(newPhone, json(BackupData(ledger))))
    }

    @Test fun anotherPersonsLargerLedgerDoesNotReplaceBackup() {
        val other = BackupData((1..500).map { tx("Other $it", 5.0, "Expense", id = it, date = 1_790_000_000_000L + it) })
        assertEquals(BackupCheck.DifferentData(500, 100), BackupGuard.check(other, json(BackupData(ledger))))
    }

    @Test fun everydayChangesAreUploaded() {
        val today = ledger.drop(10).map { it.copy(amount = 99.0, title = "Edited") } + tx("New", 1.0, "Income", id = 101)
        assertEquals(BackupCheck.SafeToUpload, BackupGuard.check(BackupData(today), json(BackupData(ledger))))
    }

    @Test fun clearingTheShoppingListDoesNotBlockBackup() {
        val items = (1..300).map { ShoppingItem(id = it, name = "Item", dateAdded = it.toLong()) }
        assertEquals(
            BackupCheck.SafeToUpload,
            BackupGuard.check(BackupData(ledger), json(BackupData(ledger, shoppingItems = items)))
        )
    }

    @Test fun firstBackupIsUploaded() {
        assertEquals(BackupCheck.SafeToUpload, BackupGuard.check(BackupData(ledger), null))
        assertEquals(BackupCheck.SafeToUpload, BackupGuard.check(BackupData(ledger), json(BackupData())))
        assertEquals(BackupCheck.LocalEmpty(0), BackupGuard.check(BackupData(), null))
    }

    @Test fun unreadableBackupIsNotReplacedSilently() {
        for (bad in listOf("{broken", "[1,2]", """{"transactions":null}""")) {
            assertEquals(BackupCheck.DifferentData(100, null), BackupGuard.check(BackupData(ledger), bad))
            assertEquals(BackupCheck.LocalEmpty(null), BackupGuard.check(BackupData(), bad))
        }
    }
}
