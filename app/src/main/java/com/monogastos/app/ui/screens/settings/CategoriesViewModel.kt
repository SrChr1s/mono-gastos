package com.monogastos.app.ui.screens.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monogastos.app.data.entity.CategoryEntity
import com.monogastos.app.data.repository.CategoryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CategoriesViewModel @Inject constructor(private val repository: CategoryRepository) : ViewModel() {
    val categories: StateFlow<List<CategoryEntity>> =
        repository.observeActive().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Categoría en edición; `id == 0` es una nueva. null = diálogo cerrado. */
    var editing by mutableStateOf<CategoryEntity?>(null)
        private set
    var name by mutableStateOf("")
    var iconKey by mutableStateOf("category")
    var colorArgb by mutableStateOf(0xFF90A4AE)
    var showErrors by mutableStateOf(false)
        private set

    fun openNew() {
        editing = CategoryEntity(name = "", iconKey = "category", colorArgb = 0xFF90A4AE)
        name = ""; iconKey = "category"; colorArgb = 0xFF90A4AE; showErrors = false
    }

    fun openEdit(category: CategoryEntity) {
        editing = category
        name = category.name; iconKey = category.iconKey; colorArgb = category.colorArgb; showErrors = false
    }

    fun dismiss() { editing = null }

    val nameError get() = showErrors && name.isBlank()

    fun save() {
        val current = editing ?: return
        if (name.isBlank()) { showErrors = true; return }
        viewModelScope.launch {
            repository.save(current.copy(name = name.trim(), iconKey = iconKey, colorArgb = colorArgb))
            editing = null
        }
    }

    fun remove() {
        val current = editing ?: return
        viewModelScope.launch { repository.remove(current.id); editing = null }
    }
}
