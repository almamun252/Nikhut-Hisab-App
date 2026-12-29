package com.almamun252.nikhuthisab.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val title: String,
    val amount: Double,
    val type: String, // "Income", "Expense", "Lending", "Borrowing", "Transfer"
    val category: String,
    val date: Long,
    val note: String? = null, // <-- শর্ট নোট

    // --- দেনা-পাওনা ফিচারের জন্য নতুন যোগ করা ফিল্ডসমূহ ---
    val dueDate: Long? = null,      // টাকা ফেরত দেওয়ার/পাওয়ার সম্ভাব্য তারিখ (ডেডলাইন)
    val settledAmount: Double = 0.0, // এ পর্যন্ত কত টাকা আংশিক বা সম্পূর্ণ পরিশোধ করা হয়েছে

    // --- অনলাইন ব্যাকআপ (Sync) এর জন্য নতুন ফিল্ডসমূহ ---
    val userId: String = "",               // ইউজারের ফায়ারবেস UID
    val isSynced: Boolean = false,         // সার্ভারে আপলোড হয়েছে কি না
    val isDeleted: Boolean = false,        // ইউজার ডিলিট করেছে কি না (Soft Delete)
    val updatedAt: Long = System.currentTimeMillis(), // সর্বশেষ আপডেটের সময়

    // ধার শোধ/ফেরতের হিস্ট্রি এন্ট্রি কি না। এই টাকা মূল ধারের settledAmount-এ আগেই গোনা হয়,
    // তাই ব্যালেন্সে আবার যোগ-বিয়োগ করা হয় না।
    val isDebtSettlement: Boolean = false,

    // --- অ্যাকাউন্ট (ক্যাশ, বিকাশ, ব্যাংক, আলাদা ব্যবসা) ---
    val accountId: Int = Account.DEFAULT_ID, // টাকা যেখানে এসেছে বা যেখান থেকে গেছে
    val toAccountId: Int? = null,            // শুধু "Transfer": টাকা যে অ্যাকাউন্টে গেছে
    val debtId: Int? = null,                 // শোধের এন্ট্রি হলে কোন ধারের

    // টাকার ঘরে যেভাবে হিসাব লেখা হয়েছিল, যেমন "170+70+50"। শুধু সংখ্যা লিখলে null
    val amountExpression: String? = null
)

/** Text that versions 4.2.0 and 4.2.1 wrote on repayment entries before [Transaction.isDebtSettlement] existed. */
object DebtSettlementText {
    const val NOTE = "আংশিক/সম্পূর্ণ ধার নিষ্পত্তি"
    const val LENDING_SUFFIX = " (ধার ফেরত)"
    const val BORROWING_SUFFIX = " (ধার পরিশোধ)"
    val LOAN_CATEGORIES = listOf("ধার/লোন", "Loan/Borrow")
}

/** Marks repayment entries from backups made by 4.2.0/4.2.1. Keep in step with MIGRATION_6_7. */
fun Transaction.withLegacySettlementFlag(): Transaction {
    if (isDebtSettlement || (type != "Income" && type != "Expense")) return this
    val suffix = if (type == "Income") DebtSettlementText.LENDING_SUFFIX else DebtSettlementText.BORROWING_SUFFIX
    val isSettlement = note == DebtSettlementText.NOTE ||
            (title.endsWith(suffix) && category in DebtSettlementText.LOAN_CATEGORIES)
    return if (isSettlement) copy(isDebtSettlement = true) else this
}
