package com.kiment.nightrecorder.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kiment.nightrecorder.audio.NightRecordingService
import com.kiment.nightrecorder.data.SessionRepository
import com.kiment.nightrecorder.data.SettingsRepository
import com.kiment.nightrecorder.data.db.SessionEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = SessionRepository(application)
    private val settingsRepository = SettingsRepository(application)

    val activeSessionId: StateFlow<Long?> = NightRecordingService.activeSessionId

    val sessions: StateFlow<List<SessionEntity>> = repository.observeSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val disclosureAccepted: StateFlow<Boolean> = settingsRepository.disclosureAccepted
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun acceptDisclosure() {
        viewModelScope.launch { settingsRepository.setDisclosureAccepted() }
    }

    fun startSession() = NightRecordingService.start(getApplication())
    fun stopSession() = NightRecordingService.stop(getApplication())
}
