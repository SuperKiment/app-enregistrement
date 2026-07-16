package com.kiment.nightrecorder.ui.report

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.kiment.nightrecorder.classify.ClassificationRepository
import com.kiment.nightrecorder.data.SessionRepository
import com.kiment.nightrecorder.data.db.ClipCategory
import com.kiment.nightrecorder.data.db.ClipEntity
import com.kiment.nightrecorder.data.db.NoiseSampleEntity
import com.kiment.nightrecorder.data.db.SessionEntity
import com.kiment.nightrecorder.export.ClipExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ReportViewModel(
    application: Application,
    private val sessionId: Long,
) : AndroidViewModel(application) {

    private val repository = SessionRepository(application)

    val session: StateFlow<SessionEntity?> = repository.observeSession(sessionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val clips: StateFlow<List<ClipEntity>> = repository.observeClips(sessionId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val noiseSamples: StateFlow<List<NoiseSampleEntity>> =
        repository.observeNoiseSamples(sessionId)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _playingClipId = MutableStateFlow<Long?>(null)
    val playingClipId: StateFlow<Long?> = _playingClipId

    /** Classification des clips restants en cours (badges en attente). */
    private val _classifying = MutableStateFlow(true)
    val classifying: StateFlow<Boolean> = _classifying

    /** Filtre timeline : null = toutes les catégories. */
    val filter = MutableStateFlow<ClipCategory?>(null)

    init {
        // FR-4a : les clips de la nuit encore non classifiés le sont à
        // l'ouverture ; les badges se remplissent au fil des updates Room.
        viewModelScope.launch(Dispatchers.IO) {
            try {
                ClassificationRepository(application).classifySession(sessionId)
            } finally {
                _classifying.value = false
            }
        }
    }

    private val player: ExoPlayer = ExoPlayer.Builder(application).build().apply {
        addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) _playingClipId.value = null
            }
        })
    }

    fun togglePlay(clip: ClipEntity) {
        val path = clip.filePath ?: return
        if (_playingClipId.value == clip.id) {
            player.stop()
            _playingClipId.value = null
        } else {
            player.setMediaItem(MediaItem.fromUri("file://$path"))
            player.prepare()
            player.play()
            _playingClipId.value = clip.id
        }
    }

    fun toggleFavorite(clip: ClipEntity) {
        viewModelScope.launch { repository.setFavorite(clip.id, !clip.favorite) }
    }

    fun shareIntent(clip: ClipEntity): Intent? =
        ClipExporter.shareIntent(getApplication(), clip)

    /** @return nom du fichier créé dans Downloads, null si échec. */
    suspend fun saveToDownloads(clip: ClipEntity): String? =
        withContext(Dispatchers.IO) {
            ClipExporter.saveToDownloads(getApplication(), clip)
        }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
