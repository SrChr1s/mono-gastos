package com.monogastos.app.data.receipt

import android.graphics.Bitmap

/** Por qué falló un escaneo: la pantalla elige el mensaje según el motivo. */
/** BUSY: los servidores de Google están saturados (o no respondieron a tiempo). */
enum class ScanFailureReason { OFFLINE, TIMEOUT, BUSY, REJECTED, QUOTA, OTHER }

class ScanFailure(val reason: ScanFailureReason, cause: Throwable? = null) : Exception(reason.name, cause)

/** Lee un ticket a partir de una foto. La implementación real usa Gemini; sin Firebase configurado no está disponible. */
interface ReceiptScanner {
    val available: Boolean

    /**
     * Devuelve el JSON crudo con total, fecha, comercio y categoría (se interpreta en `toReceiptDraft`).
     * [categoryNames] son las categorías activas del usuario: Gemini solo puede elegir entre ellas.
     * @throws ScanFailure si no se pudo completar.
     */
    suspend fun scan(image: Bitmap, categoryNames: List<String>): String
}

/** Se usa cuando la app se compila sin `google-services.json`. */
object DisabledReceiptScanner : ReceiptScanner {
    override val available = false
    override suspend fun scan(image: Bitmap, categoryNames: List<String>): String = throw ScanFailure(ScanFailureReason.OTHER)
}
