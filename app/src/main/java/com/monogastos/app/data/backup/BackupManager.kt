package com.monogastos.app.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.monogastos.app.data.db.AppDatabase
import com.monogastos.app.data.entity.BudgetEntity
import com.monogastos.app.data.entity.CategoryEntity
import com.monogastos.app.data.entity.TransactionEntity
import com.monogastos.app.data.entity.TransactionRow
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class BackupFile(
    val version: Int = CURRENT_VERSION,
    val exportedAt: Long,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val budgets: List<BudgetEntity>,
) {
    companion object {
        const val CURRENT_VERSION = 2
    }
}

class InvalidBackupException(message: String, cause: Throwable? = null) : Exception(message, cause)

@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: AppDatabase,
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    suspend fun exportJson(uri: Uri) = withContext(Dispatchers.IO) {
        val backup = db.withTransaction {
            BackupFile(
                exportedAt = System.currentTimeMillis(),
                categories = db.categoryDao().getAll(),
                transactions = db.transactionDao().getAll(),
                budgets = db.budgetDao().getAll(),
            )
        }
        write(uri, json.encodeToString(BackupFile.serializer(), backup))
    }

    suspend fun exportCsv(uri: Uri) = withContext(Dispatchers.IO) {
        write(uri, toCsv(db.transactionDao().getAllRows()))
    }

    /** Reemplaza todos los datos. Si algo falla, la transacción se revierte y no se pierde nada. */
    suspend fun importJson(uri: Uri) = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.use { it.readBytes().decodeToString() }
            ?: throw InvalidBackupException("No se pudo leer el archivo")
        val backup = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: Exception) {
            throw InvalidBackupException("El archivo no es un backup válido de Mono Gastos", e)
        }
        if (backup.version != BackupFile.CURRENT_VERSION) {
            throw InvalidBackupException("Versión de backup no soportada: ${backup.version}")
        }
        try {
            db.withTransaction {
                // Orden seguro respecto de las claves foráneas.
                db.budgetDao().deleteAll()
                db.transactionDao().deleteAll()
                db.categoryDao().deleteAll()
                db.categoryDao().insertAll(backup.categories)
                db.transactionDao().insertAll(backup.transactions)
                db.budgetDao().insertAll(backup.budgets)
            }
        } catch (e: Exception) {
            throw InvalidBackupException("El backup tiene datos inconsistentes", e)
        }
    }

    private fun write(uri: Uri, content: String) {
        val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw InvalidBackupException("No se pudo escribir el archivo")
        out.use { it.write(content.encodeToByteArray()) }
    }

    companion object {
        fun toCsv(rows: List<TransactionRow>): String = buildString {
            append("fecha,monto,categoria,nota\n")
            rows.forEach { r ->
                append(
                    listOf(
                        LocalDate.ofEpochDay(r.date).toString(),
                        centsToDecimal(r.amountCents),
                        r.categoryName.orEmpty(),
                        r.note,
                    ).joinToString(",") { csvField(it) },
                )
                append('\n')
            }
        }

        fun centsToDecimal(cents: Long): String = "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"

        /** RFC 4180: comillas si hay coma, comilla o salto de línea. */
        fun csvField(value: String): String =
            if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + value.replace("\"", "\"\"") + "\"" else value
    }
}
