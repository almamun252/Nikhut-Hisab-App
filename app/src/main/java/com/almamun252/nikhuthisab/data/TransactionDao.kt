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
