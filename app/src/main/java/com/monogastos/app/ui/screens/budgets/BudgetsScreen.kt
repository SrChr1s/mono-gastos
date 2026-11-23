package com.monogastos.app.ui.screens.budgets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monogastos.app.R
import com.monogastos.app.data.repository.BudgetProgress
import com.monogastos.app.domain.BudgetStatus
import com.monogastos.app.domain.MascotTip
import com.monogastos.app.domain.MonoMood
import com.monogastos.app.domain.budgetRatio
import com.monogastos.app.ui.components.BudgetProgressBar
import com.monogastos.app.ui.components.DropdownField
import com.monogastos.app.ui.components.IconAvatar
import com.monogastos.app.ui.components.LocalCurrency
import com.monogastos.app.ui.components.MascotBubble
import com.monogastos.app.ui.components.ListDivider
import com.monogastos.app.ui.components.MoneyText
import com.monogastos.app.ui.components.MonoMascot
import com.monogastos.app.ui.components.MonthSelector
import com.monogastos.app.ui.components.categoryIcon
import com.monogastos.app.ui.components.statusColor
import com.monogastos.app.util.Money

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetsScreen(viewModel: BudgetsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.nav_budgets), fontWeight = FontWeight.Bold) },
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            if (state.availableCategories.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = viewModel::openNew,
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.new_budget)) },
                )
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding),
            contentPadding = PaddingValues(top = 4.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { MonthSelector(state.month, viewModel::setMonth, Modifier.padding(horizontal = 16.dp)) }
            item {
                val tip = when {
                    state.items.isEmpty() -> R.string.budgets_tip_empty
                    state.mascot.tip == MascotTip.BUDGET_EXCEEDED -> R.string.budgets_tip_exceeded
                    state.mascot.tip == MascotTip.BUDGET_WARNING -> R.string.budgets_tip_warning
                    else -> R.string.budgets_tip_ok
                }
                if (state.items.isEmpty()) {
                    MascotBubble(state.mascot.mood, stringResource(tip), Modifier.padding(horizontal = 16.dp))
                } else {
                    BudgetSummary(state.items, state.mascot.mood, stringResource(tip), Modifier.padding(horizontal = 16.dp))
                }
            }
            itemsIndexed(state.items, key = { _, item -> item.budget.id }) { i, item ->
                if (i > 0) ListDivider(Modifier.padding(horizontal = 16.dp))
                BudgetRow(item, onClick = { viewModel.openEdit(item) })
            }
        }
    }

    viewModel.dialog?.let { dialog ->
        val category = state.items.firstOrNull { it.budget.categoryId == dialog.categoryId }?.budget?.categoryName
            ?: state.availableCategories.firstOrNull { it.id == dialog.categoryId }?.name
        AlertDialog(
            onDismissRequest = viewModel::dismissDialog,
            title = { Text(stringResource(if (dialog.isNew) R.string.new_budget else R.string.edit_budget)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    DropdownField(
                        label = stringResource(R.string.category),
                        selectedText = category.orEmpty(),
                        options = state.availableCategories,
                        optionLabel = { it.name },
                        onSelect = { viewModel.pickCategory(it.id) },
                        enabled = dialog.isNew,
                        isError = viewModel.categoryError,
                    )
                    OutlinedTextField(
                        value = viewModel.limitText,
                        onValueChange = { viewModel.limitText = it.filter { c -> c.isDigit() || c == ',' || c == '.' } },
                        label = { Text(stringResource(R.string.monthly_limit)) },
                        prefix = { Text(Money.symbol(LocalCurrency.current) + " ") },
                        isError = viewModel.limitError,
                        supportingText = if (viewModel.limitError) ({ Text(stringResource(R.string.invalid_amount)) }) else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                    )
                }
            },
            confirmButton = { TextButton(onClick = viewModel::saveDialog) { Text(stringResource(R.string.save)) } },
            dismissButton = {
                Row {
                    if (!dialog.isNew) {
                        TextButton(onClick = viewModel::deleteDialog) { Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(onClick = viewModel::dismissDialog) { Text(stringResource(R.string.cancel)) }
                }
            },
        )
    }
}

/** Lo gastado contra lo presupuestado del mes, con el mono y su frase. */
@Composable
private fun BudgetSummary(items: List<BudgetProgress>, mood: MonoMood, tip: String, modifier: Modifier = Modifier) {
    val spent = items.sumOf { it.spentCents }
    val limit = items.sumOf { it.budget.monthlyLimitCents }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.budgets_spent), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MoneyText(spent, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                stringResource(R.string.budgets_of_total, Money.format(limit, LocalCurrency.current)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(tip, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        MonoMascot(mood, size = 72.dp, bounce = false)
    }
}

@Composable
private fun BudgetRow(item: BudgetProgress, onClick: () -> Unit) {
    val b = item.budget
    val ratio = budgetRatio(item.spentCents, b.monthlyLimitCents)
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconAvatar(categoryIcon(b.categoryIconKey), Color(b.categoryColorArgb), size = 36.dp)
            Column(Modifier.weight(1f)) {
                Text(b.categoryName, style = MaterialTheme.typography.bodyLarge)
                Row {
                    MoneyText(item.spentCents, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(" / ", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MoneyText(b.monthlyLimitCents, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                "${(ratio * 100).toInt()} %",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = statusColor(item.status),
            )
        }
        BudgetProgressBar(ratio, item.status)
        val remaining = item.remainingCents
        Text(
            if (remaining >= 0) stringResource(R.string.budget_remaining, Money.format(remaining, LocalCurrency.current))
            else stringResource(R.string.budget_over, Money.format(-remaining, LocalCurrency.current)),
            style = MaterialTheme.typography.bodySmall,
            color = if (item.status == BudgetStatus.EXCEEDED) statusColor(item.status) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
