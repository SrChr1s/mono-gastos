package com.monogastos.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetingTest {
    @Test fun `verde por debajo del 80 por ciento`() {
        assertEquals(BudgetStatus.OK, budgetStatus(0, 10_000))
        assertEquals(BudgetStatus.OK, budgetStatus(7_999, 10_000))
    }

    @Test fun `ambar desde 80 hasta 100 inclusive`() {
        assertEquals(BudgetStatus.WARNING, budgetStatus(8_000, 10_000))
        assertEquals(BudgetStatus.WARNING, budgetStatus(10_000, 10_000))
    }

    @Test fun `rojo al pasarse`() {
        assertEquals(BudgetStatus.EXCEEDED, budgetStatus(10_001, 10_000))
    }

    @Test fun `limite cero o negativo no alerta`() {
        assertEquals(BudgetStatus.OK, budgetStatus(5_000, 0))
        assertEquals(0f, budgetRatio(5_000, 0), 0f)
    }

    @Test fun `ratio puede superar uno`() {
        assertEquals(1.5f, budgetRatio(15_000, 10_000), 0.0001f)
    }
}
