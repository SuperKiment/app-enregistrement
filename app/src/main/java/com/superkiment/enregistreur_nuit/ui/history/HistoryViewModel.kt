package com.kiment.nightrecorder.ui.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kiment.nightrecorder.classify.ClassificationRepository
import com.kiment.nightrecorder.data.NightSummary
import com.kiment.nightrecorder.data.SessionRepository
import com.kiment.nightrecorder.data.buildNightSummaries
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SessionRepository(application)

    /** Nombre de nuits affichées : 7 ou 30. */
    val period = MutableStateFlow(7)

    val summaries: StateFlow<List<NightSummary>> = combine(
        repository.observeSessions(),
        repository.observeAllClips(),
        ::buildNightSummaries,
    ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        // FR-4b : l'ouverture de l'Historique rattrape les nuits jamais
        // classifiées (audio encore présent) ; les courbes se complètent.
        viewModelScope.launch(Dispatchers.IO) {
            ClassificationRepository(application).classifyAllPending()
        }
    }
}
