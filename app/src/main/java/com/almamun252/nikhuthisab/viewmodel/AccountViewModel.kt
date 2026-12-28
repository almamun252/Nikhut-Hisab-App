package com.almamun252.nikhuthisab.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.almamun252.nikhuthisab.data.AccountPreferences
import com.almamun252.nikhuthisab.data.AppDatabase
import com.almamun252.nikhuthisab.model.Account
import com.almamun252.nikhuthisab.model.AccountsState
import com.almamun252.nikhuthisab.model.accountBalances
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AccountViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getDatabase(application)
    private val accountDao = database.accountDao()
    private val preferences = AccountPreferences.get(application)

    val state: StateFlow<AccountsState> = combine(
        accountDao.getAll(),
        database.transactionDao().getAllTransactions(),
        preferences.showMainBalance,
        preferences.lastAccountId
    ) { accounts, transactions, showMain, lastId ->
        AccountsState(
            accounts = accounts,
            balances = accountBalances(accounts, transactions),
            usedAccountIds = transactions.flatMapTo(mutableSetOf()) { listOfNotNull(it.accountId, it.toAccountId) },
            showMainBalance = showMain,
            lastAccountId = lastId
        )
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AccountsState())

    private fun launchSave(block: suspend () -> Unit) = viewModelScope.launch {
        withContext(NonCancellable) { block() }
    }

    fun save(account: Account) = launchSave {
        if (account.id == 0) accountDao.insert(account) else accountDao.update(account)
    }

    fun delete(account: Account) = launchSave { accountDao.deleteIfUnused(account) }

    fun setShowMainBalance(show: Boolean) = preferences.setShowMainBalance(show)

    fun rememberLastAccount(id: Int) = preferences.setLastAccountId(id)
}
