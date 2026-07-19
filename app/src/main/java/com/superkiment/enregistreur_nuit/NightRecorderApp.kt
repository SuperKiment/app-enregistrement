package com.kiment.nightrecorder

import android.app.Application
import com.kiment.nightrecorder.audio.NightRecordingService
import com.kiment.nightrecorder.classify.ClassificationRepository
import com.kiment.nightrecorder.cleanup.CleanupWorker
import com.kiment.nightrecorder.data.SessionRepository
import com.kiment.nightrecorder.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NightRecorderApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CleanupWorker.schedule(this)

        // EC-6 : session laissée ouverte par un kill du process → clôture propre.
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            if (NightRecordingService.activeSessionId.value == null) {
                val repository = SessionRepository(this@NightRecorderApp)
                repository.findOpenSession()?.let {
                    repository.closeSession(it.id, System.currentTimeMillis())
                }
                // 2.0 : rattrapage des clips jamais classifiés (migration
                // one-shot incluse) — la requête se vide d'elle-même ensuite.
                val classification = ClassificationRepository(this@NightRecorderApp)
                classification.classifyAllPending()
                // 2.1 : reclassement one-shot des « autre » avec les 7 classes.
                val settings = SettingsRepository(this@NightRecorderApp)
                if (!settings.reclassified21.first() && classification.reclassifyOtherClips()) {
                    settings.setReclassified21()
                }
            }
        }
    }
}
