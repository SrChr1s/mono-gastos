package com.monogastos.app.domain

import com.monogastos.app.data.entity.CategoryEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.text.Normalizer
import java.time.LocalDate

/** Lo que se pudo leer de un ticket. Cada dato puede faltar: el formulario solo completa lo que vino. */
data class ReceiptDraft(
    val amountCents: Long?,
    val date: LocalDate?,
    val categoryId: Long?,
    val note: String,
)

/** Respuesta de Gemini; el esquema que se le pide está en `GeminiReceiptScanner`. */
@Serializable
private data class ReceiptJson(
    val total: Double? = null,
    val date: String? = null,
    val merchant: String? = null,
    val category: String? = null,
)

private val lenientJson = Json { ignoreUnknownKeys = true; isLenient = true }

private const val MAX_NOTE = 60

/**
 * Convierte la respuesta de Gemini en datos para el formulario, sin confiar ciegamente en ella:
 * un monto no positivo, una fecha futura o de más de un año atrás, o una categoría que no existe se descartan.
 * Devuelve null si el JSON es inválido o no trae ni monto ni comercio (la foto no era un ticket).
 */
fun toReceiptDraft(json: String, categories: List<CategoryEntity>, today: LocalDate): ReceiptDraft? {
    val raw = runCatching { lenientJson.decodeFromString<ReceiptJson>(json) }.getOrNull() ?: return null

    val cents = raw.total?.takeIf { it.isFinite() && it > 0 }?.let { Math.round(it * 100) }?.takeIf { it > 0 }
    val date = raw.date?.let { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }
        ?.takeIf { !it.isAfter(today) && !it.isBefore(today.minusYears(1)) }
    val categoryId = raw.category?.let { name ->
        val wanted = name.normalized()
        categories.firstOrNull { !it.archived && it.name.normalized() == wanted }?.id
    }
    val note = raw.merchant?.trim().orEmpty().take(MAX_NOTE).trim()

    if (cents == null && note.isEmpty()) return null
    return ReceiptDraft(amountCents = cents, date = date, categoryId = categoryId, note = note)
}

/** Minúsculas y sin acentos: "Educación" y "educacion" son la misma categoría. */
private fun String.normalized(): String =
    Normalizer.normalize(trim(), Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
