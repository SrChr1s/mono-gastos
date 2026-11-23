package com.monogastos.app.domain

import com.monogastos.app.data.entity.DayTotal
import com.monogastos.app.util.label
import com.monogastos.app.util.shortDate
import com.monogastos.app.util.shortDayName
import com.monogastos.app.util.shortLabel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

enum class PeriodType { DAY, WEEK, MONTH, YEAR }

/**
 * Período de análisis: el día, la semana (lunes a domingo), el mes o el año que contiene a [anchor].
 */
data class Period(val type: PeriodType, val anchor: LocalDate) {
    val start: LocalDate
        get() = when (type) {
            PeriodType.DAY -> anchor
            PeriodType.WEEK -> anchor.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            PeriodType.MONTH -> anchor.withDayOfMonth(1)
            PeriodType.YEAR -> anchor.withDayOfYear(1)
        }

    val end: LocalDate
        get() = when (type) {
            PeriodType.DAY -> anchor
            PeriodType.WEEK -> start.plusDays(6)
            PeriodType.MONTH -> anchor.withDayOfMonth(anchor.lengthOfMonth())
            PeriodType.YEAR -> anchor.withDayOfYear(anchor.lengthOfYear())
        }

    /** Rango [primer día, último día] en epochDay, como se guarda en la base. */
    fun range(): LongRange = start.toEpochDay()..end.toEpochDay()

    val dayCount: Int get() = (end.toEpochDay() - start.toEpochDay() + 1).toInt()

    fun previous(): Period = shift(-1)

    fun next(): Period = shift(1)

    private fun shift(n: Long) = Period(
        type,
        when (type) {
            PeriodType.DAY -> anchor.plusDays(n)
            PeriodType.WEEK -> anchor.plusWeeks(n)
            PeriodType.MONTH -> anchor.plusMonths(n)
            PeriodType.YEAR -> anchor.plusYears(n)
        },
    )

    fun isCurrent(today: LocalDate = LocalDate.now()): Boolean = today in start..end

    /** Solo se puede avanzar hasta el período que contiene a hoy. */
    fun hasNext(today: LocalDate = LocalDate.now()): Boolean = end < today

    /** Mismo tipo de período, centrado en el mismo día de referencia. */
    fun withType(newType: PeriodType): Period = Period(newType, anchor)

    /**
     * Rango del período anterior con el que conviene comparar: si este período todavía está en curso,
     * solo hasta el mismo punto (el 10 de noviembre se compara con el 1–10 de octubre, no con todo octubre).
     */
    fun comparableRange(today: LocalDate = LocalDate.now()): LongRange {
        val prev = previous().range()
        if (!isCurrent(today)) return prev
        val elapsed = today.toEpochDay() - start.toEpochDay()
        return prev.first..minOf(prev.last, prev.first + elapsed)
    }

    /** Días que cuentan para el promedio diario: los transcurridos si está en curso, todos si ya terminó. */
    fun daysForAverage(today: LocalDate = LocalDate.now()): Int =
        if (isCurrent(today)) (today.toEpochDay() - start.toEpochDay() + 1).toInt() else dayCount

    companion object {
        fun current(type: PeriodType, today: LocalDate = LocalDate.now()) = Period(type, today)
    }
}

/** Una barra del gráfico de evolución. */
data class Bar(
    val label: String,
    val cents: Long,
    val isFuture: Boolean,
    val isSelected: Boolean,
    /** Texto completo de la barra ("mié 18 nov", "Noviembre 2026") para mostrarlo al tocarla. */
    val title: String = label,
)

/** Rango de días que muestra el gráfico de evolución de [period]. */
fun Period.chartRange(): LongRange = when (type) {
    PeriodType.DAY -> anchor.minusDays(6).toEpochDay()..anchor.toEpochDay()
    else -> range()
}

/**
 * Barras del gráfico de evolución:
 *  - día: los 7 días que terminan en el elegido;
 *  - semana: los 7 días (lun a dom);
 *  - mes: un día por barra;
 *  - año: un mes por barra.
 * Los días sin gastos valen 0.
 */
fun buckets(period: Period, daily: List<DayTotal>, today: LocalDate = LocalDate.now()): List<Bar> {
    val byDay = daily.associate { it.date to it.total }
    fun dayBar(d: LocalDate, label: String) = Bar(
        label = label,
        cents = byDay[d.toEpochDay()] ?: 0,
        isFuture = d > today,
        isSelected = period.type == PeriodType.DAY && d == period.anchor,
        title = d.shortDate(),
    )
    return when (period.type) {
        PeriodType.DAY -> (6 downTo 0).map { period.anchor.minusDays(it.toLong()) }.map { dayBar(it, it.dayOfWeek.shortDayName()) }
        PeriodType.WEEK -> (0L..6L).map { period.start.plusDays(it) }.map { dayBar(it, it.dayOfWeek.shortDayName()) }
        PeriodType.MONTH -> (0 until period.dayCount).map { period.start.plusDays(it.toLong()) }.map { d ->
            // Solo se rotulan algunos días para que las etiquetas no se amontonen.
            dayBar(d, if (d.dayOfMonth == 1 || d.dayOfMonth % 5 == 0) d.dayOfMonth.toString() else "")
        }
        PeriodType.YEAR -> (1..12).map { m ->
            val ym = YearMonth.of(period.anchor.year, m)
            val total = (ym.atDay(1).toEpochDay()..ym.atEndOfMonth().toEpochDay()).sumOf { byDay[it] ?: 0 }
            Bar(ym.shortLabel(), total, isFuture = ym.atDay(1) > today, isSelected = false, title = ym.label())
        }
    }
}
