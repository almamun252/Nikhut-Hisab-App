package com.almamun252.nikhuthisab.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.almamun252.nikhuthisab.data.AppDatabase
import com.almamun252.nikhuthisab.model.CustomCategory
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CategoryViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = AppDatabase.getDatabase(application).categoryDao()

    val categories: StateFlow<List<CustomCategory>> =
        dao.getAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private fun launchSave(block: suspend () -> Unit) = viewModelScope.launch {
        withContext(NonCancellable) { block() }
    }

    fun add(name: String, isIncome: Boolean) = launchSave { dao.add(name, isIncome) }

    fun rename(category: CustomCategory, newName: String) = launchSave { dao.rename(category, newName) }

    fun delete(category: CustomCategory) = launchSave { dao.insert(category.copy(isHidden = true)) }
}
