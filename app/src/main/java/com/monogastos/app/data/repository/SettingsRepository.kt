package com.monogastos.app.data.repository

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val currency: String = "ARS",
    val onboardingDone: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    /** Material You (colores del fondo de pantalla). Apagado por defecto para respetar la paleta del mono. */
    val dynamicColor: Boolean = false,
    /** Aceptó el aviso de que la foto del ticket se envía a Gemini. */
    val receiptScanConsent: Boolean = false,
    /** Interruptor de Ajustes: oculta el escaneo de tickets sin borrar el consentimiento. */
    val receiptScanEnabled: Boolean = true,
)

private val Context.dataStore by preferencesDataStore(name = "settings")

@Singleton
class SettingsRepository @Inject constructor(@ApplicationContext private val context: Context) {
    private object Keys {
        val currency = stringPreferencesKey("currency")
        val onboardingDone = booleanPreferencesKey("onboarding_done")
        val themeMode = stringPreferencesKey("theme_mode")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val receiptScanConsent = booleanPreferencesKey("receipt_scan_consent")
        val receiptScanEnabled = booleanPreferencesKey("receipt_scan_enabled")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { it.toSettings() }

    suspend fun setCurrency(code: String) = context.dataStore.edit { it[Keys.currency] = code }
    suspend fun setOnboardingDone(done: Boolean) = context.dataStore.edit { it[Keys.onboardingDone] = done }
    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.themeMode] = mode.name }
    suspend fun setDynamicColor(enabled: Boolean) = context.dataStore.edit { it[Keys.dynamicColor] = enabled }
    suspend fun setReceiptScanConsent(accepted: Boolean) = context.dataStore.edit { it[Keys.receiptScanConsent] = accepted }
    suspend fun setReceiptScanEnabled(enabled: Boolean) = context.dataStore.edit { it[Keys.receiptScanEnabled] = enabled }

    private fun Preferences.toSettings() = AppSettings(
        currency = this[Keys.currency] ?: "ARS",
        onboardingDone = this[Keys.onboardingDone] ?: false,
        themeMode = this[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM,
        dynamicColor = this[Keys.dynamicColor] ?: false,
        receiptScanConsent = this[Keys.receiptScanConsent] ?: false,
        receiptScanEnabled = this[Keys.receiptScanEnabled] ?: true,
    )
}
