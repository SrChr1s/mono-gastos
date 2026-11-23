package com.monogastos.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.monogastos.app.data.dao.BudgetDao
import com.monogastos.app.data.dao.CategoryDao
import com.monogastos.app.data.dao.TransactionDao
import com.monogastos.app.data.entity.BudgetEntity
import com.monogastos.app.data.entity.CategoryEntity
import com.monogastos.app.data.entity.TransactionEntity

@Database(
    entities = [CategoryEntity::class, TransactionEntity::class, BudgetEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao

    companion object {
        const val NAME = "mono_gastos.db"
    }
}
