package com.monogastos.app.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monogastos.app.R
import com.monogastos.app.data.entity.CategoryTotal
import com.monogastos.app.domain.MascotTip
import com.monogastos.app.domain.PeriodType
import com.monogastos.app.domain.percentages
import com.monogastos.app.ui.components.AddExpenseFab
import com.monogastos.app.ui.components.HeroMoney
import com.monogastos.app.ui.components.LinearBar
import com.monogastos.app.ui.components.ListDivider
import com.monogastos.app.ui.components.MoneyText
import com.monogastos.app.ui.components.MonoMascot
import com.monogastos.app.ui.components.PeriodSelector
import com.monogastos.app.ui.components.SpendingBarChart
import com.monogastos.app.ui.components.TransactionItem
import com.monogastos.app.ui.theme.MonoTheme
import com.monogastos.app.util.Money
import com.monogastos.app.util.dayLabel
import com.monogastos.app.ui.components.LocalCurrency
import java.time.LocalDate
import kotlin.math.roundToInt

/** Categorías que se ven de entrada; el resto queda detrás de "Ver más". */
private const val VISIBLE_CATEGORIES = 5
private const val RECENT_SHOWN = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenSettings: () -> Unit,
    onOpenTransactions: () -> Unit,
    onEditTransaction: (Long) -> Unit,
    onAddTransaction: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val period by viewModel.period.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var showAllCategories by rememberSaveable { mutableStateOf(false) }
    val side = Modifier.padding(horizontal = 16.dp)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = { AddExpenseFab(expanded = fabExpanded, onClick = onAddTransaction) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings))
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "period") { PeriodSelector(period, viewModel::setType, viewModel::setPeriod, side) }

            // Todavía sin primera carga: solo el selector, sin cifras ni mono de relleno.
            val data = state ?: return@LazyColumn
            // Mientras llegan los datos del período recién elegido se ven los anteriores, atenuados, en vez de saltar.
            val dataModifier = side.alpha(if (data.period == period) 1f else 0.5f)

            item(key = "summary") { Summary(data, dataModifier) }

            if (data.count > 0) {
                item(key = "chart") { SpendingBarChart(data.bars, MaterialTheme.colorScheme.primary, dataModifier) }

                item(key = "categories") {
                    CategoryBreakdown(
                        modifier = dataModifier,
                        slices = data.slices,
                        showAll = showAllCategories,
                        onToggleAll = { showAllCategories = !showAllCategories },
                    )
                }
            }

            item(key = "recent-header") {
                Row(side.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.recent_transactions), style = MaterialTheme.typography.titleMedium)
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                        TextButton(onClick = onOpenTransactions, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)) { Text(stringResource(R.string.see_all)) }
                    }
                }
            }
            if (data.recent.isEmpty()) {
                item(key = "recent-empty") { Text(stringResource(R.string.no_transactions_yet), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = side) }
            } else {
                item(key = "recent") {
                    val today = LocalDate.now()
                    // Sin tarjeta: las filas ocupan todo el ancho de la pantalla, como en Gastos.
                    Column {
                        data.recent.take(RECENT_SHOWN).forEachIndexed { i, row ->
                            if (i > 0) ListDivider(Modifier.padding(start = 64.dp))
                            TransactionItem(row, onClick = { onEditTransaction(row.id) }, dateLabel = LocalDate.ofEpochDay(row.date).dayLabel(today))
                        }
                    }
                }
            }
        }
    }
}

/** Total del período con el mono al lado, la comparación con el período anterior y la frase del mono. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Summary(state: HomeUiState, modifier: Modifier = Modifier) {
    val period = state.period
    val today = LocalDate.now()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.you_spent), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HeroMoney(state.totalCents)
            }
            MonoMascot(state.mascot.mood, size = 72.dp, bounce = false)
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            changeText(state, today)?.let { (text, trend) -> ChangePill(text, trend) }
            val details = buildList {
                if (state.count > 0) add(pluralStringResource(R.plurals.expense_count, state.count, state.count))
                if (period.type != PeriodType.DAY && state.count > 0) {
                    add(stringResource(R.string.per_day, Money.format(state.totalCents / period.daysForAverage(today), LocalCurrency.current)))
                }
            }
            if (details.isNotEmpty()) {
                Text(details.joinToString(" · "), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Text(
            stringResource(state.mascot.tip.messageRes()),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private enum class Trend { UP, DOWN, FLAT }

@Composable
private fun ChangePill(text: String, trend: Trend) {
    val finance = MonoTheme.finance
    val color = when (trend) {
        Trend.UP -> finance.expense
        Trend.DOWN -> finance.good
        Trend.FLAT -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(50), color = color.copy(alpha = 0.12f)) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

/** "▲ 12 % vs. mes anterior" y su tendencia; null si no hay con qué comparar. */
@Composable
private fun changeText(state: HomeUiState, today: LocalDate): Pair<String, Trend>? {
    val period = state.period
    val name = stringResource(
        when {
            // En curso solo se compara el mismo tramo del período anterior (ver Period.comparableRange).
            period.type != PeriodType.DAY && period.isCurrent(today) -> R.string.compare_same_stretch
            else -> when (period.type) {
                PeriodType.DAY -> R.string.compare_day
                PeriodType.WEEK -> R.string.compare_week
                PeriodType.MONTH -> R.string.compare_month
                PeriodType.YEAR -> R.string.compare_year
            }
        },
    )
    val total = state.totalCents
    val prev = state.previousCents
    if (prev == 0L) return null
    val pct = ((total - prev) * 100.0 / prev).roundToInt()
    return when {
        pct > 0 -> stringResource(R.string.change_up, pct, name) to Trend.UP
        pct < 0 -> stringResource(R.string.change_down, -pct, name) to Trend.DOWN
        else -> stringResource(R.string.change_same, name) to Trend.FLAT
    }
}

@Composable
private fun CategoryBreakdown(modifier: Modifier, slices: List<CategoryTotal>, showAll: Boolean, onToggleAll: () -> Unit) {
    if (slices.isEmpty()) return
    val pcts = remember(slices) { percentages(slices.map { it.total }) }
    val max = remember(slices) { slices.maxOf { it.total }.coerceAtLeast(1) }
    val visible = if (showAll) slices.size else minOf(slices.size, VISIBLE_CATEGORIES)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.by_category), style = MaterialTheme.typography.titleMedium)
        slices.take(visible).forEachIndexed { i, s ->
            val color = Color(s.colorArgb)
            Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.padding(top = 7.dp).size(10.dp).clip(CircleShape).background(color))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        MoneyText(s.total, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${pcts[i]} %",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End,
                            modifier = Modifier.width(44.dp),
                        )
                    }
                    LinearBar(s.total.toFloat() / max, color, height = 4.dp)
                }
            }
        }
        if (slices.size > VISIBLE_CATEGORIES) {
            TextButton(onClick = onToggleAll) {
                Text(if (showAll) stringResource(R.string.see_less) else stringResource(R.string.see_more, slices.size - VISIBLE_CATEGORIES))
            }
        }
    }
}

private fun MascotTip.messageRes(): Int = when (this) {
    MascotTip.EMPTY -> R.string.tip_empty
    MascotTip.BUDGET_EXCEEDED -> R.string.tip_budget_exceeded
    MascotTip.SPENDING_MORE -> R.string.tip_spending_more
    MascotTip.BUDGET_WARNING -> R.string.tip_budget_warning
    MascotTip.SPENDING_LESS -> R.string.tip_spending_less
    MascotTip.STEADY -> R.string.tip_steady
    MascotTip.NO_HISTORY -> R.string.tip_no_history
}
