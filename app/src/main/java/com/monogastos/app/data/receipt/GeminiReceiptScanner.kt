package com.monogastos.app.data.receipt

import android.graphics.Bitmap
import android.os.SystemClock
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Modelos estables de la lista oficial de Firebase AI Logic, en orden de preferencia. Para leer un ticket alcanza
 * con el liviano (más rápido y barato); si está saturado se prueba el siguiente. Cambiarlos es tocar solo esta lista.
 */
private val MODELS = listOf("gemini-3.5-flash-lite", "gemini-3.8-flash")
private const val ATTEMPT_TIMEOUT_MS = 25_000L
private const val TAG = "ReceiptScan"

private const val PROMPT = """Leé este ticket o factura de compra argentino y devolvé los datos pedidos.
- total: el importe final pagado (con impuestos y propinas), como número con punto decimal, sin símbolos. No uses subtotales.
- date: la fecha de la compra, formato YYYY-MM-DD. Los tickets argentinos usan día/mes/año.
- merchant: el nombre del comercio, corto.
- category: la categoría que mejor describa la compra.
Si un dato no se ve claro o la imagen no es un ticket, omitilo en vez de inventarlo."""

@Singleton
class GeminiReceiptScanner @Inject constructor() : ReceiptScanner {
    override val available = true

    override suspend fun scan(image: Bitmap, categoryNames: List<String>): String {
        val schema = Schema.obj(
            mapOf(
                "total" to Schema.double(),
                "date" to Schema.string(),
                "merchant" to Schema.string(),
                // Solo puede elegir entre las categorías del usuario; sin categorías, texto libre (se descarta al mapear).
                "category" to if (categoryNames.isEmpty()) Schema.string() else Schema.enumeration(categoryNames),
            ),
            optionalProperties = listOf("total", "date", "merchant", "category"),
        )
        val ai = Firebase.ai(backend = GenerativeBackend.googleAI())
        val request = content { image(image); text(PROMPT) }

        var last: ScanFailure? = null
        for (name in MODELS) {
            val model = ai.generativeModel(
                modelName = name,
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                    temperature = 0f
                },
            )
            val started = SystemClock.elapsedRealtime()
            try {
                val response = withTimeout(ATTEMPT_TIMEOUT_MS) { model.generateContent(request) }
                Log.i(TAG, "$name respondió en ${SystemClock.elapsedRealtime() - started} ms")
                return response.text ?: throw ScanFailure(ScanFailureReason.OTHER)
            } catch (e: ScanFailure) {
                throw e
            } catch (e: TimeoutCancellationException) {
                // Solo tiempos y tipos de error en el log: nunca el contenido del ticket.
                Log.w(TAG, "$name no respondió en ${ATTEMPT_TIMEOUT_MS} ms")
                last = ScanFailure(ScanFailureReason.BUSY, e)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = classify(e)
                Log.w(TAG, "$name falló tras ${SystemClock.elapsedRealtime() - started} ms: ${e::class.simpleName} -> $reason")
                last = ScanFailure(reason, e)
                // Solo se pasa al siguiente modelo si el problema es de capacidad de Google; lo demás (sin red,
                // App Check, cupo) fallaría igual con cualquier modelo.
                if (reason != ScanFailureReason.BUSY) throw last
            }
        }
        throw last ?: ScanFailure(ScanFailureReason.OTHER)
    }

    /** Mira toda la cadena de causas: el SDK envuelve el error de red dentro de sus propias excepciones. */
    private fun classify(e: Throwable): ScanFailureReason {
        val chain = generateSequence(e) { it.cause }.take(8).toList()
        val text = chain.joinToString(" | ") { "${it::class.simpleName} ${it.message}" }.lowercase()
        return when {
            chain.any { it is java.net.UnknownHostException || it is java.net.ConnectException || it is java.net.SocketTimeoutException } -> ScanFailureReason.OFFLINE
            "app check" in text || "appcheck" in text || "permission" in text || "403" in text || "api key" in text || "not enabled" in text -> ScanFailureReason.REJECTED
            "quota" in text || "429" in text || "rate" in text && "limit" in text -> ScanFailureReason.QUOTA
            "high demand" in text || "overloaded" in text || "unavailable" in text || "503" in text || "serverexception" in text -> ScanFailureReason.BUSY
            "timeout" in text || "timed out" in text -> ScanFailureReason.TIMEOUT
            chain.any { it is IOException } -> ScanFailureReason.OFFLINE
            else -> ScanFailureReason.OTHER
        }
    }
}
