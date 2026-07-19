package com.kiment.nightrecorder.classify

import android.content.Context
import com.kiment.nightrecorder.audio.NightRecordingService
import com.kiment.nightrecorder.data.db.AppDatabase
import com.kiment.nightrecorder.data.db.ClipEntity

/**
 * Orchestration de la classification : lit les clips non classifiés, les passe
 * au [ClipClassifier] et persiste la catégorie (elle survit à la purge de
 * l'audio, comme les stats). Jamais pendant une session d'enregistrement.
 */
class ClassificationRepository(private val context: Context) {

    private val clipDao = AppDatabase.get(context).clipDao()
    private val classifier = ClipClassifier.get(context)

    /** Classifie les clips restants d'une nuit (ouverture du rapport). */
    suspend fun classifySession(sessionId: Long) {
        if (recordingActive()) return
        classify(clipDao.findUnclassifiedForSession(sessionId))
    }

    /**
     * Classifie tout ce qui a encore de l'audio (ouverture de l'Historique,
     * migration one-shot au premier lancement 2.0).
     */
    suspend fun classifyAllPending() {
        if (recordingActive()) return
        classify(clipDao.findUnclassifiedWithAudio())
    }

    /**
     * Filet de rétention : fixe la catégorie des clips sur le point d'être
     * purgés, pour que l'historique croisé reste complet (EC-1).
     */
    suspend fun classifyBeforePurge(clips: List<ClipEntity>) = classify(clips)

    /**
     * 2.1 : les clips classés « autre » par le mapping 3 classes de la 2.0
     * repassent dans le modèle avec les 7 classes, tant que l'audio existe.
     * Retourne false si la passe n'a pas pu tourner (session active) — le
     * flag one-shot ne doit alors pas être posé.
     */
    suspend fun reclassifyOtherClips(): Boolean {
        if (recordingActive()) return false
        for (clip in clipDao.findOtherWithAudio()) {
            val path = clip.filePath ?: continue
            clipDao.setCategory(clip.id, classifier.classify(path).key)
        }
        return true
    }

    private suspend fun classify(clips: List<ClipEntity>) {
        for (clip in clips) {
            val path = clip.filePath ?: continue
            if (clip.category != null) continue
            clipDao.setCategory(clip.id, classifier.classify(path).key)
        }
    }

    private fun recordingActive(): Boolean =
        NightRecordingService.activeSessionId.value != null
}
