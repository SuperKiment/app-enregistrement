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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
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
                title = { Text("Enregistreur de nuit") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Réglages")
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
                Text("Session en cours…", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { viewModel.stopSession() }) {
                    Icon(Icons.Default.Stop, contentDescription = null)
                    Text("  Arrêter la session")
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
                    Text("  Je dors", style = MaterialTheme.typography.titleLarge)
                }
            }

            Text(
                "Nuits enregistrées",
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
            title = { Text("Enregistrement pendant le sommeil") },
            text = {
                Text(
                    "Pendant une session de nuit, cette application utilise le microphone " +
                        "pour enregistrer de l'audio, uniquement quand un son dépasse le " +
                        "bruit de fond.\n\n" +
                        "Tout reste sur ton téléphone : aucun enregistrement ni aucune " +
                        "donnée ne quitte l'appareil (l'application n'a pas d'accès " +
                        "Internet). Les clips non favoris sont supprimés automatiquement " +
                        "après quelques jours.",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showDisclosure = false
                    viewModel.acceptDisclosure()
                    requestPermissionsThenStart()
                }) { Text("J'accepte") }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosure = false }) { Text("Refuser") }
            },
        )
    }

    if (showChargeWarning) {
        AlertDialog(
            onDismissRequest = { showChargeWarning = false },
            title = { Text("Téléphone non branché") },
            text = {
                Text(
                    "L'écoute dure toute la nuit : branche le téléphone pour " +
                        "éviter de vider la batterie. Continuer quand même ?",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showChargeWarning = false
                    viewModel.startSession()
                }) { Text("Continuer") }
            },
            dismissButton = {
                TextButton(onClick = { showChargeWarning = false }) { Text("Annuler") }
            },
        )
    }

    if (showPermissionDenied) {
        AlertDialog(
            onDismissRequest = { showPermissionDenied = false },
            title = { Text("Micro requis") },
            text = {
                Text(
                    "Sans accès au micro, impossible d'écouter la nuit. " +
                        "Autorise le micro dans Réglages système → Applications.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showPermissionDenied = false }) { Text("OK") }
            },
        )
    }
}

@Composable
private fun SessionCard(session: SessionEntity, onClick: () -> Unit) {
    val dayFormat = remember { SimpleDateFormat("EEEE d MMMM", Locale.FRENCH) }
    val hourFormat = remember { SimpleDateFormat("HH:mm", Locale.FRENCH) }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                dayFormat.format(Date(session.startEpochMs))
                    .replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleSmall,
            )
            val end = session.endEpochMs?.let { hourFormat.format(Date(it)) } ?: "en cours"
            Text(
                "${hourFormat.format(Date(session.startEpochMs))} → $end",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
