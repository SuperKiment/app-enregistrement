package com.kiment.nightrecorder.ui.home

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kiment.nightrecorder.R
import com.kiment.nightrecorder.data.db.SessionEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun isCharging(context: Context): Boolean {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
    return bm.isCharging
}

private fun hasRecordPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onOpenReport: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = viewModel(),
) {
    val context = LocalContext.current
    val activeSessionId by viewModel.activeSessionId.collectAsState()
    val sessions by viewModel.sessions.collectAsState()

    val disclosureAccepted by viewModel.disclosureAccepted.collectAsState()

    var showChargeWarning by remember { mutableStateOf(false) }
    var showPermissionDenied by remember { mutableStateOf(false) }
    var showDisclosure by remember { mutableStateOf(false) }

    fun startWithChargeCheck() {
        if (isCharging(context)) viewModel.startSession() else showChargeWarning = true
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants[Manifest.permission.RECORD_AUDIO] == true) {
            startWithChargeCheck()
        } else {
            showPermissionDenied = true
        }
    }

    fun requestPermissionsThenStart() {
        if (hasRecordPermission(context)) {
            startWithChargeCheck()
        } else {
            val permissions = buildList {
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
            }
            permissionLauncher.launch(permissions.toTypedArray())
        }
    }

    // Divulgation claire avant tout accès micro (exigence policy Play).
    fun onSleepClick() {
        if (disclosureAccepted) requestPermissionsThenStart() else showDisclosure = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onOpenHistory) {
                        Icon(
                            Icons.Default.Insights,
                            contentDescription = stringResource(R.string.cd_history),
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (activeSessionId != null) {
                Text(
                    stringResource(R.string.home_session_running),
                    style = MaterialTheme.typography.titleMedium,
                )
                Button(onClick = { viewModel.stopSession() }) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Text("  " + stringResource(R.string.home_stop_session))
                }
            } else {
                Button(
                    onClick = ::onSleepClick,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        Icons.Default.Bedtime,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp),
                    )
                    Text(
                        "  " + stringResource(R.string.home_sleep_button),
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            }

            Text(
                stringResource(R.string.home_recorded_nights),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(sessions, key = { it.id }) { session ->
                    SessionCard(session, onClick = { onOpenReport(session.id) })
                }
            }
        }
    }

    if (showDisclosure) {
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            title = { Text(stringResource(R.string.disclosure_title)) },
            text = { Text(stringResource(R.string.disclosure_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showDisclosure = false
                    viewModel.acceptDisclosure()
                    requestPermissionsThenStart()
                }) { Text(stringResource(R.string.disclosure_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosure = false }) {
                    Text(stringResource(R.string.disclosure_refuse))
                }
            },
        )
    }

    if (showChargeWarning) {
        AlertDialog(
            onDismissRequest = { showChargeWarning = false },
            title = { Text(stringResource(R.string.charge_title)) },
            text = { Text(stringResource(R.string.charge_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showChargeWarning = false
                    viewModel.startSession()
                }) { Text(stringResource(R.string.charge_continue)) }
            },
            dismissButton = {
                TextButton(onClick = { showChargeWarning = false }) {
                    Text(stringResource(R.string.charge_cancel))
                }
            },
        )
    }

    if (showPermissionDenied) {
        AlertDialog(
            onDismissRequest = { showPermissionDenied = false },
            title = { Text(stringResource(R.string.mic_required_title)) },
            text = { Text(stringResource(R.string.mic_required_text)) },
            confirmButton = {
                TextButton(onClick = { showPermissionDenied = false }) {
                    Text(stringResource(R.string.ok))
                }
            },
        )
    }
}

@Composable
private fun SessionCard(session: SessionEntity, onClick: () -> Unit) {
    val dayFormat = remember { SimpleDateFormat("EEEE d MMMM", Locale.getDefault()) }
    val hourFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                dayFormat.format(Date(session.startEpochMs))
                    .replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleSmall,
            )
            val end = session.endEpochMs?.let { hourFormat.format(Date(it)) }
                ?: stringResource(R.string.home_session_ongoing)
            Text(
                "${hourFormat.format(Date(session.startEpochMs))} → $end",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
