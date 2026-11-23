package com.monogastos.app.ui.screens.transactions

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.monogastos.app.R
import com.monogastos.app.data.MascotEventBus
import com.monogastos.app.data.entity.CategoryEntity
import com.monogastos.app.data.entity.TransactionEntity
import com.monogastos.app.data.repository.BudgetRepository
import com.monogastos.app.data.receipt.ReceiptImageLoader
import com.monogastos.app.data.receipt.ReceiptScanner
import com.monogastos.app.data.receipt.ScanFailure
import com.monogastos.app.data.receipt.ScanFailureReason
import com.monogastos.app.data.repository.AppSettings
import com.monogastos.app.data.repository.CategoryRepository
import com.monogastos.app.data.repository.SettingsRepository
import com.monogastos.app.data.repository.TransactionRepository
import com.monogastos.app.domain.BudgetStatus
import com.monogastos.app.domain.MonoMood
import com.monogastos.app.domain.toReceiptDraft
import com.monogastos.app.ui.navigation.TransactionEdit
import com.monogastos.app.util.Money
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** Estado del escaneo de un ticket. [Done] y [Failed] se muestran una vez y se limpian con `consumeScanResult`. */
sealed interface ScanState {
    data object Idle : ScanState
    data object Scanning : ScanState
    data object Done : ScanState
    data class Failed(@StringRes val message: Int) : ScanState
}

@HiltViewModel
class TransactionEditViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val transactions: TransactionRepository,
    categoryRepository: CategoryRepository,
    private val budgets: BudgetRepository,
    private val mascot: MascotEventBus,
    private val scanner: ReceiptScanner,
    private val images: ReceiptImageLoader,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {
    private val route = savedStateHandle.toRoute<TransactionEdit>()
    val editingId: Long = route.id
    val isEditing get() = editingId != 0L

    val categories: StateFlow<List<CategoryEntity>> =
        categoryRepository.observeActive().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var amountText by mutableStateOf("")
    var categoryId by mutableStateOf<Long?>(null)
    var date by mutableStateOf(LocalDate.now())
    var note by mutableStateOf("")

    /** El usuario ya tocó "Guardar" con datos inválidos: recién ahí se muestran los errores. */
    var showErrors by mutableStateOf(false)
        private set
    var loading by mutableStateOf(isEditing)
        private set
    var finished by mutableStateOf(false)
        private set

    private var original: TransactionEntity? = null

    private val settings: StateFlow<AppSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    /** El botón de escanear solo existe en un gasto nuevo, con Firebase configurado y sin haberlo apagado en Ajustes. */
    val scanVisible: StateFlow<Boolean> = settings
        .map { scanner.available && it.receiptScanEnabled && !isEditing }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    val scanConsent: Boolean get() = settings.value.receiptScanConsent

    fun acceptScanConsent() {
        viewModelScope.launch { settingsRepository.setReceiptScanConsent(true) }
    }

    var scanState by mutableStateOf<ScanState>(ScanState.Idle)
        private set

    /** Carpeta de la cámara: el archivo se borra apenas se lee el ticket. */
    fun newPhotoFile() = images.newPhotoFile()

    fun consumeScanResult() {
        if (scanState !is ScanState.Scanning) scanState = ScanState.Idle
    }

    /** Lee el ticket de la foto y **rellena** el formulario. Nunca guarda: el usuario revisa y toca "Guardar". */
    fun scan(uri: Uri) {
        if (scanState is ScanState.Scanning) return
        scanState = ScanState.Scanning
        viewModelScope.launch {
            scanState = try {
                val bitmap = images.load(uri) ?: return@launch fail(R.string.scan_error_unreadable)
                val json = scanner.scan(bitmap, categories.value.map { it.name })
                val draft = toReceiptDraft(json, categories.value, LocalDate.now())
                    ?: return@launch fail(R.string.scan_not_receipt)
                draft.amountCents?.let { amountText = Money.toInputString(it) }
                draft.date?.let { date = it }
                draft.categoryId?.let { categoryId = it }
                if (note.isBlank() && draft.note.isNotEmpty()) note = draft.note
                ScanState.Done
            } catch (e: ScanFailure) {
                ScanState.Failed(
                    when (e.reason) {
                        ScanFailureReason.OFFLINE -> R.string.scan_error_offline
                        ScanFailureReason.TIMEOUT -> R.string.scan_error_timeout
                        ScanFailureReason.BUSY -> R.string.scan_error_busy
                        ScanFailureReason.REJECTED -> R.string.scan_error_rejected
                        ScanFailureReason.QUOTA -> R.string.scan_error_quota
                        ScanFailureReason.OTHER -> R.string.scan_error_other
                    },
                )
            } finally {
                images.clearCache()
            }
        }
    }

    private fun fail(@StringRes message: Int) {
        scanState = ScanState.Failed(message)
        images.clearCache()
    }

    init {
        viewModelScope.launch {
            if (isEditing) {
                transactions.getById(editingId)?.let { t ->
                    original = t
                    amountText = Money.toInputString(t.amountCents)
                    categoryId = t.categoryId
                    date = LocalDate.ofEpochDay(t.date)
                    note = t.note
                } ?: run { finished = true }
                loading = false
            }
        }
    }

    val amountCents: Long? get() = Money.parseCents(amountText)?.takeIf { it > 0 }
    val amountError get() = showErrors && amountCents == null

    fun save() {
        val amount = amountCents
        if (amount == null) {
            showErrors = true
            return
        }
        viewModelScope.launch {
            val entity = TransactionEntity(
                id = editingId,
                amountCents = amount,
                categoryId = categoryId,
                date = date.toEpochDay(),
                note = note.trim(),
                createdAt = original?.createdAt ?: System.currentTimeMillis(),
            )
            transactions.save(entity)
            if (!isEditing) react(entity)
            finished = true
        }
    }

    fun delete() {
        if (!isEditing) return
        viewModelScope.launch {
            transactions.delete(editingId)
            finished = true
        }
    }

    /** El mono reacciona: si el gasto hace pasar un presupuesto, se asusta; si no, festeja. */
    private suspend fun react(saved: TransactionEntity) {
        if (saved.categoryId != null) {
            val progress = budgets.observeProgress(YearMonth.from(LocalDate.ofEpochDay(saved.date))).first()
            if (progress.any { it.budget.categoryId == saved.categoryId && it.status == BudgetStatus.EXCEEDED }) {
                mascot.emit(MonoMood.BROKE, R.string.mascot_budget_exceeded)
                return
            }
        }
        mascot.emit(MonoMood.SHOPPING, R.string.mascot_expense_saved)
    }
}
