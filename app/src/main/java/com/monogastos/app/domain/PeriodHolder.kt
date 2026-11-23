package com.monogastos.app.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Período elegido, compartido entre Inicio y Gastos: al cambiar de pestaña se sigue mirando lo mismo. */
@Singleton
class PeriodHolder @Inject constructor() {
    private val _period = MutableStateFlow(Period.current(PeriodType.MONTH))
    val period: StateFlow<Period> = _period

    fun set(period: Period) { _period.value = period }

    /** Cambia el tipo conservando el día de referencia. Al cambiar de tipo vuelve a "hoy" si ya estaba en el actual. */
    fun setType(type: PeriodType) { _period.value = _period.value.withType(type) }
}
