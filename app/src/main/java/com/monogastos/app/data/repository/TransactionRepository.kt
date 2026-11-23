package com.monogastos.app.data.repository

import com.monogastos.app.data.dao.TransactionDao
import com.monogastos.app.data.entity.CategoryTotal
import com.monogastos.app.data.entity.DayTotal
import com.monogastos.app.data.entity.TransactionEntity
import com.monogastos.app.data.entity.TransactionRow
import com.monogastos.app.domain.Period
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

data class TransactionFilter(
    val period: Period,
    val categoryId: Long? = null,
    val query: String = "",
)

@Singleton
class TransactionRepository @Inject constructor(private val dao: TransactionDao) {
    fun observe(filter: TransactionFilter): Flow<List<TransactionRow>> {
        val range = filter.period.range()
        return dao.observeRows(range.first, range.last, filter.categoryId, filter.query.trim())
    }

    fun observeRecent(limit: Int): Flow<List<TransactionRow>> = dao.observeRecent(limit)

    fun observeCount(): Flow<Int> = dao.observeCount()

    /** Total gastado en el rango de días (epochDay). */
    fun observeTotal(range: LongRange): Flow<Long> = dao.observeTotal(range.first, range.last)

    fun observeCountIn(range: LongRange): Flow<Int> = dao.observeCountIn(range.first, range.last)

    fun observeByCategory(range: LongRange): Flow<List<CategoryTotal>> = dao.observeExpenseByCategory(range.first, range.last)

    fun observeDailyTotals(range: LongRange): Flow<List<DayTotal>> = dao.observeDailyTotals(range.first, range.last)

    suspend fun getById(id: Long): TransactionEntity? = dao.getById(id)

    suspend fun save(transaction: TransactionEntity): Long =
        if (transaction.id == 0L) dao.insert(transaction) else { dao.update(transaction); transaction.id }

    suspend fun delete(id: Long) = dao.delete(id)

    /** Para "Deshacer": reinserta con el mismo id. */
    suspend fun restore(transaction: TransactionEntity) = dao.insertAll(listOf(transaction))
}
