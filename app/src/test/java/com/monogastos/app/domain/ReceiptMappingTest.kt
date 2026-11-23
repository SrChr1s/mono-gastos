package com.monogastos.app.domain

import com.monogastos.app.data.entity.CategoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReceiptMappingTest {
    private val today = LocalDate.of(2026, 11, 22)
    private val categories = listOf(
        CategoryEntity(id = 1, name = "Comida", iconKey = "x", colorArgb = 0),
        CategoryEntity(id = 8, name = "Educación", iconKey = "x", colorArgb = 0),
        CategoryEntity(id = 9, name = "Viejo", iconKey = "x", colorArgb = 0, archived = true),
    )

    private fun draft(json: String) = toReceiptDraft(json, categories, today)

    @Test fun `lee monto con decimales fecha comercio y categoria`() {
        val d = draft("""{"total": 12345.67, "date": "2026-11-20", "merchant": "Carrefour", "category": "Comida"}""")!!
        assertEquals(1_234_567L, d.amountCents)
        assertEquals(LocalDate.of(2026, 11, 20), d.date)
        assertEquals("Carrefour", d.note)
        assertEquals(1L, d.categoryId)
    }

    @Test fun `redondea bien los centavos`() {
        assertEquals(1_999L, draft("""{"total": 19.99}""")!!.amountCents)
        assertEquals(110L, draft("""{"total": 1.1}""")!!.amountCents)
    }

    @Test fun `una fecha futura se descarta`() {
        assertNull(draft("""{"total": 100, "date": "2026-11-23"}""")!!.date)
    }

    @Test fun `una fecha de hace mas de un año se descarta`() {
        assertNull(draft("""{"total": 100, "date": "2025-11-21"}""")!!.date)
        assertEquals(LocalDate.of(2025, 11, 22), draft("""{"total": 100, "date": "2025-11-22"}""")!!.date)
    }

    @Test fun `una fecha mal escrita se descarta`() {
        assertNull(draft("""{"total": 100, "date": "22/11/2026"}""")!!.date)
    }

    @Test fun `la categoria ignora acentos y mayusculas`() {
        assertEquals(8L, draft("""{"total": 100, "category": "educacion"}""")!!.categoryId)
        assertEquals(1L, draft("""{"total": 100, "category": " COMIDA "}""")!!.categoryId)
    }

    @Test fun `una categoria inexistente o archivada queda sin elegir`() {
        assertNull(draft("""{"total": 100, "category": "Mascotas"}""")!!.categoryId)
        assertNull(draft("""{"total": 100, "category": "Viejo"}""")!!.categoryId)
    }

    @Test fun `un monto cero o negativo se descarta pero el comercio sirve`() {
        val d = draft("""{"total": 0, "merchant": "Kiosco"}""")!!
        assertNull(d.amountCents)
        assertEquals("Kiosco", d.note)
        assertNull(draft("""{"total": -50}"""))
    }

    @Test fun `el comercio se recorta`() {
        val d = draft("""{"total": 10, "merchant": "${"A".repeat(100)}"}""")!!
        assertEquals(60, d.note.length)
    }

    @Test fun `una foto que no es un ticket no devuelve nada`() {
        assertNull(draft("""{}"""))
        assertNull(draft("""{"total": null, "date": null, "merchant": "  ", "category": null}"""))
    }

    @Test fun `json invalido no devuelve nada`() {
        assertNull(draft("esto no es json"))
        assertNull(draft(""))
    }

    @Test fun `ignora campos desconocidos`() {
        assertEquals(500L, draft("""{"total": 5, "extra": "x"}""")!!.amountCents)
    }
}
