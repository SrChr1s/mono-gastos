package com.monogastos.app.ui.navigation

import kotlinx.serialization.Serializable

@Serializable object Onboarding
@Serializable object Home
@Serializable object Transactions
@Serializable object Budgets
@Serializable data class TransactionEdit(val id: Long = 0)
@Serializable object Settings
@Serializable object Categories
