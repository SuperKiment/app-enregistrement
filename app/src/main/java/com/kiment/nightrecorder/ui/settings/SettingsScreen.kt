package com.kiment.nightrecorder.ui.settings

import android.app.Application
import android.net.Uri
import android.provider.DocumentsContract
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kiment.nightrecorder.R
import com.kiment.nightrecorder.audio.NightRecordingService
import com.kiment.nightrecorder.backup.BackupReader
import com.kiment.nightrecorder.backup.BackupWriter
import com.kiment.nightrecorder.data.Settings
import com.kiment.nightrecorder.data.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SettingsRepository(application)

    val settings: StateFlow<Settings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings.DEFAULT)

    /** Taille estimée du zip de sauvegarde (octets), null tant que non calculée. */
    val backupEstimateBytes = MutableStateFlow<Long?>(null)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            backupEstimateBytes.value = runCatching { BackupWriter(application).estimateBytes() }
                .getOrNull()
        }
    }

    fun setAutoStop(hour: Int, minute: Int) =
        viewModelScope.launch { repository.setAutoStop(hour, minute) }

    fun setRetentionDays(days: Int) =
        viewModelScope.launch { repository.setRetentionDays(days) }

    fun setMarginDb(margin: Double) =
        viewModelScope.launch { repository.setMarginDb(margin) }

    /** Écrit le zip vers [uri] ; échec → rien de partiel (le document est effacé). */
    suspend fun backupTo(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        val context = getApplication<Application>()
        runCatching {
            context.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                BackupWriter(context).write(out)
            } ?: error("openOutputStream null")
        }.onFailure {
            // EC-4 : pas de zip à moitié écrit qui traîne.
            runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
        }.isSuccess
    }

    /** Restaure depuis [uri] ; null = session active (EC-6), sinon résultat lecteur. */
    suspend fun restoreFrom(uri: Uri): BackupReader.Result? = withContext(Dispatchers.IO) {
        if (NightRecordingService.activeSessionId.value != null) return@withContext null
        val context = getApplication<Application>()
        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                BackupReader(context).restore(input)
            } ?: BackupReader.Result.Corrupted
        }.getOrDefault(BackupReader.Result.Corrupted)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val settings by viewModel.settings.collectAsState()
    val estimateBytes by viewModel.backupEstimateBytes.collectAsState()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingRestoreUri by remember { mutableStateOf<Uri?>(null) }

    val backupDone = stringResource(R.string.backup_done)
    val backupFailed = stringResource(R.string.backup_failed)
    val restoreDone = stringResource(R.string.restore_done)
    val restoreCorrupted = stringResource(R.string.restore_corrupted)
    val restoreTooRecent = stringResource(R.string.restore_too_recent)
    val restoreBlocked = stringResource(R.string.restore_blocked_session)

    val createBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                snackbarHostState.showSnackbar(
                    if (viewModel.backupTo(uri)) backupDone else backupFailed,
                )
            }
        }
    }
    val openBackup = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri -> if (uri != null) pendingRestoreUri = uri }

    pendingRestoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingRestoreUri = null },
            title = { Text(stringResource(R.string.restore_confirm_title)) },
            text = { Text(stringResource(R.string.restore_confirm_text)) },
            confirmButton = {
                TextButton(onClick = {
                    pendingRestoreUri = null
                    scope.launch {
                        val message = when (viewModel.restoreFrom(uri)) {
                            BackupReader.Result.Success -> restoreDone
                            BackupReader.Result.Corrupted -> restoreCorrupted
                            BackupReader.Result.TooRecent -> restoreTooRecent
                            null -> restoreBlocked
                        }
                        snackbarHostState.showSnackbar(message)
                    }
                }) { Text(stringResource(R.string.restore_confirm_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreUri = null }) {
                    Text(stringResource(R.string.dialog_cancel))
                }
            },
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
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
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            SettingSlider(
                label = stringResource(R.string.settings_autostop_label),
                valueText = "%02dh%02d".format(settings.autoStopHour, settings.autoStopMinute),
                value = settings.autoStopHour + settings.autoStopMinute / 60f,
                range = 4f..12f,
                steps = 15, // pas de 30 min
                onChange = {
                    val hour = it.toInt()
                    val minute = ((it - hour) * 60).roundToInt()
                    viewModel.setAutoStop(hour, minute)
                },
                description = stringResource(R.string.settings_autostop_desc),
            )
            SettingSlider(
                label = stringResource(R.string.settings_retention_label),
                valueText = stringResource(
                    R.string.settings_retention_value, settings.retentionDays,
                ),
                value = settings.retentionDays.toFloat(),
                range = 1f..30f,
                steps = 28,
                onChange = { viewModel.setRetentionDays(it.roundToInt()) },
                description = stringResource(R.string.settings_retention_desc),
            )
            SettingSlider(
                label = stringResource(R.string.settings_margin_label),
                valueText = "+${settings.marginDb.roundToInt()} dB",
                value = settings.marginDb.toFloat(),
                range = 6f..24f,
                steps = 8,
                onChange = { viewModel.setMarginDb(it.toDouble()) },
                description = stringResource(R.string.settings_margin_desc),
            )
            HorizontalDivider()
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.settings_backup_section),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(
                    stringResource(R.string.settings_backup_desc) +
                        (estimateBytes?.let {
                            "\n" + stringResource(
                                R.string.settings_backup_estimate,
                                Formatter.formatShortFileSize(context, it),
                            )
                        } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Button(onClick = {
                        val date = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                            .format(Date())
                        createBackup.launch("night-recorder-backup_$date.zip")
                    }) { Text(stringResource(R.string.settings_backup_button)) }
                    OutlinedButton(onClick = {
                        openBackup.launch(
                            arrayOf("application/zip", "application/octet-stream"),
                        )
                    }) { Text(stringResource(R.string.settings_restore_button)) }
                }
            }
        }
    }
}

@Composable
private fun SettingSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
    description: String,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text(valueText, style = MaterialTheme.typography.titleLarge)
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
        )
        Text(
            description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
