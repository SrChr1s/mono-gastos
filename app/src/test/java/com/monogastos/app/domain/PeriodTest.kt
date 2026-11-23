package com.monogastos.app.domain

import com.monogastos.app.data.entity.DayTotal
import com.monogastos.app.util.label
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodTest {
    private fun d(y: Int, m: Int, day: Int) = LocalDate.of(y, m, day)
    private fun p(type: PeriodType, date: LocalDate) = Period(type, date)

    @Test fun `la semana va de lunes a domingo`() {
        val w = p(PeriodType.WEEK, d(2026, 11, 18)) // miércoles
        assertEquals(d(2026, 11, 16), w.start)
        assertEquals(d(2026, 11, 22), w.end)
        assertEquals(7, w.dayCount)
        // Un domingo pertenece a la semana que termina en él.
        assertEquals(d(2026, 11, 16), p(PeriodType.WEEK, d(2026, 11, 22)).start)
        assertEquals(d(2026, 11, 23), p(PeriodType.WEEK, d(2026, 11, 23)).start)
    }

    @Test fun `rangos de mes y de año`() {
        assertEquals(d(2026, 11, 1), p(PeriodType.MONTH, d(2026, 11, 17)).start)
        assertEquals(d(2026, 11, 30), p(PeriodType.MONTH, d(2026, 11, 17)).end)
        assertEquals(29, p(PeriodType.MONTH, d(2028, 2, 10)).dayCount)   // bisiesto
        assertEquals(28, p(PeriodType.MONTH, d(2026, 2, 10)).dayCount)
        assertEquals(d(2026, 1, 1), p(PeriodType.YEAR, d(2026, 11, 17)).start)
        assertEquals(d(2026, 12, 31), p(PeriodType.YEAR, d(2026, 11, 17)).end)
        assertEquals(366, p(PeriodType.YEAR, d(2028, 6, 1)).dayCount)
    }

    @Test fun `el rango en epochDay incluye ambos extremos`() {
        val r = p(PeriodType.DAY, d(2026, 11, 17)).range()
        assertEquals(r.first, r.last)
        val m = p(PeriodType.MONTH, d(2026, 11, 17)).range()
        assertEquals(30L, m.last - m.first + 1)
    }

    @Test fun `anterior y siguiente`() {
        assertEquals(d(2026, 11, 16), p(PeriodType.DAY, d(2026, 11, 17)).previous().anchor)
        assertEquals(d(2026, 11, 9), p(PeriodType.WEEK, d(2026, 11, 17)).previous().start)
        val prevMonth = p(PeriodType.MONTH, d(2026, 3, 31)).previous()   // febrero no tiene 31
        assertEquals(d(2026, 2, 1), prevMonth.start)
        assertEquals(d(2026, 2, 28), prevMonth.end)
        assertEquals(d(2025, 1, 1), p(PeriodType.YEAR, d(2026, 5, 5)).previous().start)
        assertEquals(d(2027, 1, 1), p(PeriodType.MONTH, d(2026, 12, 31)).next().start)
    }

    @Test fun `solo se puede avanzar hasta el periodo actual`() {
        val today = d(2026, 11, 17)
        assertTrue(p(PeriodType.MONTH, d(2026, 10, 3)).hasNext(today))
        assertFalse(p(PeriodType.MONTH, today).hasNext(today))
        assertTrue(p(PeriodType.MONTH, today).isCurrent(today))
        assertFalse(p(PeriodType.WEEK, d(2026, 11, 9)).isCurrent(today))
    }

    @Test fun `un periodo en curso se compara solo contra el mismo tramo del anterior`() {
        val today = d(2026, 11, 10)
        val r = p(PeriodType.MONTH, today).comparableRange(today)
        assertEquals(d(2026, 10, 1).toEpochDay(), r.first)
        assertEquals(d(2026, 10, 10).toEpochDay(), r.last)
        // Si ya terminó, se compara contra el anterior completo.
        assertEquals(p(PeriodType.MONTH, d(2026, 9, 1)).range(), p(PeriodType.MONTH, d(2026, 10, 1)).comparableRange(today))
        // Semana en curso: un miércoles se compara con lunes–miércoles de la anterior.
        val wed = d(2026, 11, 18)
        val w = p(PeriodType.WEEK, wed).comparableRange(wed)
        assertEquals(d(2026, 11, 9).toEpochDay(), w.first)
        assertEquals(d(2026, 11, 11).toEpochDay(), w.last)
    }

    @Test fun `el tramo comparable no se pasa del largo del periodo anterior`() {
        // 31 de marzo contra febrero (28 días): tope en el último día de febrero.
        val today = d(2026, 3, 31)
        assertEquals(d(2026, 2, 28).toEpochDay(), p(PeriodType.MONTH, today).comparableRange(today).last)
    }

    @Test fun `promedio diario usa los dias transcurridos si esta en curso`() {
        val today = d(2026, 11, 10)
        assertEquals(10, p(PeriodType.MONTH, today).daysForAverage(today))
        assertEquals(30, p(PeriodType.MONTH, d(2026, 10, 1)).daysForAverage(today) - 1) // octubre tiene 31
    }

    @Test fun `etiquetas`() {
        val today = d(2026, 11, 17)
        assertEquals("Hoy", p(PeriodType.DAY, today).label(today))
        assertEquals("Ayer", p(PeriodType.DAY, d(2026, 11, 16)).label(today))
        assertEquals("16–22 nov", p(PeriodType.WEEK, today).label(today))
        assertEquals("26 oct – 1 nov", p(PeriodType.WEEK, d(2026, 10, 28)).label(today))
        assertEquals("29 dic 2025 – 4 ene 2026", p(PeriodType.WEEK, d(2026, 1, 1)).label(today))
        assertEquals("Noviembre 2026", p(PeriodType.MONTH, today).label(today))
        assertEquals("2026", p(PeriodType.YEAR, today).label(today))
    }

    @Test fun `barras de la semana`() {
        val week = p(PeriodType.WEEK, d(2026, 11, 18))
        val daily = listOf(DayTotal(d(2026, 11, 16).toEpochDay(), 100), DayTotal(d(2026, 11, 18).toEpochDay(), 250))
        val bars = buckets(week, daily, today = d(2026, 11, 19))
        assertEquals(7, bars.size)
        assertEquals(listOf(100L, 0L, 250L, 0L, 0L, 0L, 0L), bars.map { it.cents })
        assertEquals(listOf(false, false, false, false, true, true, true), bars.map { it.isFuture })
    }

    @Test fun `barras del dia son los ultimos 7 dias y resaltan el elegido`() {
        val day = p(PeriodType.DAY, d(2026, 11, 17))
        val bars = buckets(day, listOf(DayTotal(d(2026, 11, 17).toEpochDay(), 500)), today = d(2026, 11, 17))
        assertEquals(7, bars.size)
        assertEquals(500L, bars.last().cents)
        assertTrue(bars.last().isSelected)
        assertEquals(1, bars.count { it.isSelected })
    }

    @Test fun `barras del mes son un dia por barra y rotulan algunos`() {
        val month = p(PeriodType.MONTH, d(2026, 11, 1))
        val bars = buckets(month, emptyList(), today = d(2026, 11, 17))
        assertEquals(30, bars.size)
        assertEquals("1", bars[0].label)
        assertEquals("", bars[1].label)
        assertEquals("5", bars[4].label)
        assertEquals("30", bars[29].label)
        assertFalse(bars[16].isFuture)  // 17
        assertTrue(bars[17].isFuture)   // 18
    }

    @Test fun `barras del anio suman por mes`() {
        val year = p(PeriodType.YEAR, d(2026, 6, 1))
        val daily = listOf(
            DayTotal(d(2026, 1, 5).toEpochDay(), 100), DayTotal(d(2026, 1, 20).toEpochDay(), 50),
            DayTotal(d(2026, 11, 1).toEpochDay(), 700),
        )
        val bars = buckets(year, daily, today = d(2026, 11, 17))
        assertEquals(12, bars.size)
        assertEquals(150L, bars[0].cents)
        assertEquals(700L, bars[10].cents)
        assertEquals("Ene", bars[0].label)
        assertFalse(bars[10].isFuture)
        assertTrue(bars[11].isFuture)
    }
}
