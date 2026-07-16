package com.kiment.nightrecorder.ui.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kiment.nightrecorder.R
import com.kiment.nightrecorder.data.NightSummary
import com.kiment.nightrecorder.data.db.ClipCategory
import com.kiment.nightrecorder.ui.common.color
import com.kiment.nightrecorder.ui.common.labelRes
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HistoryScreen(
    onOpenReport: (Long) -> Unit,
    onBack: () -> Unit,
    viewModel: HistoryViewModel = viewModel(),
) {
    val summaries by viewModel.summaries.collectAsState()
    val period by viewModel.period.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.history_title)) },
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
        if (summaries.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    stringResource(R.string.history_empty),
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return@Scaffold
        }

        // Chronologique gauche → droite pour les graphes.
        val shown = summaries.take(period).reversed()
        val dayFormat = remember { SimpleDateFormat("d/M", Locale.getDefault()) }
        val xLabels = List(shown.size) { i ->
            if (i == 0 || i == shown.lastIndex) {
                dayFormat.format(Date(shown[i].startEpochMs))
            } else {
                null
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = period == 7,
                        onClick = { viewModel.period.value = 7 },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    ) { Text(stringResource(R.string.history_period_week)) }
                    SegmentedButton(
                        selected = period == 30,
                        onClick = { viewModel.period.value = 30 },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    ) { Text(stringResource(R.string.history_period_month)) }
                }
            }
            item {
                Column {
                    Text(
                        stringResource(R.string.history_chart_events),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val barColor = MaterialTheme.colorScheme.primary
                    StackedBarChart(
                        bars = shown.map {
                            listOf(BarSegment(it.eventCount.toFloat(), barColor))
                        },
                        xLabels = xLabels,
                    )
                }
            }
            item {
                Column {
                    Text(
                        stringResource(R.string.history_chart_minutes_by_category),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val unclassifiedColor = MaterialTheme.colorScheme.outlineVariant
                    StackedBarChart(
                        bars = shown.map { night ->
                            ClipCategory.entries.map { category ->
                                BarSegment(
                                    (night.secondsByCategory[category] ?: 0L) / 60f,
                                    category.color(),
                                )
                            } + BarSegment(
                                (night.secondsByCategory[null] ?: 0L) / 60f,
                                unclassifiedColor,
                            )
                        },
                        xLabels = xLabels,
                    )
                    CategoryLegend()
                }
            }
            items(summaries.take(period), key = { it.sessionId }) { night ->
                NightCard(night, onClick = { onOpenReport(night.sessionId) })
            }
        }
    }
}

@Composable
private fun CategoryLegend() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (category in ClipCategory.entries) {
            LegendItem(category.color(), stringResource(category.labelRes))
        }
        LegendItem(
            MaterialTheme.colorScheme.outlineVariant,
            stringResource(R.string.category_unclassified),
        )
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(modifier = Modifier.size(8.dp), shape = CircleShape, color = color) {}
        Text(
            "  $label",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NightCard(night: NightSummary, onClick: () -> Unit) {
    val dayFormat = remember { SimpleDateFormat("EEEE d MMMM", Locale.getDefault()) }
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                dayFormat.format(Date(night.startEpochMs))
                    .replaceFirstChar { it.uppercase() },
                style = MaterialTheme.typography.titleSmall,
            )
            Text(
                stringResource(
                    R.string.history_night_summary,
                    night.eventCount,
                    night.noisySeconds / 60,
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
