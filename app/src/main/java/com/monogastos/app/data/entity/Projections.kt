package com.monogastos.app.data.entity

/** Gasto con los datos de la categoría ya resueltos para listar. */
data class TransactionRow(
    val id: Long,
    val amountCents: Long,
    val date: Long,
    val note: String,
    val categoryId: Long?,
    val categoryName: String?,
    val categoryIconKey: String?,
    val categoryColorArgb: Long?,
)

data class CategoryTotal(val categoryId: Long?, val name: String, val colorArgb: Long, val total: Long)

/** Total gastado en un día (date = epochDay). */
data class DayTotal(val date: Long, val total: Long)

data class BudgetRow(
    val id: Long,
    val categoryId: Long,
    val monthlyLimitCents: Long,
    val categoryName: String,
    val categoryIconKey: String,
    val categoryColorArgb: Long,
)
