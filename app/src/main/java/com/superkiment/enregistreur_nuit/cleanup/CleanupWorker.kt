package com.kiment.nightrecorder.cleanup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.kiment.nightrecorder.classify.ClassificationRepository
import com.kiment.nightrecorder.data.SessionRepository
import com.kiment.nightrecorder.data.SettingsRepository
import java.util.concurrent.TimeUnit

/**
 * Rétention : supprime chaque jour les fichiers audio des clips non-favoris
 * plus vieux que N jours. Les lignes clips et les stats restent en base.
 * Avant la purge, la catégorie de son est figée en base (filet EC-1 2.0) :
 * l'historique croisé reste complet même pour une nuit jamais ouverte.
 */
class CleanupWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val settings = SettingsRepository(applicationContext).current()
        val cutoff = System.currentTimeMillis() -
            settings.retentionDays * 24L * 60 * 60 * 1000
        val repository = SessionRepository(applicationContext)
        ClassificationRepository(applicationContext)
            .classifyBeforePurge(repository.expiredClips(cutoff))
        repository.deleteExpiredClips(cutoff)
        return Result.success()
    }

    companion object {
        fun schedule(context: Context) {
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                "clip-cleanup",
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<CleanupWorker>(1, TimeUnit.DAYS).build(),
            )
        }
    }
}
