package com.almamun252.nikhuthisab.model

import androidx.annotation.Keep

@Keep
data class BackupData(
    val transactions: List<Transaction> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val roughTransactions: List<RoughTransaction> = emptyList(),
    val shoppingItems: List<ShoppingItem> = emptyList(),
    val accounts: List<Account> = emptyList(), // 4.4.0-এর আগের ব্যাকআপে থাকে না
    val customCategories: List<CustomCategory> = emptyList(), // 4.5.0-এর আগের ব্যাকআপে থাকে না
    val backupTimestamp: Long = System.currentTimeMillis() // ব্যাকআপের সময় মনে রাখার জন্য
) {
    fun recordCount(): Int =
        transactions.size + budgets.size + roughTransactions.size + shoppingItems.size +
            customCategories.count { !it.isHidden } +
            // প্রতিটা নতুন ফোনেই খালি "ক্যাশ" থাকে, সেটা ইউজারের হিসাব নয়
            accounts.count { it.id != Account.DEFAULT_ID || it.openingBalance != 0.0 }
}
