package com.monogastos.app.domain

/** Mensaje que acompaña a la mascota; la UI lo traduce a texto. */
enum class MascotTip { EMPTY, BUDGET_EXCEEDED, SPENDING_MORE, BUDGET_WARNING, SPENDING_LESS, STEADY, NO_HISTORY }

data class MascotState(val mood: MonoMood, val tip: MascotTip)

object MascotMoodResolver {
    /** Cuánto más (o menos) que el período anterior hace falta gastar para que el mono lo note: 10 %. */
    private const val CHANGE_PERCENT = 10L

    /**
     * Estado de la mascota en Inicio. [previousCents] es el gasto del período anterior hasta el mismo punto
     * (ver `Period.comparableRange`), para no comparar un mes a medias contra uno entero.
     */
    fun forHome(
        totalCents: Long,
        previousCents: Long,
        exceededBudgets: Int,
        warningBudgets: Int,
        hasExpenses: Boolean,
    ): MascotState = when {
        !hasExpenses -> MascotState(MonoMood.SLEEPING, MascotTip.EMPTY)
        exceededBudgets > 0 -> MascotState(MonoMood.BROKE, MascotTip.BUDGET_EXCEEDED)
        previousCents > 0 && totalCents * 100 > previousCents * (100 + CHANGE_PERCENT) ->
            MascotState(MonoMood.THINKING, MascotTip.SPENDING_MORE)
        warningBudgets > 0 -> MascotState(MonoMood.THINKING, MascotTip.BUDGET_WARNING)
        previousCents > 0 && totalCents * 100 < previousCents * (100 - CHANGE_PERCENT) ->
            MascotState(MonoMood.CELEBRATE, MascotTip.SPENDING_LESS)
        // Sin período anterior no hay con qué comparar: no se puede decir que "van parejos".
        previousCents <= 0 -> MascotState(MonoMood.ANALYZING, MascotTip.NO_HISTORY)
        else -> MascotState(MonoMood.SAVING, MascotTip.STEADY)
    }

    /** Estado de la mascota en Presupuestos. null = todavía no hay presupuestos. */
    fun forBudgets(exceeded: Int, warning: Int, total: Int): MascotState = when {
        total == 0 -> MascotState(MonoMood.THINKING, MascotTip.EMPTY)
        exceeded > 0 -> MascotState(MonoMood.BROKE, MascotTip.BUDGET_EXCEEDED)
        warning > 0 -> MascotState(MonoMood.THINKING, MascotTip.BUDGET_WARNING)
        else -> MascotState(MonoMood.SAVING, MascotTip.STEADY)
    }
}
