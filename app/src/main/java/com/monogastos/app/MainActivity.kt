package com.monogastos.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.monogastos.app.data.repository.ThemeMode
import com.monogastos.app.ui.AppViewModel
import com.monogastos.app.ui.MonoApp
import com.monogastos.app.ui.components.LocalCurrency
import com.monogastos.app.ui.theme.MonoGastosTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val appViewModel: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        splash.setKeepOnScreenCondition { appViewModel.settings.value == null }

        setContent {
            val settings by appViewModel.settings.collectAsState()
            val current = settings ?: return@setContent // todavía en splash
            val dark = when (current.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            MonoGastosTheme(darkTheme = dark, dynamicColor = current.dynamicColor) {
                CompositionLocalProvider(LocalCurrency provides current.currency) {
                    // La pantalla inicial se decide una sola vez: onboarding si es el primer arranque.
                    MonoApp(onboardingDone = startOnboardingDone, mascotEvents = appViewModel.mascotEvents)
                }
            }
        }
    }

    private val startOnboardingDone: Boolean
        get() = startDecision ?: (appViewModel.settings.value?.onboardingDone ?: false).also { startDecision = it }

    private var startDecision: Boolean? = null
}
