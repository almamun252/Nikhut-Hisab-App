package com.almamun252.nikhuthisab.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.almamun252.nikhuthisab.model.CustomCategory
import kotlinx.coroutines.flow.Flow

@Dao
interface CategoryDao {
    @Query("SELECT * FROM custom_categories ORDER BY id")
    fun getAll(): Flow<List<CustomCategory>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(category: CustomCategory)

    @Delete
    suspend fun remove(category: CustomCategory)

    @Query("SELECT * FROM custom_categories WHERE name = :name AND isIncome = :isIncome LIMIT 1")
    suspend fun find(name: String, isIncome: Boolean): CustomCategory?

    /** আগে ডিলিট করা একই নাম থাকলে সেটাই ফিরে আসে। */
    @Transaction
    suspend fun add(name: String, isIncome: Boolean) {
        val existing = find(name, isIncome)
        insert(existing?.copy(isHidden = false) ?: CustomCategory(name = name, isIncome = isIncome))
    }

    /** নাম বদলালে আগের লেনদেন, বাজেট ও রাফ খাতাতেও বদলায়। নামটা আগে থেকে থাকলে false। */
    @Transaction
    suspend fun rename(category: CustomCategory, newName: String): Boolean {
        val existing = find(newName, category.isIncome)
        if (existing != null && existing.id != category.id) {
            if (!existing.isHidden) return false
            remove(existing)
        }
        insert(category.copy(name = newName))
        renameInTransactions(category.name, newName, if (category.isIncome) "Income" else "Expense")
        if (!category.isIncome) {
            renameInBudgets(category.name, newName)
            renameInRough(category.name, newName)
        }
        return true
    }

    @Query("UPDATE transactions SET category = :newName WHERE category = :oldName AND type = :type AND isDebtSettlement = 0")
    suspend fun renameInTransactions(oldName: String, newName: String, type: String)

    @Query("UPDATE budgets SET category = :newName WHERE category = :oldName")
    suspend fun renameInBudgets(oldName: String, newName: String)

    @Query("UPDATE rough_transactions SET category = :newName WHERE category = :oldName")
    suspend fun renameInRough(oldName: String, newName: String)

    @Query("DELETE FROM custom_categories")
    suspend fun clearAll()
}
