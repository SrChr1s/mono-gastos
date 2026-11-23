package com.monogastos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class MascotMoodResolverTest {
    private fun home(total: Long = 0, previous: Long = 0, exceeded: Int = 0, warning: Int = 0, has: Boolean = true) =
        MascotMoodResolver.forHome(total, previous, exceeded, warning, has)

    @Test fun `sin gastos duerme`() {
        assertEquals(MonoMood.SLEEPING, home(has = false).mood)
        assertEquals(MascotTip.EMPTY, home(has = false).tip)
    }

    @Test fun `presupuesto excedido pesa mas que gastar menos`() {
        val s = home(total = 10_000, previous = 100_000, exceeded = 1)
        assertEquals(MonoMood.BROKE, s.mood)
        assertEquals(MascotTip.BUDGET_EXCEEDED, s.tip)
    }

    @Test fun `gastar mas de un 10 por ciento sobre el periodo anterior es cautela`() {
        assertEquals(MascotTip.STEADY, home(total = 110_000, previous = 100_000).tip)       // justo 10 %: parejo
        val s = home(total = 110_001, previous = 100_000)
        assertEquals(MonoMood.THINKING, s.mood)
        assertEquals(MascotTip.SPENDING_MORE, s.tip)
    }

    @Test fun `aviso de presupuesto cerca del limite`() {
        val s = home(total = 100_000, previous = 100_000, warning = 2)
        assertEquals(MonoMood.THINKING, s.mood)
        assertEquals(MascotTip.BUDGET_WARNING, s.tip)
    }

    @Test fun `gastar mas pesa mas que el aviso de presupuesto`() {
        assertEquals(MascotTip.SPENDING_MORE, home(total = 200_000, previous = 100_000, warning = 1).tip)
    }

    @Test fun `gastar menos de un 90 por ciento del periodo anterior festeja`() {
        assertEquals(MascotTip.STEADY, home(total = 90_000, previous = 100_000).tip)        // justo -10 %: parejo
        val s = home(total = 89_999, previous = 100_000)
        assertEquals(MonoMood.CELEBRATE, s.mood)
        assertEquals(MascotTip.SPENDING_LESS, s.tip)
    }

    @Test fun `sin periodo anterior con que comparar no dice que va parejo`() {
        val s = home(total = 50_000, previous = 0)
        assertEquals(MonoMood.ANALYZING, s.mood)
        assertEquals(MascotTip.NO_HISTORY, s.tip)
    }

    @Test fun `parejo solo si hay periodo anterior`() {
        val s = home(total = 100_000, previous = 100_000)
        assertEquals(MonoMood.SAVING, s.mood)
        assertEquals(MascotTip.STEADY, s.tip)
    }

    @Test fun `presupuestos`() {
        assertEquals(MonoMood.THINKING, MascotMoodResolver.forBudgets(0, 0, 0).mood)
        assertEquals(MonoMood.BROKE, MascotMoodResolver.forBudgets(1, 1, 3).mood)
        assertEquals(MonoMood.THINKING, MascotMoodResolver.forBudgets(0, 1, 3).mood)
        assertEquals(MonoMood.SAVING, MascotMoodResolver.forBudgets(0, 0, 3).mood)
    }
}
