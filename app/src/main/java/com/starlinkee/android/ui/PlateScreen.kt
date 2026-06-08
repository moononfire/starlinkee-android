package com.starlinkee.android.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlateScreen(
    uiState: PlateUiState,
    onPlateNumberChange: (String) -> Unit,
    onStartNfcScan: () -> Unit,
    onCancelNfcScan: () -> Unit,
    onReset: () -> Unit,
    onRetryNfcScan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var plateInput by remember { mutableStateOf("") }

    LaunchedEffect(uiState) {
        if (uiState is PlateUiState.Success || uiState is PlateUiState.Idle) {
            if (uiState is PlateUiState.Idle) plateInput = ""
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Starlinkee",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 32.dp)
        )

        when (uiState) {
            is PlateUiState.Success -> SuccessContent(uiState.plateNumber, onReset)
            is PlateUiState.WaitingForNfc -> WaitingForNfcContent(onCancelNfcScan)
            is PlateUiState.Assigning -> AssigningContent()
            is PlateUiState.NfcWriteFailed -> NfcWriteFailedContent(uiState.reason, onRetryNfcScan)
            else -> {
                OutlinedTextField(
                    value = plateInput,
                    onValueChange = { input ->
                        val upper = input.uppercase().filter { it.isLetterOrDigit() }.take(6)
                        plateInput = upper
                        if (upper.length == 6) onPlateNumberChange(upper)
                        else if (upper.length < 6) onPlateNumberChange(upper)
                    },
                    label = { Text("Numer płytki (6 znaków)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (plateInput.length == 6) onPlateNumberChange(plateInput) }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                StatusIndicator(uiState)

                Spacer(modifier = Modifier.height(24.dp))

                val ctaEnabled = uiState is PlateUiState.PlateFound
                Button(
                    onClick = onStartNfcScan,
                    enabled = ctaEnabled,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Text("Przyłóż chip NFC", fontSize = 16.sp)
                }

                if (uiState is PlateUiState.Error) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = uiState.message,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusIndicator(uiState: PlateUiState) {
    val (text, color) = when (uiState) {
        is PlateUiState.Idle -> "" to Color.Unspecified
        is PlateUiState.Verifying -> "Weryfikowanie..." to Color(0xFF1565C0)
        is PlateUiState.PlateFound -> "Płytka znaleziona" to Color(0xFF2E7D32)
        is PlateUiState.AlreadyTagged -> "Płytka już otagowana (${uiState.plateNumber})" to Color(0xFFF57F17)
        is PlateUiState.PlateNotFound -> "Nie znaleziono płytki" to MaterialTheme.colorScheme.error
        is PlateUiState.Error, is PlateUiState.NfcWriteFailed,
        is PlateUiState.WaitingForNfc, is PlateUiState.Assigning,
        is PlateUiState.Success -> "" to Color.Unspecified
    }
    if (text.isNotEmpty()) {
        Text(text = text, color = color, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun SuccessContent(plateNumber: String, onReset: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "✓", fontSize = 72.sp, color = Color(0xFF2E7D32))
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Chip NFC przypisany!\nPłytka: $plateNumber",
            fontSize = 18.sp,
            textAlign = TextAlign.Center,
            color = Color(0xFF2E7D32)
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
            Text("Taguj następną płytkę")
        }
    }
}

@Composable
private fun WaitingForNfcContent(onCancel: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(modifier = Modifier.size(64.dp))
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Przyłóż telefon do chipa NFC...",
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(32.dp))
        OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
            Text("Anuluj")
        }
    }
}

@Composable
private fun AssigningContent() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(modifier = Modifier.size(64.dp))
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Zapisywanie w bazie i na chipie...",
            fontSize = 16.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NfcWriteFailedContent(reason: String, onRetry: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = "⚠", fontSize = 64.sp, color = Color(0xFFF57F17))
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Baza danych zaktualizowana, ale zapis na chipie nie powiódł się.",
            fontSize = 16.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = reason,
            color = MaterialTheme.colorScheme.error,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) {
            Text("Przyłóż chip ponownie")
        }
    }
}
