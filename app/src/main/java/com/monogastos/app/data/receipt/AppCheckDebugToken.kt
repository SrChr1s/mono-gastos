package com.monogastos.app.data.receipt

import android.content.Context
import com.google.android.gms.tasks.Task
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.appCheck
import com.monogastos.app.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/** Token de depuración de App Check de este dispositivo y dónde registrarlo. */
data class AppCheckInfo(val token: String, val consoleUrl: String)

/**
 * Permite ver el token de App Check desde la app, sin tener que buscarlo en logcat.
 *
 * El proveedor "debug" genera un token la primera vez que se usa y lo guarda en SharedPreferences. Acá se le pide
 * uno (falla si el dispositivo no está registrado, y no importa: solo se necesita que genere el suyo) y se lee de
 * ahí. Los nombres del archivo y la clave son detalles internos de `firebase-appcheck-debug`: si cambian al
 * actualizar la librería, [load] devuelve null y Ajustes muestra que no está disponible.
 */
@Singleton
class AppCheckDebugToken @Inject constructor(@ApplicationContext private val context: Context) {

    suspend fun load(): AppCheckInfo? = withContext(Dispatchers.IO) {
        if (!BuildConfig.AI_ENABLED) return@withContext null
        runCatching {
            val app = FirebaseApp.getInstance()
            awaitQuietly(Firebase.appCheck.getAppCheckToken(false))
            val token = context
                .getSharedPreferences("com.google.firebase.appcheck.debug.store.${app.persistenceKey}", Context.MODE_PRIVATE)
                .getString("com.google.firebase.appcheck.debug.DEBUG_SECRET", null)
                ?.takeIf { it.isNotBlank() } ?: return@runCatching null
            val options = app.options
            AppCheckInfo(
                token = token,
                consoleUrl = "https://console.firebase.google.com/project/${options.projectId}/appcheck/apps" +
                    "?selectedAppId=${options.applicationId}",
            )
        }.getOrNull()
    }

    /** Espera la tarea ignorando su resultado: un rechazo del servidor es lo esperado en un dispositivo sin registrar. */
    private suspend fun awaitQuietly(task: Task<*>) = suspendCancellableCoroutine { cont ->
        task.addOnCompleteListener { if (cont.isActive) cont.resume(Unit) }
    }
}
