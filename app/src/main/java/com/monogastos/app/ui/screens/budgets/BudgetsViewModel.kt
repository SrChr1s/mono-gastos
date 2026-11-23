package com.monogastos.app.ui.screens.budgets

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monogastos.app.data.entity.CategoryEntity
import com.monogastos.app.data.repository.BudgetProgress
import com.monogastos.app.data.repository.BudgetRepository
import com.monogastos.app.data.repository.CategoryRepository
import com.monogastos.app.domain.BudgetStatus
import com.monogastos.app.domain.MascotMoodResolver
import com.monogastos.app.domain.MascotState
import com.monogastos.app.domain.MascotTip
import com.monogastos.app.domain.MonoMood
import com.monogastos.app.util.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class BudgetsUiState(
    val month: YearMonth = YearMonth.now(),
    val items: List<BudgetProgress> = emptyList(),
    /** Categorías que todavía no tienen presupuesto. */
    val availableCategories: List<CategoryEntity> = emptyList(),
    val mascot: MascotState = MascotState(MonoMood.THINKING, MascotTip.EMPTY),
)

/** Estado del diálogo de alta/edición. `categoryId == null` mientras se está eligiendo la categoría. */
data class BudgetDialog(val categoryId: Long?, val isNew: Boolean)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetsViewModel @Inject constructor(
    private val budgets: BudgetRepository,
    categories: CategoryRepository,
) : ViewModel() {
    private val month = MutableStateFlow(YearMonth.now())

    val state: StateFlow<BudgetsUiState> = month.flatMapLatest { m ->
        combine(budgets.observeProgress(m), categories.observeActive()) { items, cats ->
            val used = items.map { it.budget.categoryId }.toSet()
            BudgetsUiState(
                month = m,
                items = items,
                availableCategories = cats.filter { it.id !in used },
                mascot = MascotMoodResolver.forBudgets(
                    exceeded = items.count { it.status == BudgetStatus.EXCEEDED },
                    warning = items.count { it.status == BudgetStatus.WARNING },
                    total = items.size,
                ),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BudgetsUiState())

    var dialog by mutableStateOf<BudgetDialog?>(null)
        private set
    var limitText by mutableStateOf("")
    var showErrors by mutableStateOf(false)
        private set

    fun setMonth(value: YearMonth) { month.value = value }

    fun openNew() { dialog = BudgetDialog(categoryId = null, isNew = true); limitText = ""; showErrors = false }

    fun openEdit(item: BudgetProgress) {
        dialog = BudgetDialog(item.budget.categoryId, isNew = false)
        limitText = Money.toInputString(item.budget.monthlyLimitCents)
        showErrors = false
    }

    fun pickCategory(id: Long) { dialog = dialog?.copy(categoryId = id) }
    fun dismissDialog() { dialog = null }

    val limitCents: Long? get() = Money.parseCents(limitText)?.takeIf { it > 0 }
    val limitError get() = showErrors && limitCents == null
    val categoryError get() = showErrors && dialog?.categoryId == null

    fun saveDialog() {
        val d = dialog ?: return
        val limit = limitCents
        val category = d.categoryId
        if (limit == null || category == null) { showErrors = true; return }
        viewModelScope.launch { budgets.save(category, limit); dialog = null }
    }

    fun deleteDialog() {
        val category = dialog?.categoryId ?: return
        viewModelScope.launch { budgets.delete(category); dialog = null }
    }
}
