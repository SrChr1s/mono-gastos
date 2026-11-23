package com.monogastos.app.ui.screens.home

import androidx.lifecycle.ViewModel
import com.monogastos.app.data.entity.CategoryTotal
import com.monogastos.app.data.entity.TransactionRow
import com.monogastos.app.data.repository.BudgetProgress
import com.monogastos.app.data.repository.BudgetRepository
import com.monogastos.app.data.repository.TransactionRepository
import com.monogastos.app.domain.Bar
import com.monogastos.app.domain.BudgetStatus
import com.monogastos.app.domain.MascotMoodResolver
import com.monogastos.app.domain.MascotState
import com.monogastos.app.domain.MascotTip
import com.monogastos.app.domain.MonoMood
import com.monogastos.app.domain.Period
import com.monogastos.app.domain.PeriodHolder
import com.monogastos.app.domain.PeriodType
import com.monogastos.app.domain.buckets
import com.monogastos.app.domain.chartRange
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class HomeUiState(
    val period: Period = Period.current(PeriodType.MONTH),
    val totalCents: Long = 0,
    /** Gasto del período anterior hasta el mismo punto (para comparar). */
    val previousCents: Long = 0,
    val count: Int = 0,
    val slices: List<CategoryTotal> = emptyList(),
    val bars: List<Bar> = emptyList(),
    val recent: List<TransactionRow> = emptyList(),
    val mascot: MascotState = MascotState(MonoMood.WAVE, MascotTip.EMPTY),
)

private data class Totals(val total: Long, val previous: Long, val count: Int)
private data class Breakdown(val slices: List<CategoryTotal>, val bars: List<Bar>)
private data class Extras(val recent: List<TransactionRow>, val budgets: List<BudgetProgress>)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class HomeViewModel @Inject constructor(
    transactions: TransactionRepository,
    budgets: BudgetRepository,
    private val periods: PeriodHolder,
) : ViewModel() {
    /** Período elegido: lo lee el selector directamente para que responda al toque sin esperar a las consultas. */
    val period: StateFlow<Period> = periods.period

    /** null mientras llega la primera carga (así no se dibuja un "$ 0,00" falso). */
    val state: StateFlow<HomeUiState?> = periods.period.flatMapLatest { p ->
        val today = LocalDate.now()
        val range = p.range()
        val totals = combine(
            transactions.observeTotal(range),
            transactions.observeTotal(p.comparableRange(today)),
            transactions.observeCountIn(range),
            ::Totals,
        )
        val breakdown = combine(
            transactions.observeByCategory(range),
            transactions.observeDailyTotals(p.chartRange()),
        ) { slices, daily -> Breakdown(slices, buckets(p, daily, today)) }
        // Los presupuestos son mensuales: se mira el mes en curso, o el último mes del período si es pasado.
        val budgetMonth = if (p.isCurrent(today)) YearMonth.from(today) else YearMonth.from(p.end)
        val extras = combine(transactions.observeRecent(5), budgets.observeProgress(budgetMonth), ::Extras)

        combine(totals, breakdown, extras) { t, b, e ->
            HomeUiState(
                period = p,
                totalCents = t.total,
                previousCents = t.previous,
                count = t.count,
                slices = b.slices,
                bars = b.bars,
                recent = e.recent,
                mascot = MascotMoodResolver.forHome(
                    totalCents = t.total,
                    previousCents = t.previous,
                    exceededBudgets = e.budgets.count { it.status == BudgetStatus.EXCEEDED },
                    warningBudgets = e.budgets.count { it.status == BudgetStatus.WARNING },
                    hasExpenses = t.count > 0,
                ),
            )
        }
    }
        .flowOn(Dispatchers.Default) // agrupados y totales fuera del hilo de la interfaz
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setType(type: PeriodType) = periods.setType(type)
    fun setPeriod(period: Period) = periods.set(period)
}
