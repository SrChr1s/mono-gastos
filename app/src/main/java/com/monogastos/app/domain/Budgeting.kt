package com.monogastos.app.domain

enum class BudgetStatus { OK, WARNING, EXCEEDED }

/** Verde < 80 %, ámbar de 80 % a 100 % (inclusive), rojo > 100 %. */
fun budgetStatus(spentCents: Long, limitCents: Long): BudgetStatus = when {
    limitCents <= 0 -> BudgetStatus.OK
    spentCents > limitCents -> BudgetStatus.EXCEEDED
    spentCents * 100 >= limitCents * 80 -> BudgetStatus.WARNING
    else -> BudgetStatus.OK
}

/** Fracción gastada (puede superar 1.0). */
fun budgetRatio(spentCents: Long, limitCents: Long): Float =
    if (limitCents <= 0) 0f else (spentCents.toDouble() / limitCents).toFloat()
