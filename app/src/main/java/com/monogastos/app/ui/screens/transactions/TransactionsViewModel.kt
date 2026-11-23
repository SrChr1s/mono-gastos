package com.monogastos.app.ui.screens.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monogastos.app.data.entity.CategoryEntity
import com.monogastos.app.data.entity.TransactionEntity
import com.monogastos.app.data.entity.TransactionRow
import com.monogastos.app.data.repository.CategoryRepository
import com.monogastos.app.data.repository.TransactionFilter
import com.monogastos.app.data.repository.TransactionRepository
import com.monogastos.app.domain.Period
import com.monogastos.app.domain.PeriodHolder
import com.monogastos.app.domain.PeriodType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class DayGroup(val date: LocalDate, val rows: List<TransactionRow>, val totalCents: Long)

data class TransactionsUiState(
    val filter: TransactionFilter = TransactionFilter(Period.current(PeriodType.MONTH)),
    val groups: List<DayGroup> = emptyList(),
    val totalCents: Long = 0,
    val count: Int = 0,
    val categories: List<CategoryEntity> = emptyList(),
) {
    val hasActiveFilters get() = filter.categoryId != null || filter.query.isNotBlank()
}

/** Lo que la pantalla muestra una sola vez (snackbar con "Deshacer"). */
sealed interface TransactionsEvent {
    data class Deleted(val transaction: TransactionEntity) : TransactionsEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val repository: TransactionRepository,
    categories: CategoryRepository,
    private val periods: PeriodHolder,
) : ViewModel() {
    private val _categoryId = MutableStateFlow<Long?>(null)
    private val _query = MutableStateFlow("")

    // Lo que se ve de los controles (período, chip, texto) se lee directo: no espera a la consulta ni al agrupado.
    val period: StateFlow<Period> = periods.period
    val categoryId: StateFlow<Long?> = _categoryId
    val query: StateFlow<String> = _query

    private val filter = combine(periods.period, _categoryId, _query) { p, c, q -> TransactionFilter(p, c, q) }

    private val _events = Channel<TransactionsEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    /** null mientras llega la primera carga (así no se muestra un "Sin gastos" falso). */
    val state: StateFlow<TransactionsUiState?> = combine(
        filter,
        filter.flatMapLatest { repository.observe(it) },
        categories.observeActive(),
    ) { f, rows, cats ->
        TransactionsUiState(
            filter = f,
            groups = rows.groupBy { it.date }.map { (day, list) ->
                DayGroup(date = LocalDate.ofEpochDay(day), rows = list, totalCents = list.sumOf { it.amountCents })
            },
            totalCents = rows.sumOf { it.amountCents },
            count = rows.size,
            categories = cats,
        )
    }
        .flowOn(Dispatchers.Default) // agrupar y sumar fuera del hilo de la interfaz
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setType(type: PeriodType) = periods.setType(type)
    fun setPeriod(period: Period) = periods.set(period)
    fun setCategory(id: Long?) { _categoryId.value = id }
    fun setQuery(text: String) { _query.value = text }
    fun clearFilters() { _categoryId.value = null; _query.value = "" }

    fun delete(id: Long) {
        viewModelScope.launch {
            val entity = repository.getById(id) ?: return@launch
            repository.delete(id)
            _events.send(TransactionsEvent.Deleted(entity))
        }
    }

    fun undoDelete(transaction: TransactionEntity) {
        viewModelScope.launch { repository.restore(transaction) }
    }
}
