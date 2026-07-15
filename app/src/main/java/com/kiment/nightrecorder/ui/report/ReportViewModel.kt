package com.kiment.nightrecorder.ui.report

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.kiment.nightrecorder.data.SessionRepository
import com.kiment.nightrecorder.data.db.ClipEntity
import com.kiment.nightrecorder.data.db.NoiseSampleEntity
import com.kiment.nightrecorder.data.db.SessionEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}
