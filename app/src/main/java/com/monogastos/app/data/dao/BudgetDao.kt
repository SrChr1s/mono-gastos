package com.monogastos.app.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.monogastos.app.data.entity.BudgetEntity
import com.monogastos.app.data.entity.BudgetRow
import kotlinx.coroutines.flow.Flow

@Dao
interface BudgetDao {
    @Query(
        """SELECT b.id, b.categoryId, b.monthlyLimitCents,
                  c.name AS categoryName, c.iconKey AS categoryIconKey, c.colorArgb AS categoryColorArgb
           FROM budgets b JOIN categories c ON c.id = b.categoryId
           ORDER BY c.name COLLATE NOCASE"""
    )
    fun observeAll(): Flow<List<BudgetRow>>

    @Query("SELECT * FROM budgets ORDER BY id")
    suspend fun getAll(): List<BudgetEntity>

    /** Un presupuesto por categoría: si ya existe, se reemplaza. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: BudgetEntity): Long

    @Insert
    suspend fun insertAll(budgets: List<BudgetEntity>)

    @Query("DELETE FROM budgets WHERE categoryId = :categoryId")
    suspend fun deleteByCategory(categoryId: Long)

    @Query("DELETE FROM budgets")
    suspend fun deleteAll()
}
