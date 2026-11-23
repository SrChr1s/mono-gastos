package com.monogastos.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.monogastos.app.data.entity.CategoryTotal
import com.monogastos.app.data.entity.DayTotal
import com.monogastos.app.data.entity.TransactionEntity
import com.monogastos.app.data.entity.TransactionRow
import kotlinx.coroutines.flow.Flow

private const val ROW_SELECT = """
    SELECT t.id, t.amountCents, t.date, t.note,
           t.categoryId, c.name AS categoryName, c.iconKey AS categoryIconKey, c.colorArgb AS categoryColorArgb
    FROM transactions t
    LEFT JOIN categories c ON c.id = t.categoryId
"""

@Dao
interface TransactionDao {
    /** Los filtros nulos (o texto vacío) no restringen. */
    @Query(
        """$ROW_SELECT
        WHERE t.date BETWEEN :from AND :to
          AND (:categoryId IS NULL OR t.categoryId = :categoryId)
          AND (:query = '' OR t.note LIKE '%' || :query || '%' OR c.name LIKE '%' || :query || '%')
        ORDER BY t.date DESC, t.id DESC"""
    )
    fun observeRows(from: Long, to: Long, categoryId: Long?, query: String): Flow<List<TransactionRow>>

    @Query("$ROW_SELECT ORDER BY t.date DESC, t.id DESC LIMIT :limit")
    fun observeRecent(limit: Int): Flow<List<TransactionRow>>

    @Query("SELECT COUNT(*) FROM transactions")
    fun observeCount(): Flow<Int>

    /** Total gastado y cantidad de gastos del rango. */
    @Query("SELECT COALESCE(SUM(amountCents), 0) FROM transactions WHERE date BETWEEN :from AND :to")
    fun observeTotal(from: Long, to: Long): Flow<Long>

    @Query("SELECT COUNT(*) FROM transactions WHERE date BETWEEN :from AND :to")
    fun observeCountIn(from: Long, to: Long): Flow<Int>

    @Query(
        """SELECT t.categoryId AS categoryId,
                  COALESCE(c.name, 'Sin categoría') AS name,
                  COALESCE(c.colorArgb, 4288585374) AS colorArgb,
                  SUM(t.amountCents) AS total
           FROM transactions t LEFT JOIN categories c ON c.id = t.categoryId
           WHERE t.date BETWEEN :from AND :to
           GROUP BY t.categoryId ORDER BY total DESC"""
    )
    fun observeExpenseByCategory(from: Long, to: Long): Flow<List<CategoryTotal>>

    /** Total por día (solo días con gastos); agrupar en semanas/meses se hace en Kotlin. */
    @Query(
        """SELECT date, SUM(amountCents) AS total FROM transactions
           WHERE date BETWEEN :from AND :to GROUP BY date ORDER BY date"""
    )
    fun observeDailyTotals(from: Long, to: Long): Flow<List<DayTotal>>

    @Query("SELECT * FROM transactions WHERE id = :id")
    suspend fun getById(id: Long): TransactionEntity?

    @Query("SELECT * FROM transactions ORDER BY id")
    suspend fun getAll(): List<TransactionEntity>

    @Query("$ROW_SELECT ORDER BY t.date, t.id")
    suspend fun getAllRows(): List<TransactionRow>

    @Insert
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert
    suspend fun insertAll(transactions: List<TransactionEntity>)

    @Update
    suspend fun update(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM transactions")
    suspend fun deleteAll()
}
