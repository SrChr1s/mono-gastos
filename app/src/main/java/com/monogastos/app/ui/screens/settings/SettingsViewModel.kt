package com.monogastos.app.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monogastos.app.R
import com.monogastos.app.data.MascotEventBus
import com.monogastos.app.data.backup.BackupManager
import com.monogastos.app.data.backup.InvalidBackupException
import com.monogastos.app.data.receipt.AppCheckDebugToken
import com.monogastos.app.data.receipt.AppCheckInfo
import com.monogastos.app.data.repository.AppSettings
import com.monogastos.app.data.repository.SettingsRepository
import com.monogastos.app.data.repository.ThemeMode
import com.monogastos.app.domain.MonoMood
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val backup: BackupManager,
    private val mascot: MascotEventBus,
    private val appCheckToken: AppCheckDebugToken,
) : ViewModel() {
    val settings: StateFlow<AppSettings> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    /** Mensajes de resultado para el snackbar: recurso de texto o mensaje de error ya armado. */
    private val _messages = Channel<Message>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    sealed interface Message {
        data class Res(val id: Int) : Message
        data class Text(val text: String) : Message
    }

    fun setCurrency(code: String) = viewModelScope.launch { repository.setCurrency(code) }
    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch { repository.setThemeMode(mode) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { repository.setDynamicColor(enabled) }
    fun setReceiptScanEnabled(enabled: Boolean) = viewModelScope.launch { repository.setReceiptScanEnabled(enabled) }

    /** Estado de la sección "Registrar este dispositivo" (token de App Check). */
    sealed interface TokenState {
        data object Hidden : TokenState
        data object Loading : TokenState
        data object Unavailable : TokenState
        data class Ready(val info: AppCheckInfo) : TokenState
    }

    private val _token = MutableStateFlow<TokenState>(TokenState.Hidden)
    val token: StateFlow<TokenState> = _token

    /** Solo a pedido: genera el token si hace falta, lo que hace una consulta de red que se espera que sea rechazada. */
    fun showToken() {
        if (_token.value is TokenState.Loading) return
        _token.value = TokenState.Loading
        viewModelScope.launch {
            _token.value = appCheckToken.load()?.let { TokenState.Ready(it) } ?: TokenState.Unavailable
        }
    }

    fun exportJson(uri: Uri) = run(R.string.backup_exported) { backup.exportJson(uri) }
    fun exportCsv(uri: Uri) = run(R.string.csv_exported) { backup.exportCsv(uri) }
    fun importJson(uri: Uri) = run(R.string.backup_imported, celebrate = true) { backup.importJson(uri) }

    private fun run(success: Int, celebrate: Boolean = false, block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                _messages.send(Message.Res(success))
                if (celebrate) mascot.emit(MonoMood.CELEBRATE, R.string.mascot_backup_restored)
            } catch (e: InvalidBackupException) {
                _messages.send(Message.Text(e.message ?: ""))
            } catch (e: Exception) {
                _messages.send(Message.Res(R.string.backup_error))
            }
        }
    }
}
