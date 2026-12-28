package com.almamun252.nikhuthisab.utils

import com.almamun252.nikhuthisab.model.BackupData
import com.google.gson.Gson

/** Result of comparing this phone's data with the backup already stored in Drive. */
sealed interface BackupCheck {
    data object SafeToUpload : BackupCheck

    /** This phone has no records; [remoteRecords] is null when the stored backup is unreadable. */
    data class LocalEmpty(val remoteRecords: Int?) : BackupCheck

    /** The stored backup belongs to a different set of records and would be lost if replaced. */
    data class DifferentData(val localRecords: Int, val remoteRecords: Int?) : BackupCheck
}

/**
 * There is only one backup file per account, so uploading replaces the previous one. A new or
 * cleared phone must therefore not overwrite a good backup before the user has restored it.
 */
object BackupGuard {
    private val gson = Gson()

    fun check(local: BackupData, remoteJson: String?): BackupCheck {
        val remote = if (remoteJson.isNullOrBlank()) BackupData() else parse(remoteJson)
        val localCount = local.recordCount()
        val remoteCount = remote?.recordCount()

        if (localCount == 0) return BackupCheck.LocalEmpty(remoteCount)
        if (remote == null) return BackupCheck.DifferentData(localCount, null)
        if (remoteCount == 0) return BackupCheck.SafeToUpload

        // Transactions identify a ledger best; other lists are often cleared on purpose.
        val transactionsOnly = remote.transactions.isNotEmpty()
        val remoteKeys = remote.keys(transactionsOnly)
        val localKeys = local.keys(transactionsOnly)
        val matching = remoteKeys.count { it in localKeys }
        // The same ledger matches almost completely (minus recent deletions or date edits);
        // an unrelated one matches almost nothing, because dates are stored in milliseconds.
        return if (matching * 2 >= remoteKeys.size) BackupCheck.SafeToUpload
        else BackupCheck.DifferentData(localCount, remoteCount)
    }

    private fun parse(json: String): BackupData? = try {
        gson.fromJson(json, BackupData::class.java)?.also { it.recordCount() } ?: BackupData()
    } catch (e: RuntimeException) {
        null
    }

    private fun BackupData.keys(transactionsOnly: Boolean): Set<String> {
        val keys = transactions.mapTo(mutableSetOf()) { "t:${it.id}:${it.type}:${it.date}" }
        if (!transactionsOnly) {
            budgets.mapTo(keys) { "b:${it.id}:${it.category}:${it.monthYear}" }
            roughTransactions.mapTo(keys) { "r:${it.id}:${it.date}" }
            shoppingItems.mapTo(keys) { "s:${it.id}:${it.dateAdded}" }
            customCategories.mapTo(keys) { "c:${it.id}:${it.isIncome}:${it.name}" }
            accounts.mapTo(keys) { "a:${it.id}:${it.name}" }
        }
        return keys
    }
}
