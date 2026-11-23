package com.monogastos.app.data.repository

import com.monogastos.app.data.dao.BudgetDao
import com.monogastos.app.data.dao.TransactionDao
import com.monogastos.app.data.entity.BudgetEntity
import com.monogastos.app.data.entity.BudgetRow
import com.monogastos.app.domain.BudgetStatus
import com.monogastos.app.domain.budgetStatus
import com.monogastos.app.util.epochDayRange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

data class BudgetProgress(val budget: BudgetRow, val spentCents: Long) {
    val status: BudgetStatus get() = budgetStatus(spentCents, budget.monthlyLimitCents)
    val remainingCents: Long get() = budget.monthlyLimitCents - spentCents
}

@Singleton
class BudgetRepository @Inject constructor(
    private val budgetDao: BudgetDao,
    private val transactionDao: TransactionDao,
) {
    fun observeProgress(month: YearMonth): Flow<List<BudgetProgress>> {
        val range = month.epochDayRange()
        return combine(budgetDao.observeAll(), transactionDao.observeExpenseByCategory(range.first, range.last)) { budgets, spent ->
            val byCategory = spent.associate { it.categoryId to it.total }
            budgets.map { BudgetProgress(it, byCategory[it.categoryId] ?: 0) }
        }
    }

    suspend fun save(categoryId: Long, limitCents: Long) {
        budgetDao.upsert(BudgetEntity(categoryId = categoryId, monthlyLimitCents = limitCents))
    }

    suspend fun delete(categoryId: Long) = budgetDao.deleteByCategory(categoryId)
}
