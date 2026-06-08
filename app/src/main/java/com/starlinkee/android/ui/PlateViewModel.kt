package com.starlinkee.android.ui

import android.nfc.Tag
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.starlinkee.android.data.AssignResult
import com.starlinkee.android.data.PlateRepository
import com.starlinkee.android.data.PlateResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.IOException
import java.util.UUID
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable

sealed class PlateUiState {
    object Idle : PlateUiState()
    object Verifying : PlateUiState()
    data class PlateFound(val plateNumber: String) : PlateUiState()
    data class AlreadyTagged(val plateNumber: String) : PlateUiState()
    object PlateNotFound : PlateUiState()
    object WaitingForNfc : PlateUiState()
    object Assigning : PlateUiState()
    data class Success(val plateNumber: String) : PlateUiState()
    data class Error(val message: String) : PlateUiState()
    // DB write succeeded but chip write failed — retry with same idempotency_key
    data class NfcWriteFailed(val reason: String) : PlateUiState()
}

class PlateViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<PlateUiState>(PlateUiState.Idle)
    val uiState: StateFlow<PlateUiState> = _uiState

    private val _nfcError = MutableStateFlow<String?>(null)
    val nfcError: StateFlow<String?> = _nfcError

    private var currentPlateNumber: String = ""
    private var pendingIdempotencyKey: String? = null
    private var repository: PlateRepository? = null

    fun updateApiKey(apiKey: String) {
        repository = if (apiKey.isNotBlank()) PlateRepository(apiKey) else null
    }

    fun verifyPlate(plateNumber: String) {
        val repo = repository ?: run {
            _uiState.value = PlateUiState.Error("Brak klucza API. Ustaw go w Ustawieniach.")
            return
        }
        if (plateNumber.length != 6) {
            _uiState.value = PlateUiState.Idle
            return
        }
        currentPlateNumber = plateNumber.uppercase()
        _uiState.value = PlateUiState.Verifying

        viewModelScope.launch {
            when (val result = repo.verifyPlate(currentPlateNumber)) {
                is PlateResult.Found -> {
                    _uiState.value = if (result.alreadyTagged)
                        PlateUiState.AlreadyTagged(currentPlateNumber)
                    else
                        PlateUiState.PlateFound(currentPlateNumber)
                }
                PlateResult.NotFound -> _uiState.value = PlateUiState.PlateNotFound
                PlateResult.Unauthorized -> _uiState.value = PlateUiState.Error("Nieprawidłowy klucz API.")
                is PlateResult.Error -> _uiState.value = PlateUiState.Error(result.message)
            }
        }
    }

    fun startNfcScan() {
        pendingIdempotencyKey = UUID.randomUUID().toString()
        _uiState.value = PlateUiState.WaitingForNfc
    }

    fun cancelNfcScan() {
        _uiState.value = PlateUiState.PlateFound(currentPlateNumber)
    }

    fun retryNfcScan() {
        _uiState.value = PlateUiState.WaitingForNfc
    }

    fun onNfcTagReceived(tag: Tag, isOnline: Boolean) {
        if (_uiState.value !is PlateUiState.WaitingForNfc) return

        val repo = repository ?: run {
            _uiState.value = PlateUiState.Error("Brak klucza API.")
            return
        }
        if (!isOnline) {
            _uiState.value = PlateUiState.Error("Brak połączenia z internetem.")
            return
        }

        val nfcUid = bytesToHex(tag.id)
        val idempotencyKey = pendingIdempotencyKey ?: UUID.randomUUID().toString()

        _uiState.value = PlateUiState.Assigning

        viewModelScope.launch {
            when (val result = repo.assignNfc(currentPlateNumber, nfcUid, idempotencyKey)) {
                is AssignResult.Success -> {
                    val writeError = writeNdefUrl(tag, result.nfcUrl)
                    if (writeError == null) {
                        _uiState.value = PlateUiState.Success(currentPlateNumber)
                        pendingIdempotencyKey = null
                    } else {
                        // DB saved OK — idempotency_key kept so retry succeeds without conflict
                        _uiState.value = PlateUiState.NfcWriteFailed(writeError)
                    }
                }
                AssignResult.Conflict -> _uiState.value = PlateUiState.Error("Ten chip NFC jest już przypisany do innej płytki.")
                AssignResult.PlateNotFound -> _uiState.value = PlateUiState.Error("Płytka nie istnieje.")
                AssignResult.Unauthorized -> _uiState.value = PlateUiState.Error("Nieprawidłowy klucz API.")
                is AssignResult.Error -> _uiState.value = PlateUiState.Error(result.message)
            }
        }
    }

    fun reset() {
        _uiState.value = PlateUiState.Idle
        currentPlateNumber = ""
        pendingIdempotencyKey = null
    }

    fun setNfcError(message: String) {
        _nfcError.value = message
    }

    fun clearNfcError() {
        _nfcError.value = null
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString(":") { "%02X".format(it) }

    private fun writeNdefUrl(tag: Tag, url: String): String? {
        return try {
            val ndefRecord = NdefRecord.createUri(url)
            val ndefMessage = NdefMessage(arrayOf(ndefRecord))

            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()
                try {
                    ndef.writeNdefMessage(ndefMessage)
                } finally {
                    ndef.close()
                }
            } else {
                val formatable = NdefFormatable.get(tag)
                    ?: return "Tag nie obsługuje NDEF"
                formatable.connect()
                try {
                    formatable.format(ndefMessage)
                } finally {
                    formatable.close()
                }
            }
            null
        } catch (e: IOException) {
            e.message ?: "IOException"
        } catch (e: Exception) {
            e.message ?: "Unknown error"
        }
    }
}
