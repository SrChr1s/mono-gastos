package com.monogastos.app.ui.screens.transactions

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monogastos.app.R
import com.monogastos.app.domain.MonoMood
import com.monogastos.app.ui.components.AddExpenseFab
import com.monogastos.app.ui.components.EmptyState
import com.monogastos.app.ui.components.ListDivider
import com.monogastos.app.ui.components.MoneyText
import com.monogastos.app.ui.components.PeriodSelector
import com.monogastos.app.ui.components.TransactionItem
import com.monogastos.app.ui.components.categoryIcon
import com.monogastos.app.util.dayLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionsScreen(
    onEditTransaction: (Long) -> Unit,
    onAddTransaction: () -> Unit,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Controles leídos directo del ViewModel: responden al toque sin esperar a la consulta.
    val period by viewModel.period.collectAsStateWithLifecycle()
    val categoryId by viewModel.categoryId.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.transaction_deleted)
    val undoLabel = stringResource(R.string.undo)
    val listState = rememberLazyListState()
    val fabExpanded by remember { derivedStateOf { listState.firstVisibleItemIndex == 0 } }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var searchOpen by rememberSaveable { mutableStateOf(query.isNotBlank()) }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            if (event is TransactionsEvent.Deleted) {
                val result = snackbar.showSnackbar(deletedMessage, actionLabel = undoLabel, duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) viewModel.undoDelete(event.transaction)
            }
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = { AddExpenseFab(expanded = fabExpanded, onClick = onAddTransaction) },
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.nav_transactions), fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = {
                        // Al cerrar la búsqueda se borra el texto: un filtro que no se ve no debería seguir aplicado.
                        if (searchOpen) viewModel.setQuery("")
                        searchOpen = !searchOpen
                    }) {
                        Icon(
                            if (searchOpen) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = stringResource(if (searchOpen) R.string.close_search else R.string.search),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PeriodSelector(period, viewModel::setType, viewModel::setPeriod, Modifier.padding(horizontal = 16.dp))

            AnimatedVisibility(searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::setQuery,
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    FilterChip(
                        selected = categoryId == null,
                        onClick = { viewModel.setCategory(null) },
                        label = { Text(stringResource(R.string.all_f)) },
                    )
                }
                items(state?.categories.orEmpty(), key = { it.id }) { c ->
                    val selected = categoryId == c.id
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.setCategory(if (selected) null else c.id) },
                        label = { Text(c.name) },
                        leadingIcon = { Icon(categoryIcon(c.iconKey), contentDescription = null, tint = Color(c.colorArgb), modifier = Modifier.size(18.dp)) },
                    )
                }
            }

            // Sin primera carga no se muestra nada (ni un "Sin gastos" falso); con datos de otro período se atenúan.
            val data = state ?: return@Column
            val dataModifier = Modifier.alpha(if (data.filter.period == period) 1f else 0.5f)
            if (data.groups.isEmpty()) {
                EmptyState(
                    title = stringResource(if (data.hasActiveFilters) R.string.no_results_title else R.string.no_transactions_title),
                    message = stringResource(if (data.hasActiveFilters) R.string.no_results_message else R.string.no_transactions_message),
                    mood = if (data.hasActiveFilters) MonoMood.CONFUSED else MonoMood.SLEEPING,
                    modifier = dataModifier,
                )
            } else {
                Row(
                    dataModifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    MoneyText(data.totalCents, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "· " + pluralStringResource(R.plurals.expense_count, data.count, data.count),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 2.dp),
                    )
                }
                LazyColumn(state = listState, modifier = dataModifier, contentPadding = PaddingValues(bottom = 88.dp)) {
                    data.groups.forEach { group ->
                        item(key = "h${group.date.toEpochDay()}") {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(group.date.dayLabel(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                MoneyText(group.totalCents, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        items(group.rows, key = { it.id }) { row ->
                            val dismissState = rememberSwipeToDismissBoxState(
                                confirmValueChange = {
                                    if (it == SwipeToDismissBoxValue.EndToStart) { viewModel.delete(row.id); true } else false
                                },
                            )
                            SwipeToDismissBox(
                                state = dismissState,
                                enableDismissFromStartToEnd = false,
                                backgroundContent = {
                                    Box(
                                        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = 24.dp),
                                        contentAlignment = Alignment.CenterEnd,
                                    ) {
                                        Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete), tint = MaterialTheme.colorScheme.onErrorContainer)
                                    }
                                },
                            ) {
                                Column(Modifier.background(MaterialTheme.colorScheme.background)) {
                                    TransactionItem(row, onClick = { onEditTransaction(row.id) })
                                    ListDivider(Modifier.padding(start = 64.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
