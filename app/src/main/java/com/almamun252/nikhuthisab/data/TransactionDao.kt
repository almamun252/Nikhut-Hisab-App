package com.almamun252.nikhuthisab.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.almamun252.nikhuthisab.model.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {

    // ১. নতুন হিসাব ডেটাবেসে সেভ করার জন্য
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: Transaction): Long // নতুন এন্ট্রির আসল id ফেরত দেয়

    // ২. কোনো হিসাব আপডেট বা এডিট করার জন্য
    @Update
    suspend fun updateTransaction(transaction: Transaction)

    // ৩. কোনো হিসাব ডাটাবেস থেকে একেবারে মুছে ফেলার জন্য (Hard Delete)
    @Delete
    suspend fun deleteTransaction(transaction: Transaction)

    // ৪. সবগুলো হিসাব একসাথে দেখার জন্য (যেগুলো ইউজার ডিলিট করেনি সেগুলোই শুধু দেখাবে)
    @Query("SELECT * FROM transactions WHERE isDeleted = 0 ORDER BY date DESC")
    fun getAllTransactions(): Flow<List<Transaction>>

    // ৫. বর্তমান ক্যাশ ব্যালেন্স = (আয় - ব্যয়) + ধার নেওয়া - ধার দেওয়া + ফেরত পাওয়া - শোধ করা
    // ধার শোধের টাকা settledAmount থেকে গোনা হয়, তাই শোধের হিস্ট্রি এন্ট্রি (isDebtSettlement) বাদ
    @Query("""
        SELECT COALESCE(SUM(
            CASE type
                WHEN 'Income' THEN CASE WHEN isDebtSettlement = 0 THEN amount ELSE 0.0 END
                WHEN 'Expense' THEN CASE WHEN isDebtSettlement = 0 THEN -amount ELSE 0.0 END
                WHEN 'Borrowing' THEN amount - settledAmount
                WHEN 'Lending' THEN settledAmount - amount
                ELSE 0.0
            END
        ), 0.0)
        FROM transactions 
        WHERE isDeleted = 0
    """)
    fun getCurrentBalance(): Flow<Double>

    // ৬. নির্দিষ্ট কোনো মাসের বা সময়ের ব্যালেন্স দেখার জন্য (যেমন: শুধু মে মাসের ব্যালেন্স)
    @Query("""
        SELECT COALESCE(
            SUM(CASE WHEN type = 'Income' THEN amount ELSE 0.0 END) - 
            SUM(CASE WHEN type = 'Expense' THEN amount ELSE 0.0 END), 
        0.0) 
        FROM transactions 
        WHERE isDeleted = 0 AND date BETWEEN :startDate AND :endDate
    """)
    fun getBalanceForPeriod(startDate: Long, endDate: Long): Flow<Double>

    // ৭. অনলাইন সিঙ্ক (Hostinger) এর জন্য: যেসব ডেটা এখনো সার্ভারে যায়নি সেগুলো খুঁজে বের করার কোয়েরি
    @Query("SELECT * FROM transactions WHERE isSynced = 0")
    suspend fun getUnsyncedTransactions(): List<Transaction>

    @Query("DELETE FROM transactions")
    suspend fun clearAllTransactions()

    // ধার শোধ: মূল ধার আপডেট ও হিস্ট্রি এন্ট্রি একসাথে সেভ হবে, নাহলে কোনোটাই না
    @androidx.room.Transaction
    suspend fun recordRepayment(updatedDebt: Transaction, payment: Transaction) {
        updateTransaction(updatedDebt)
        insertTransaction(payment)
    }
}
