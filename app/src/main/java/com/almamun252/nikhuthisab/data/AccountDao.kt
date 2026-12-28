package com.almamun252.nikhuthisab.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.almamun252.nikhuthisab.model.Account
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY id")
    fun getAll(): Flow<List<Account>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: Account): Long

    @Update
    suspend fun update(account: Account)

    @Delete
    suspend fun delete(account: Account)

    @Query("SELECT COUNT(*) FROM transactions WHERE accountId = :id OR toAccountId = :id")
    suspend fun countTransactions(id: Int): Int

    /** লেনদেন আছে এমন অ্যাকাউন্ট বা ক্যাশ মুছবে না। মুছলে true। */
    @androidx.room.Transaction
    suspend fun deleteIfUnused(account: Account): Boolean {
        if (account.id == Account.DEFAULT_ID || countTransactions(account.id) > 0) return false
        delete(account)
        return true
    }

    @Query(Account.INSERT_DEFAULT_SQL)
    suspend fun ensureDefault()

    @Query("DELETE FROM accounts")
    suspend fun clearAll()
}
