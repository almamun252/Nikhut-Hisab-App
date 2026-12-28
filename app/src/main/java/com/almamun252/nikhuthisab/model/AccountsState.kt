package com.almamun252.nikhuthisab.model

/** কোন অ্যাকাউন্টের লেনদেন দেখানো হবে। নির্দিষ্ট অ্যাকাউন্টের জন্য তার id ব্যবহার হয়। */
object AccountFilter {
    const val ALL = 0
    const val MAIN = -1 // মূল ব্যালেন্সে টিক দেওয়া সব অ্যাকাউন্ট
}

/** অ্যাকাউন্ট, তাদের ব্যালেন্স এবং মূল ব্যালেন্সের সেটিংস একসাথে। */
data class AccountsState(
    val accounts: List<Account> = emptyList(),
    val balances: Map<Int, Double> = emptyMap(),
    val usedAccountIds: Set<Int> = emptySet(),
    val showMainBalance: Boolean = true,
    val lastAccountId: Int = Account.DEFAULT_ID
) {
    val visible: List<Account> = accounts.filter { !it.isArchived }
    val mainAccounts: List<Account> = accounts.filter { it.includeInMain }
    private val mainIds: Set<Int> = mainAccounts.mapTo(mutableSetOf()) { it.id }

    val mainBalance: Double = mainAccounts.sumOf { balanceOf(it.id) }

    /** নতুন লেনদেনে যেটা আগে থেকে বাছা থাকবে। */
    val defaultAccountId: Int =
        (visible.find { it.id == lastAccountId } ?: visible.firstOrNull())?.id ?: Account.DEFAULT_ID

    fun balanceOf(id: Int): Double = balances[id] ?: 0.0

    fun find(id: Int?): Account? = accounts.find { it.id == id }

    fun isInMain(transaction: Transaction): Boolean = transaction.accountId in mainIds

    fun matches(transaction: Transaction, filter: Int): Boolean = when {
        // একটাই অ্যাকাউন্ট থাকলে ফিল্টার দেখানো হয় না
        filter == AccountFilter.ALL || accounts.size <= 1 -> true
        filter == AccountFilter.MAIN -> isInMain(transaction) || transaction.toAccountId in mainIds
        else -> transaction.accountId == filter || transaction.toAccountId == filter
    }
}

/**
 * প্রতিটা অ্যাকাউন্টে এখন কত টাকা আছে।
 *
 * ধার শোধের মোট পরিমাণ মূল ধারের settledAmount-ই ঠিক করে, যাতে শোধের এন্ট্রি বদলালে বা মুছলেও
 * টাকা দুবার গোনা না হয়। শোধের এন্ট্রি (debtId) শুধু বলে দেয় টাকাটা কোন অ্যাকাউন্টে গেছে বা এসেছে;
 * যেটুকুর এন্ট্রি নেই (পুরোনো ভার্সনের হিসাব) সেটুকু ধারের নিজের অ্যাকাউন্টে ধরা হয়।
 */
fun accountBalances(accounts: List<Account>, transactions: List<Transaction>): Map<Int, Double> {
    val result = accounts.associateTo(mutableMapOf()) { it.id to it.openingBalance }
    fun add(accountId: Int, amount: Double) {
        result[accountId] = (result[accountId] ?: 0.0) + amount
    }

    val debts = transactions.filter { it.type == "Lending" || it.type == "Borrowing" }.associateBy { it.id }
    val linkedPayments = mutableMapOf<Int, Double>()

    for (tx in transactions) when (tx.type) {
        "Income", "Expense" -> {
            val debt = debts[tx.debtId]
            if (!tx.isDebtSettlement) {
                add(tx.accountId, if (tx.type == "Income") tx.amount else -tx.amount)
            } else if (debt != null) {
                add(tx.accountId, if (debt.type == "Lending") tx.amount else -tx.amount)
                linkedPayments[debt.id] = (linkedPayments[debt.id] ?: 0.0) + tx.amount
            }
        }
        "Transfer" -> {
            add(tx.accountId, -tx.amount)
            tx.toAccountId?.let { add(it, tx.amount) }
        }
    }
    for (debt in debts.values) {
        val outstanding = debt.amount - (debt.settledAmount - (linkedPayments[debt.id] ?: 0.0))
        add(debt.accountId, if (debt.type == "Lending") -outstanding else outstanding)
    }
    return result
}
