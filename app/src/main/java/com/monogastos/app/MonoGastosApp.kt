package com.monogastos.app

import android.app.Application
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MonoGastosApp : Application() {
    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.AI_ENABLED) {
            // Uso personal por APK: App Check con el proveedor "debug". Cada dispositivo imprime un token en
            // logcat ("DebugAppCheckProvider") que se registra una vez en la consola de Firebase.
            Firebase.appCheck.installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance())
        }
    }
}
