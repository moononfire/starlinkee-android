package com.starlinkee.android

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.starlinkee.android.ui.PlateScreen
import com.starlinkee.android.ui.PlateUiState
import com.starlinkee.android.ui.PlateViewModel
import com.starlinkee.android.ui.SettingsScreen

class MainActivity : ComponentActivity() {

    private val viewModel: PlateViewModel by viewModels()
    private var nfcAdapter: NfcAdapter? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        nfcAdapter = NfcAdapter.getDefaultAdapter(this)

        val prefs = getSharedPreferences("starlinkee_prefs", Context.MODE_PRIVATE)
        val savedApiKey = prefs.getString("api_key", "") ?: ""
        viewModel.updateApiKey(savedApiKey)

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    AppContent(
                        viewModel = viewModel,
                        initialApiKey = savedApiKey,
                        onApiKeySave = { newKey ->
                            prefs.edit().putString("api_key", newKey).apply()
                            viewModel.updateApiKey(newKey)
                        }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val uiState = viewModel.uiState.value
        if (uiState is PlateUiState.WaitingForNfc) {
            enableNfcDispatch()
        }
    }

    override fun onPause() {
        super.onPause()
        nfcAdapter?.disableForegroundDispatch(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tag = intent.getParcelableExtra<Tag>(NfcAdapter.EXTRA_TAG) ?: return
        val isOnline = isNetworkAvailable()
        viewModel.onNfcTagReceived(tag, isOnline)
        nfcAdapter?.disableForegroundDispatch(this)
    }

    fun enableNfcDispatch() {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_MUTABLE
        )
        nfcAdapter?.enableForegroundDispatch(this, pendingIntent, null, null)
    }

    fun disableNfcDispatch() {
        nfcAdapter?.disableForegroundDispatch(this)
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppContent(
    viewModel: PlateViewModel,
    initialApiKey: String,
    onApiKeySave: (String) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showSettings by remember { mutableStateOf(false) }
    var currentApiKey by remember { mutableStateOf(initialApiKey) }

    val activity = androidx.compose.ui.platform.LocalContext.current as MainActivity

    // Enable/disable NFC dispatch whenever waiting state changes
    LaunchedEffect(uiState) {
        when (uiState) {
            is PlateUiState.WaitingForNfc -> activity.enableNfcDispatch()
            else -> activity.disableNfcDispatch()
        }
    }

    if (showSettings) {
        SettingsScreen(
            currentApiKey = currentApiKey,
            onSave = { newKey ->
                currentApiKey = newKey
                onApiKeySave(newKey)
            },
            onBack = { showSettings = false }
        )
    } else {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Starlinkee NFC") },
                    actions = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, contentDescription = "Ustawienia")
                        }
                    }
                )
            }
        ) { paddingValues ->
            PlateScreen(
                uiState = uiState,
                onPlateNumberChange = { viewModel.verifyPlate(it) },
                onStartNfcScan = { viewModel.startNfcScan() },
                onCancelNfcScan = { viewModel.cancelNfcScan() },
                onReset = { viewModel.reset() },
                onRetryNfcScan = { viewModel.retryNfcScan() },
                modifier = Modifier.padding(paddingValues)
            )
        }
    }
}
