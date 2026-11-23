package com.monogastos.app.di

import com.monogastos.app.BuildConfig
import com.monogastos.app.data.receipt.DisabledReceiptScanner
import com.monogastos.app.data.receipt.GeminiReceiptScanner
import com.monogastos.app.data.receipt.ReceiptScanner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Provider
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AiModule {
    /** Con Firebase configurado se usa Gemini; si no, un escáner "apagado" y la pantalla oculta la función. */
    @Provides
    @Singleton
    fun provideReceiptScanner(gemini: Provider<GeminiReceiptScanner>): ReceiptScanner =
        if (BuildConfig.AI_ENABLED) gemini.get() else DisabledReceiptScanner
}
