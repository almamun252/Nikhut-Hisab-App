package com.almamun252.nikhuthisab.data

import android.content.Context
import com.almamun252.nikhuthisab.model.Account
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** মূল ব্যালেন্স দেখানো হবে কি না, আর শেষবার কোন অ্যাকাউন্ট বাছা হয়েছিল। */
class AccountPreferences private constructor(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences("account_settings", Context.MODE_PRIVATE)

    private val _showMainBalance = MutableStateFlow(prefs.getBoolean(KEY_SHOW_MAIN, true))
    val showMainBalance: StateFlow<Boolean> = _showMainBalance

    private val _lastAccountId = MutableStateFlow(prefs.getInt(KEY_LAST_ACCOUNT, Account.DEFAULT_ID))
    val lastAccountId: StateFlow<Int> = _lastAccountId

    fun setShowMainBalance(show: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_MAIN, show).apply()
        _showMainBalance.value = show
    }

    fun setLastAccountId(id: Int) {
        prefs.edit().putInt(KEY_LAST_ACCOUNT, id).apply()
        _lastAccountId.value = id
    }

    companion object {
        private const val KEY_SHOW_MAIN = "show_main_balance"
        private const val KEY_LAST_ACCOUNT = "last_account_id"

        @Volatile
        private var instance: AccountPreferences? = null

        fun get(context: Context): AccountPreferences = instance ?: synchronized(this) {
            instance ?: AccountPreferences(context).also { instance = it }
        }
    }
}
