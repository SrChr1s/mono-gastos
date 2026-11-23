package com.monogastos.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monogastos.app.R
import com.monogastos.app.domain.BudgetStatus
import com.monogastos.app.domain.MonoMood
import com.monogastos.app.domain.Period
import com.monogastos.app.domain.PeriodType
import com.monogastos.app.ui.theme.MonoTheme
import com.monogastos.app.util.Money
import com.monogastos.app.util.label
import java.time.LocalDate
import java.time.YearMonth

/** Moneda activa, provista en la raíz desde los ajustes. */
val LocalCurrency = staticCompositionLocalOf { "ARS" }

/**
 * Cifras de ancho fijo: los montos de una columna quedan alineados y no "bailan" al cambiar.
 * En negrita el "1" tabular de Roboto se dibuja como una barra sin remate (se confunde con el cursor),
 * por eso solo se usa por debajo de [FontWeight.Bold].
 */
private const val TABULAR_NUMBERS = "tnum"

private fun TextStyle.tabular(weight: FontWeight?): TextStyle {
    val w = (weight ?: fontWeight ?: FontWeight.Normal).weight
    return if (w < FontWeight.Bold.weight) copy(fontFeatureSettings = TABULAR_NUMBERS) else this
}

@Composable
fun MoneyText(
    cents: Long,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    fontWeight: FontWeight? = null,
) {
    Text(
        Money.format(cents, LocalCurrency.current),
        modifier = modifier,
        color = color,
        style = style.tabular(fontWeight),
        fontWeight = fontWeight,
    )
}

/** Monto protagonista: la parte entera grande y los centavos más chicos. */
@Composable
fun HeroMoney(cents: Long, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val text = Money.format(cents, LocalCurrency.current)
    val comma = text.lastIndexOf(',')
    val annotated: AnnotatedString = buildAnnotatedString {
        if (comma < 0) {
            append(text)
        } else {
            append(text.substring(0, comma))
            withStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Medium)) { append(text.substring(comma)) }
        }
    }
    Text(
        annotated,
        modifier = modifier,
        color = color,
        maxLines = 1,
        style = MaterialTheme.typography.displaySmall,
        fontWeight = FontWeight.Bold,
    )
}

/** Fila de navegación `‹ etiqueta ›`. Si [onLabelClick] es null la etiqueta no responde al toque. */
@Composable
fun PeriodNav(
    label: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
    nextEnabled: Boolean = true,
    previousDescription: String = stringResource(R.string.previous_period),
    nextDescription: String = stringResource(R.string.next_period),
    onLabelClick: (() -> Unit)? = null,
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        IconButton(onClick = onPrevious, modifier = Modifier.size(40.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = previousDescription)
        }
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = if (onLabelClick != null) Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onLabelClick).padding(horizontal = 8.dp, vertical = 4.dp) else Modifier,
        )
        IconButton(onClick = onNext, enabled = nextEnabled, modifier = Modifier.size(40.dp)) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = nextDescription)
        }
    }
}

@Composable
fun MonthSelector(month: YearMonth, onChange: (YearMonth) -> Unit, modifier: Modifier = Modifier) {
    PeriodNav(
        label = month.label(),
        onPrevious = { onChange(month.minusMonths(1)) },
        onNext = { onChange(month.plusMonths(1)) },
        modifier = modifier,
        previousDescription = stringResource(R.string.previous_month),
        nextDescription = stringResource(R.string.next_month),
    )
}

/** Pestañas Día / Semana / Mes / Año en una sola pista; la elegida se marca con una pastilla. */
@Composable
private fun PeriodTabs(selected: PeriodType, onSelect: (PeriodType) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.fillMaxWidth().clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        PeriodType.entries.forEach { type ->
            val isSelected = type == selected
            val fade = tween<Color>(120)
            val primary = MaterialTheme.colorScheme.primary
            // La pastilla activa va en el color principal. El "apagado" es el mismo color con alfa 0 (no
            // Color.Transparent, que es negro): así el fundido no pasa por grises.
            val pill by animateColorAsState(if (isSelected) primary else primary.copy(alpha = 0f), fade, label = "tab-bg")
            val textColor by animateColorAsState(
                if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant, fade, label = "tab-fg",
            )
            Box(
                Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(pill)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(type) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(
                        when (type) {
                            PeriodType.DAY -> R.string.period_day
                            PeriodType.WEEK -> R.string.period_week
                            PeriodType.MONTH -> R.string.period_month
                            PeriodType.YEAR -> R.string.period_year
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold, // fijo: cambiarlo al elegir mueve el texto unos píxeles
                    color = textColor,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Selector de período: pestañas y flechas para recorrerlo. Tocar la etiqueta vuelve a "hoy". */
@Composable
fun PeriodSelector(
    period: Period,
    onTypeChange: (PeriodType) -> Unit,
    onPeriodChange: (Period) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = LocalDate.now()
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        PeriodTabs(period.type, onTypeChange)
        PeriodNav(
            label = period.label(today),
            onPrevious = { onPeriodChange(period.previous()) },
            onNext = { onPeriodChange(period.next()) },
            nextEnabled = period.hasNext(today),
            onLabelClick = if (period.isCurrent(today)) null else ({ onPeriodChange(Period.current(period.type, today)) }),
        )
    }
}

/** Botón de "nuevo gasto": con texto arriba de todo y solo el ícono cuando se baja por la lista. */
@Composable
fun AddExpenseFab(expanded: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        expanded = expanded,
        icon = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.add_transaction)) },
        text = { Text(stringResource(R.string.add_expense_short)) },
        modifier = modifier,
    )
}

@Composable
fun ListDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(modifier, thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    mood: MonoMood = MonoMood.SLEEPING,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        MonoMascot(mood, size = 140.dp)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Button(onClick = onAction, modifier = Modifier.padding(top = 8.dp)) { Text(actionLabel) }
        }
    }
}

@Composable
fun statusColor(status: BudgetStatus): Color = when (status) {
    BudgetStatus.OK -> MonoTheme.finance.good
    BudgetStatus.WARNING -> MonoTheme.finance.warning
    BudgetStatus.EXCEEDED -> MonoTheme.finance.expense
}

/** Barra de progreso (el relleno se corta en 100 %, el rojo ya indica que se pasó). */
@Composable
fun BudgetProgressBar(ratio: Float, status: BudgetStatus, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    LinearBar(ratio, statusColor(status), modifier, height)
}

/** Barra horizontal rellena hasta [ratio] (0..1). */
@Composable
fun LinearBar(ratio: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val shape = RoundedCornerShape(height / 2)
    Box(modifier = modifier.fillMaxWidth().height(height).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
        Box(Modifier.fillMaxWidth(ratio.coerceIn(0f, 1f)).height(height).clip(shape).background(color))
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = modifier.padding(vertical = 8.dp))
}
