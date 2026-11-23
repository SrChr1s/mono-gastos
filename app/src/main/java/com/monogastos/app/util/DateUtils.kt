package com.monogastos.app.util

import com.monogastos.app.domain.Period
import com.monogastos.app.domain.PeriodType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val esAR: Locale = Locale.forLanguageTag("es-AR")

/** Rango [primer día, último día] del mes, en epochDay (como se guarda en la base). */
fun YearMonth.epochDayRange(): LongRange = atDay(1).toEpochDay()..atEndOfMonth().toEpochDay()

/** "noviembre 2026" */
fun YearMonth.label(): String =
    month.getDisplayName(TextStyle.FULL, esAR).replaceFirstChar { it.titlecase(esAR) } + " $year"

/** "Nov" */
fun YearMonth.shortLabel(): String =
    month.getDisplayName(TextStyle.SHORT, esAR).trimEnd('.').replaceFirstChar { it.titlecase(esAR) }

/** "Hoy", "Ayer" o "mar 17 de nov". */
fun LocalDate.dayLabel(today: LocalDate = LocalDate.now()): String = when (this) {
    today -> "Hoy"
    today.minusDays(1) -> "Ayer"
    else -> {
        val dow = dayOfWeek.getDisplayName(TextStyle.SHORT, esAR).trimEnd('.')
        val mon = month.getDisplayName(TextStyle.SHORT, esAR).trimEnd('.')
        "$dow $dayOfMonth de $mon"
    }
}

/** "mié 18 nov" */
fun LocalDate.shortDate(): String =
    "${dayOfWeek.shortDayName()} $dayOfMonth ${month.getDisplayName(TextStyle.SHORT, esAR).trimEnd('.')}"

/** Los `count` meses que terminan en este (incluido), del más viejo al más nuevo. */
fun YearMonth.lastMonths(count: Int): List<YearMonth> = (count - 1 downTo 0).map { minusMonths(it.toLong()) }

/** "lun", "mar", "mié"... */
fun DayOfWeek.shortDayName(): String = getDisplayName(TextStyle.SHORT, esAR).trimEnd('.')

private fun LocalDate.shortMonth(): String = month.getDisplayName(TextStyle.SHORT, esAR).trimEnd('.')

/**
 * Etiqueta del período: "Hoy", "17–23 nov", "Noviembre 2026" o "2026".
 * El año aparece solo cuando no es el actual (salvo en mes y año, donde siempre).
 */
fun Period.label(today: LocalDate = LocalDate.now()): String {
    val year = if (anchor.year != today.year) " ${anchor.year}" else ""
    return when (type) {
        PeriodType.DAY -> anchor.dayLabel(today) + if (anchor == today || anchor == today.minusDays(1)) "" else year
        PeriodType.WEEK -> when {
            start.year != end.year -> "${start.dayOfMonth} ${start.shortMonth()} ${start.year} – ${end.dayOfMonth} ${end.shortMonth()} ${end.year}"
            start.month != end.month -> "${start.dayOfMonth} ${start.shortMonth()} – ${end.dayOfMonth} ${end.shortMonth()}$year"
            else -> "${start.dayOfMonth}–${end.dayOfMonth} ${end.shortMonth()}$year"
        }
        PeriodType.MONTH -> YearMonth.from(anchor).label()
        PeriodType.YEAR -> anchor.year.toString()
    }
}
