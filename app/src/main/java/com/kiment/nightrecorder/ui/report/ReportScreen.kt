package com.kiment.nightrecorder.ui.report

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import android.app.Application
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.kiment.nightrecorder.data.db.ClipEntity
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

    val session by viewModel.session.collectAsState()
    val clips by viewModel.clips.collectAsState()
    val samples by viewModel.noiseSamples.collectAsState()
    val playingClipId by viewModel.playingClipId.collectAsState()

    val dayFormat = remember { SimpleDateFormat("EEEE d MMMM", Locale.FRENCH) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        session?.let {
                            "Nuit du " + dayFormat.format(Date(it.startEpochMs))
                        } ?: "Rapport de nuit",
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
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
                    Text("Bruit max par minute (dB)", style = MaterialTheme.typography.titleSmall)
                    NoiseGraph(samples)
                }
            }
            item {
                Text("Timeline", style = MaterialTheme.typography.titleMedium)
            }
            if (clips.isEmpty()) {
                item {
                    Text(
                        "Nuit calme : aucun événement sonore détecté.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(clips, key = { it.id }) { clip ->
                ClipRow(
                    clip = clip,
                    isPlaying = playingClipId == clip.id,
                    onPlay = { viewModel.togglePlay(clip) },
                    onFavorite = { viewModel.toggleFavorite(clip) },
                )
            }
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
        StatTile("Événements", events.size.toString(), Modifier.weight(1f))
        StatTile("Durée bruyante", "${noisySeconds / 60} min ${noisySeconds % 60} s", Modifier.weight(1f))
        StatTile("Périodes agitées", agitatedPeriods.toString(), Modifier.weight(1f))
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
    onPlay: () -> Unit,
    onFavorite: () -> Unit,
) {
    val hourFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.FRENCH) }
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (clip.incident) {
                Icon(
                    Icons.Default.Warning,
                    contentDescription = "Incident",
                    tint = MaterialTheme.colorScheme.error,
                )
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(
                        hourFormat.format(Date(clip.startEpochMs)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(
                        clip.incidentMessage ?: "Incident",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            } else {
                IconButton(onClick = onPlay, enabled = clip.filePath != null) {
                    Icon(
                        if (isPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Arrêter" else "Écouter",
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        hourFormat.format(Date(clip.startEpochMs)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    val duration = "%d s".format(clip.durationMs / 1000)
                    val detail = if (clip.filePath == null) {
                        "$duration — audio supprimé (rétention)"
                    } else {
                        duration
                    }
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onFavorite) {
                    Icon(
                        if (clip.favorite) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "Favori",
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
