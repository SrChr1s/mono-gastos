package com.monogastos.app

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import com.monogastos.app.data.backup.BackupManager
import com.monogastos.app.data.backup.InvalidBackupException
import com.monogastos.app.data.db.AppDatabase
import com.monogastos.app.data.entity.BudgetEntity
import com.monogastos.app.data.entity.CategoryEntity
import com.monogastos.app.data.entity.TransactionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.time.LocalDate

class DatabaseTest {
    private lateinit var context: Context
    private lateinit var db: AppDatabase

    private val day = LocalDate.of(2026, 11, 17).toEpochDay()
    private val prevMonthDay = LocalDate.of(2026, 10, 5).toEpochDay()

    @Before fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    }

    @After fun tearDown() = db.close()

    private suspend fun category(name: String) =
        db.categoryDao().insert(CategoryEntity(name = name, iconKey = "category", colorArgb = 0xFF90A4AE))

    private suspend fun tx(amount: Long, cat: Long? = null, date: Long = day, note: String = "") =
        db.transactionDao().insert(TransactionEntity(amountCents = amount, categoryId = cat, date = date, note = note))

    @Test fun totalDelRangoExcluyeOtrosMeses() = runBlocking {
        tx(40_000)
        tx(10_000, date = day + 3)
        tx(999_000, date = prevMonthDay)

        val range = LocalDate.of(2026, 11, 1).toEpochDay()..LocalDate.of(2026, 11, 30).toEpochDay()
        assertEquals(50_000L, db.transactionDao().observeTotal(range.first, range.last).first())
        assertEquals(2, db.transactionDao().observeCountIn(range.first, range.last).first())
    }

    @Test fun totalSinGastosEsCero() = runBlocking {
        assertEquals(0L, db.transactionDao().observeTotal(day, day).first())
    }

    @Test fun totalesPorDiaAgrupanYOrdenan() = runBlocking {
        tx(10_000)
        tx(5_000)
        tx(7_000, date = day - 2)
        tx(1_000, date = day + 40) // fuera del rango pedido

        val rows = db.transactionDao().observeDailyTotals(day - 7, day + 7).first()
        assertEquals(listOf(day - 2, day), rows.map { it.date })
        assertEquals(listOf(7_000L, 15_000L), rows.map { it.total })
    }

    @Test fun gastoPorCategoriaIncluyeSinCategoria() = runBlocking {
        val food = category("Comida")
        tx(30_000, cat = food)
        tx(10_000, cat = food)
        tx(5_000, cat = null)

        val rows = db.transactionDao().observeExpenseByCategory(day, day).first()
        assertEquals(listOf("Comida", "Sin categoría"), rows.map { it.name })
        assertEquals(listOf(40_000L, 5_000L), rows.map { it.total })
    }

    @Test fun filtrosDeListado() = runBlocking {
        val food = category("Comida"); val fun_ = category("Ocio")
        tx(1_000, cat = food, note = "Pizza")
        tx(2_000, cat = fun_, note = "Cine")
        tx(3_000, cat = fun_, note = "Otro día", date = day + 1)

        val dao = db.transactionDao()
        suspend fun rows(cat: Long? = null, q: String = "", to: Long = day) = dao.observeRows(day, to, cat, q).first()

        assertEquals(2, rows().size)
        assertEquals(3, rows(to = day + 1).size)
        assertEquals(1, rows(cat = food).size)
        assertEquals("Cine", rows(q = "cin").single().note)
        assertEquals("Pizza", rows(q = "comi").single().note)   // busca también por categoría
        assertEquals(0, rows(q = "inexistente").size)
        // Más nuevo primero.
        assertEquals("Otro día", rows(to = day + 1).first().note)
    }

    @Test fun elListadoTraeLaCategoriaResuelta() = runBlocking {
        val food = category("Comida")
        tx(1_000, cat = food)
        tx(2_000, cat = null)
        val rows = db.transactionDao().observeRows(day, day, null, "").first()
        assertEquals(setOf("Comida", null), rows.map { it.categoryName }.toSet())
    }

    @Test fun borrarCategoriaDejaLosMovimientosSinCategoriaYBorraSuPresupuesto() = runBlocking {
        val food = category("Comida")
        db.budgetDao().upsert(BudgetEntity(categoryId = food, monthlyLimitCents = 10_000))
        val t = tx(1_000, cat = food)

        db.categoryDao().delete(food)

        assertNull(db.transactionDao().getById(t)!!.categoryId)
        assertTrue(db.budgetDao().getAll().isEmpty())
    }

    @Test fun unPresupuestoPorCategoriaSeReemplaza() = runBlocking {
        val food = category("Comida")
        db.budgetDao().upsert(BudgetEntity(categoryId = food, monthlyLimitCents = 10_000))
        db.budgetDao().upsert(BudgetEntity(categoryId = food, monthlyLimitCents = 20_000))
        assertEquals(listOf(20_000L), db.budgetDao().getAll().map { it.monthlyLimitCents })
    }

    // ---- Backup -------------------------------------------------------------------------------

    private fun tempUri(name: String): Uri = Uri.fromFile(File(context.cacheDir, name).also { it.delete() })

    @Test fun backupIdaYVueltaConservaTodo() = runBlocking {
        val food = category("Comida")
        tx(1_234, cat = food, note = "Café, \"doble\"")
        tx(90_000)
        db.budgetDao().upsert(BudgetEntity(categoryId = food, monthlyLimitCents = 50_000))

        val backup = BackupManager(context, db)
        val uri = tempUri("roundtrip.json")
        backup.exportJson(uri)

        val before = Snapshot.of(db)
        // Cambiar los datos y restaurar: tiene que volver exactamente al estado exportado.
        tx(999)
        db.budgetDao().deleteAll()
        backup.importJson(uri)

        assertEquals(before, Snapshot.of(db))
    }

    @Test fun importarUnArchivoInvalidoNoTocaLosDatos() = runBlocking {
        tx(1_000)
        val before = Snapshot.of(db)

        val bad = File(context.cacheDir, "bad.json").apply { writeText("{ esto no es un backup") }
        val error = runCatching { BackupManager(context, db).importJson(Uri.fromFile(bad)) }.exceptionOrNull()

        assertTrue(error is InvalidBackupException)
        assertEquals(before, Snapshot.of(db))
    }

    @Test fun importarUnBackupDeLaVersionAnteriorSeRechazaSinTocarNada() = runBlocking {
        tx(1_000)
        val before = Snapshot.of(db)

        // Formato v1: tenía cuentas e ingresos.
        val json = """{"version":1,"exportedAt":0,"accounts":[],"categories":[],"transactions":[],"budgets":[]}"""
        val file = File(context.cacheDir, "v1.json").apply { writeText(json) }
        val error = runCatching { BackupManager(context, db).importJson(Uri.fromFile(file)) }.exceptionOrNull()

        assertTrue(error is InvalidBackupException)
        assertEquals(before, Snapshot.of(db))
    }

    @Test fun importarUnBackupInconsistenteSeRevierte() = runBlocking {
        tx(1_000)
        val before = Snapshot.of(db)

        // Gasto que apunta a una categoría inexistente: viola la clave foránea.
        val json = """{"version":2,"exportedAt":0,"categories":[],
            "transactions":[{"id":1,"amountCents":1,"categoryId":42,"date":0,"createdAt":0}],"budgets":[]}"""
        val file = File(context.cacheDir, "inconsistent.json").apply { writeText(json) }
        val error = runCatching { BackupManager(context, db).importJson(Uri.fromFile(file)) }.exceptionOrNull()

        assertTrue(error is InvalidBackupException)
        assertEquals("la transacción fallida debe dejar los datos intactos", before, Snapshot.of(db))
    }

    private data class Snapshot(
        val categories: List<CategoryEntity>,
        val transactions: List<TransactionEntity>, val budgets: List<BudgetEntity>,
    ) {
        companion object {
            suspend fun of(db: AppDatabase) = Snapshot(
                db.categoryDao().getAll(), db.transactionDao().getAll(), db.budgetDao().getAll(),
            )
        }
    }
}
