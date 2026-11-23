package com.monogastos.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.monogastos.app.R
import com.monogastos.app.data.entity.TransactionRow

/**
 * Fila de gasto de unos 52 dp. [dateLabel] (opcional) se antepone a la nota: sirve donde las filas
 * no están agrupadas por día, como en "Últimos gastos" de Inicio.
 */
@Composable
fun TransactionItem(row: TransactionRow, onClick: () -> Unit, modifier: Modifier = Modifier, dateLabel: String? = null) {
    Row(
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconAvatar(categoryIcon(row.categoryIconKey), Color(row.categoryColorArgb ?: 0xFF90A4AE), size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(row.categoryName ?: stringResource(R.string.no_category), style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitle = listOfNotNull(dateLabel, row.note.takeIf { it.isNotBlank() }).joinToString(" · ")
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        MoneyText(row.amountCents, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
    }
}
