package com.kiment.nightrecorder.ui.report

import android.app.Application
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kiment.nightrecorder.R
import com.kiment.nightrecorder.data.db.ClipCategory
import com.kiment.nightrecorder.data.db.ClipEntity
import com.kiment.nightrecorder.export.ClipExporter
import com.kiment.nightrecorder.ui.common.CategoryBadge
import com.kiment.nightrecorder.ui.common.labelRes
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportScreen(
    sessionId: Long,
    onBack: () -> Unit,
) {
    val viewModel: ReportViewModel = viewModel(
        key = "report-$sessionId",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : androidx.lifecycle.ViewModel> create(
                modelClass: Class<T>,
                extras: CreationExtras,
            ): T {
                val app = extras[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                    as Application
                return ReportViewModel(app, sessionId) as T
            }
        },
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val session by viewModel.session.collectAsState()
    val clips by viewModel.clips.collectAsState()
    val samples by viewModel.noiseSamples.collectAsState()
    val playingClipId by viewModel.playingClipId.collectAsState()
    val classifying by viewModel.classifying.collectAsState()
    val filter by viewModel.filter.collectAsState()

    val dayFormat = remember { SimpleDateFormat("EEEE d MMMM", Locale.getDefault()) }
    val savedMessage = stringResource(R.string.export_saved)
    val failedMessage = stringResource(R.string.export_failed)

    // Incidents toujours visibles ; le filtre ne s'applique qu'aux événements.
    val filteredClips = clips.filter {
        it.incident || filter == null || ClipCategory.fromKey(it.category) == filter
    }
    // Repli des bruits mineurs — désactivé quand un filtre est actif
    // (sélectionner « Souffle » veut dire : montre-les).
    val folding = filter == null
    val visibleClips = if (folding) filteredClips.filterNot(::isFoldable) else filteredClips
    val foldedClips = if (folding) filteredClips.filter(::isFoldable) else emptyList()
    var foldedExpanded by remember(sessionId) { mutableStateOf(false) }
    val anyClassified = clips.any { it.category != null }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        session?.let {
                            stringResource(
                                R.string.report_title_night_of,
                                dayFormat.format(Date(it.startEpochMs)),
                            )
                        } ?: stringResource(R.string.report_title_fallback),
                    )
                },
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { NightStats(clips) }
            item {
                Column {
                    Text(
                        stringResource(R.string.report_noise_graph_title),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    NoiseGraph(samples)
                }
            }
            item {
                Text(
                    stringResource(R.string.report_timeline),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (anyClassified || classifying) {
                item {
                    CategoryFilterRow(
                        selected = filter,
                        onSelect = { viewModel.filter.value = it },
                    )
                }
            }
            if (clips.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.report_quiet_night),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val clipRow: @Composable (ClipEntity) -> Unit = { clip ->
                ClipRow(
                    clip = clip,
                    isPlaying = playingClipId == clip.id,
                    classifying = classifying,
                    onPlay = { viewModel.togglePlay(clip) },
                    onFavorite = { viewModel.toggleFavorite(clip) },
                    onShare = {
                        viewModel.shareIntent(clip)?.let(context::startActivity)
                            ?: scope.launch { snackbarHostState.showSnackbar(failedMessage) }
                    },
                    onSaveToDownloads = {
                        scope.launch {
                            val name = viewModel.saveToDownloads(clip)
                            snackbarHostState.showSnackbar(
                                if (name != null) savedMessage.format(name) else failedMessage,
                            )
                        }
                    },
                )
            }
            items(visibleClips, key = { it.id }) { clip -> clipRow(clip) }
            if (foldedClips.isNotEmpty()) {
                item(key = "folded-header") {
                    FoldedClipsHeader(
                        count = foldedClips.size,
                        expanded = foldedExpanded,
                        onToggle = { foldedExpanded = !foldedExpanded },
                    )
                }
                if (foldedExpanded) {
                    items(foldedClips, key = { it.id }) { clip -> clipRow(clip) }
                }
            }
        }
    }
}

/** Ligne « N clips repliés » — bruits mineurs regroupés, dépliables d'un tap. */
@Composable
private fun FoldedClipsHeader(
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.report_folded_clips, count),
            modifier = Modifier.padding(start = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun CategoryFilterRow(
    selected: ClipCategory?,
    onSelect: (ClipCategory?) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = { Text(stringResource(R.string.filter_all)) },
        )
        for (category in ClipCategory.entries) {
            FilterChip(
                selected = selected == category,
                onClick = { onSelect(if (selected == category) null else category) },
                label = { Text(stringResource(category.labelRes)) },
            )
        }
    }
}

@Composable
private fun NightStats(clips: List<ClipEntity>) {
    val events = clips.filter { !it.incident }
    val noisySeconds = events.sumOf { it.durationMs } / 1000
    // Périodes agitées : groupes d'événements espacés de moins de 10 minutes.
    val agitatedPeriods = events
        .map { it.startEpochMs }
        .sorted()
        .fold(mutableListOf<Long>()) { acc, t ->
            if (acc.isEmpty() || t - acc.last() > 10 * 60_000) acc.add(t) else acc[acc.size - 1] = t
            acc
        }.size

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StatTile(
            stringResource(R.string.report_stat_events),
            events.size.toString(),
            Modifier.weight(1f),
        )
        StatTile(
            stringResource(R.string.report_stat_noisy_duration),
            stringResource(R.string.report_duration_min_s, noisySeconds / 60, noisySeconds % 60),
            Modifier.weight(1f),
        )
        StatTile(
            stringResource(R.string.report_stat_agitated),
            agitatedPeriods.toString(),
            Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(value, style = MaterialTheme.typography.titleLarge)
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ClipRow(
    clip: ClipEntity,
    isPlaying: Boolean,
    classifying: Boolean,
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit,
    onSaveToDownloads: () -> Unit,
) {
    val hourFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (clip.incident) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = stringResource(R.string.cd_incident),
                    tint = MaterialTheme.colorScheme.error,
                )
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        hourFormat.format(Date(clip.startEpochMs)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        clip.incidentMessage ?: stringResource(R.string.incident_fallback),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                IconButton(onClick = onPlay, enabled = clip.filePath != null) {
                    Icon(
                        if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = stringResource(
                            if (isPlaying) R.string.cd_stop else R.string.cd_play,
                        ),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            hourFormat.format(Date(clip.startEpochMs)),
                            style = MaterialTheme.typography.titleSmall,
                        )
                        CategoryBadge(
                            category = ClipCategory.fromKey(clip.category),
                            pending = classifying && clip.filePath != null,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                    val duration =
                        stringResource(R.string.report_duration_s, clip.durationMs / 1000)
                    val detail = if (clip.filePath == null) {
                        stringResource(R.string.report_detail_deleted, duration)
                    } else {
                        duration
                    }
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (clip.filePath != null) {
                    IconButton(onClick = onShare) {
                        Icon(
                            Icons.Default.Share,
                            contentDescription = stringResource(R.string.export_share),
                        )
                    }
                    if (ClipExporter.canSaveToDownloads) {
                        IconButton(onClick = onSaveToDownloads) {
                            Icon(
                                Icons.Default.Download,
                                contentDescription =
                                    stringResource(R.string.export_save_downloads),
                            )
                        }
                    }
                }
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (clip.favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (clip.favorite) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}
