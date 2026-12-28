package com.almamun252.nikhuthisab.model

import androidx.annotation.Keep
import androidx.room.Entity
import androidx.room.PrimaryKey

/** টাকা রাখার একটা জায়গা বা আলাদা হিসাব: ক্যাশ, বিকাশ, ব্যাংক, সাইড বিজনেস ইত্যাদি। */
@Keep
@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String = "",               // খালি থাকলে অ্যাপের ভাষায় "ক্যাশ" দেখানো হয়
    val icon: String = "cash",
    val color: Long = DEFAULT_COLOR,
    val openingBalance: Double = 0.0,    // অ্যাকাউন্ট খোলার সময় যত টাকা ছিল
    val includeInMain: Boolean = true,   // মূল ব্যালেন্সে যোগ হবে কি না
    val isArchived: Boolean = false      // লুকানো: নতুন লেনদেনে বাছা যায় না, পুরোনো হিসাব থাকে
) {
    companion object {
        /** "ক্যাশ"। আগের সব লেনদেন এখানে, তাই এটা কখনো ডিলিট করা যায় না। */
        const val DEFAULT_ID = 1
        const val DEFAULT_COLOR = 0xFF10B981L

        const val INSERT_DEFAULT_SQL =
            "INSERT OR IGNORE INTO accounts (id, name, icon, color, openingBalance, includeInMain, isArchived) " +
                "VALUES ($DEFAULT_ID, '', 'cash', 4279286145, 0, 1, 0)"
    }
}
