package com.monogastos.app.data

import com.monogastos.app.data.backup.BackupManager
import com.monogastos.app.data.entity.TransactionRow
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class CsvTest {
    @Test fun `escapa comas comillas y saltos de linea`() {
        assertEquals("simple", BackupManager.csvField("simple"))
        assertEquals("\"a,b\"", BackupManager.csvField("a,b"))
        assertEquals("\"dijo \"\"hola\"\"\"", BackupManager.csvField("dijo \"hola\""))
        assertEquals("\"l1\nl2\"", BackupManager.csvField("l1\nl2"))
    }

    @Test fun `monto decimal con punto`() {
        assertEquals("12.34", BackupManager.centsToDecimal(1_234))
        assertEquals("0.05", BackupManager.centsToDecimal(5))
        assertEquals("100.00", BackupManager.centsToDecimal(10_000))
    }

    @Test fun `genera encabezado y filas`() {
        val row = TransactionRow(
            id = 1, amountCents = 150_050, date = LocalDate.of(2026, 11, 17).toEpochDay(), note = "Café, medialunas",
            categoryId = 2, categoryName = "Comida", categoryIconKey = "restaurant", categoryColorArgb = 0xFFE57373,
        )
        val lines = BackupManager.toCsv(listOf(row)).trim().lines()
        assertEquals("fecha,monto,categoria,nota", lines[0])
        assertEquals("2026-11-17,1500.50,Comida,\"Café, medialunas\"", lines[1])
    }
}
