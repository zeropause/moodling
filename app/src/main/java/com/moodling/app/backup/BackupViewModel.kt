package com.moodling.app.backup

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.moodling.app.goal.GoalValidationError
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

sealed interface BackupMessage {
    data object ExportSuccess : BackupMessage
    data object ExportError : BackupMessage
    data class ImportSuccess(val preview: ImportPreview) : BackupMessage
    data class ImportError(
        val error: BackupError,
        val formatArgs: List<String> = emptyList(),
        val goalError: GoalValidationError? = null,
    ) : BackupMessage
}

data class PendingImport(
    val payload: BackupPayload,
    val preview: ImportPreview,
)

data class BackupUiState(
    val isSheetVisible: Boolean = false,
    val isBusy: Boolean = false,
    val pendingImport: PendingImport? = null,
    val message: BackupMessage? = null,
)

class BackupViewModel(
    private val backupRepository: BackupRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    fun openSheet() {
        _uiState.value = _uiState.value.copy(isSheetVisible = true, message = null)
    }

    fun closeSheet() {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(isSheetVisible = false, message = null)
    }

    fun exportToUri(
        contentResolver: ContentResolver,
        uri: Uri,
        exportedAt: Long = System.currentTimeMillis(),
    ) {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(isSheetVisible = true, isBusy = true, message = null)

        viewModelScope.launch {
            try {
                val snapshot = backupRepository.readSnapshot()
                val json = BackupCodec.encode(
                    entries = snapshot.entries,
                    goals = snapshot.goals,
                    exportedAt = exportedAt,
                )
                withContext(Dispatchers.IO) {
                    val stream = contentResolver.openOutputStream(uri, "wt")
                        ?: throw IOException("Tidak dapat membuka berkas tujuan.")
                    backupRepository.writeUtf8(stream, json)
                }
                _uiState.value = _uiState.value.copy(
                    isSheetVisible = true,
                    isBusy = false,
                    message = BackupMessage.ExportSuccess,
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSheetVisible = true,
                    isBusy = false,
                    message = BackupMessage.ExportError,
                )
            }
        }
    }

    fun inspectImportUri(
        contentResolver: ContentResolver,
        uri: Uri,
        today: LocalDate = LocalDate.now(),
    ) {
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(isSheetVisible = true, isBusy = true, message = null)

        viewModelScope.launch {
            try {
                val jsonText = withContext(Dispatchers.IO) {
                    val stream = contentResolver.openInputStream(uri)
                        ?: throw IOException("Tidak dapat membuka berkas cadangan.")
                    stream.use { backupRepository.readUtf8WithLimit(it) }
                }
                val payload = BackupCodec.decodeAndValidate(jsonText, today = today)
                val preview = backupRepository.analyzeImport(payload)
                _uiState.value = _uiState.value.copy(
                    isSheetVisible = true,
                    isBusy = false,
                    pendingImport = PendingImport(payload = payload, preview = preview),
                )
            } catch (e: BackupFormatException) {
                _uiState.value = _uiState.value.copy(
                    isSheetVisible = true,
                    isBusy = false,
                    pendingImport = null,
                    message = BackupMessage.ImportError(
                        error = e.error,
                        formatArgs = e.formatArgs,
                        goalError = e.goalError,
                    ),
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSheetVisible = true,
                    isBusy = false,
                    pendingImport = null,
                    message = BackupMessage.ImportError(BackupError.READ_FAILED),
                )
            }
        }
    }

    fun dismissImportConfirm() {
        _uiState.value = _uiState.value.copy(pendingImport = null)
    }

    fun confirmImport() {
        val pending = _uiState.value.pendingImport ?: return
        if (_uiState.value.isBusy) return
        _uiState.value = _uiState.value.copy(
            isSheetVisible = true,
            isBusy = true,
            pendingImport = null,
            message = null,
        )

        viewModelScope.launch {
            try {
                val result = backupRepository.applyImport(pending.payload)
                _uiState.value = _uiState.value.copy(
                    isSheetVisible = true,
                    isBusy = false,
                    message = BackupMessage.ImportSuccess(result),
                )
            } catch (_: Exception) {
                _uiState.value = _uiState.value.copy(
                    isSheetVisible = true,
                    isBusy = false,
                    message = BackupMessage.ImportError(BackupError.IMPORT_FAILED),
                )
            }
        }
    }

    companion object {
        fun factory(backupRepository: BackupRepository): ViewModelProvider.Factory = viewModelFactory {
            initializer { BackupViewModel(backupRepository = backupRepository) }
        }
    }
}
