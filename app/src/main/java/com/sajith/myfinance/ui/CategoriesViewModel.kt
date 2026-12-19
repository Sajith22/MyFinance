package com.sajith.myfinance.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sajith.myfinance.data.CategoryDao
import com.sajith.myfinance.domain.Categories
import com.sajith.myfinance.models.CustomCategory
import com.sajith.myfinance.models.TransactionType
import com.sajith.myfinance.myFinanceApp
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CategoriesViewModel(
    private val categoryDao: CategoryDao,
    /** A built-in category's name in the user's language. */
    private val categoryName: (String) -> String = { it }
) : ViewModel() {

    val custom: StateFlow<List<CustomCategory>> = categoryDao.observeCustom()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * Adds a category, or renames [existing]. Returns false, and changes nothing, if the name is
     * blank or already taken.
     */
    fun save(existing: CustomCategory?, newName: String, type: TransactionType): Boolean {
        val name = newName.trim()
        if (name == existing?.name) return true
        if (name.isEmpty() || isTaken(name, type, existing)) return false
        viewModelScope.launch {
            if (existing == null) categoryDao.addCustom(CustomCategory(name, type))
            else categoryDao.renameCustom(existing, name)
        }
        return true
    }

    private fun isTaken(name: String, type: TransactionType, existing: CustomCategory?): Boolean {
        val others = Categories.of(type, custom.value - setOfNotNull(existing))
        return others.any { it.equals(name, ignoreCase = true) || categoryName(it).equals(name, ignoreCase = true) }
    }

    fun delete(category: CustomCategory) {
        viewModelScope.launch { categoryDao.deleteCustom(category) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = myFinanceApp()
                CategoriesViewModel(app.database.categoryDao()) { app.localized().categoryLabel(it) }
            }
        }
    }
}
