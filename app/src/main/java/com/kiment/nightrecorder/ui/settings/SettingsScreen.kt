package com.kiment.nightrecorder.ui.settings

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kiment.nightrecorder.R
import com.kiment.nightrecorder.data.Settings
import com.kiment.nightrecorder.data.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SettingsRepository(application)

    val settings: StateFlow<Settings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Settings.DEFAULT)

    fun setAutoStop(hour: Int, minute: Int) =
        viewModelScope.launch { repository.setAutoStop(hour, minute) }

    fun setRetentionDays(days: Int) =
        viewModelScope.launch { repository.setRetentionDays(days) }

    fun setMarginDb(margin: Double) =
        viewModelScope.launch { repository.setMarginDb(margin) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(),
) {
    val settings by viewModel.settings.collectAsState()

    Scaffold(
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
