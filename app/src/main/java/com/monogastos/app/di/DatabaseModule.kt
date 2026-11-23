package com.monogastos.app.di

import android.content.Context
import androidx.room.Room
import com.monogastos.app.data.dao.BudgetDao
import com.monogastos.app.data.dao.CategoryDao
import com.monogastos.app.data.dao.TransactionDao
import com.monogastos.app.data.db.AppDatabase
import com.monogastos.app.data.db.DefaultData
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addCallback(DefaultData.seedCallback)
            // v1 tenía cuentas e ingresos: al pasar a "solo gastos" se arranca de cero y se vuelven a sembrar las categorías.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides fun categoryDao(db: AppDatabase): CategoryDao = db.categoryDao()
    @Provides fun transactionDao(db: AppDatabase): TransactionDao = db.transactionDao()
    @Provides fun budgetDao(db: AppDatabase): BudgetDao = db.budgetDao()
}
