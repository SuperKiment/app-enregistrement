package com.kiment.nightrecorder.data

import android.content.Context
import com.kiment.nightrecorder.data.db.AppDatabase
import com.kiment.nightrecorder.data.db.ClipEntity
import com.kiment.nightrecorder.data.db.NoiseSampleEntity
import com.kiment.nightrecorder.data.db.SessionEntity
import kotlinx.coroutines.flow.Flow
import java.io.File

class SessionRepository(context: Context) {
    private val db = AppDatabase.get(context)
    private val sessionDao = db.sessionDao()
    private val clipDao = db.clipDao()
    private val noiseSampleDao = db.noiseSampleDao()

    val clipsDir: File = File(context.filesDir, "clips").apply { mkdirs() }

    fun observeSessions(): Flow<List<SessionEntity>> = sessionDao.observeAll()
    fun observeAllClips(): Flow<List<ClipEntity>> = clipDao.observeAll()
    fun observeLatestSession(): Flow<SessionEntity?> = sessionDao.observeLatest()
    fun observeSession(id: Long): Flow<SessionEntity?> = sessionDao.observeById(id)
    fun observeClips(sessionId: Long): Flow<List<ClipEntity>> =
        clipDao.observeForSession(sessionId)
    fun observeNoiseSamples(sessionId: Long): Flow<List<NoiseSampleEntity>> =
        noiseSampleDao.observeForSession(sessionId)

    suspend fun startSession(startEpochMs: Long): Long =
        sessionDao.insert(SessionEntity(startEpochMs = startEpochMs))

    suspend fun closeSession(id: Long, endEpochMs: Long) = sessionDao.close(id, endEpochMs)

    /** Session laissée ouverte par un kill du process : à clôturer au redémarrage. */
    suspend fun findOpenSession(): SessionEntity? = sessionDao.findOpen()

    suspend fun addClip(clip: ClipEntity): Long = clipDao.insert(clip)
    suspend fun setFavorite(clipId: Long, favorite: Boolean) =
        clipDao.setFavorite(clipId, favorite)

    suspend fun addNoiseSample(sample: NoiseSampleEntity) = noiseSampleDao.insert(sample)

    /** Clips non-favoris dont l'audio expire avant [beforeEpochMs]. */
    suspend fun expiredClips(beforeEpochMs: Long): List<ClipEntity> =
        clipDao.findExpired(beforeEpochMs)

    /** Supprime fichiers + référence des clips non-favoris plus vieux que [beforeEpochMs]. */
    suspend fun deleteExpiredClips(beforeEpochMs: Long): Int {
        val expired = clipDao.findExpired(beforeEpochMs)
        for (clip in expired) {
            clip.filePath?.let { File(it).delete() }
            clipDao.clearFilePath(clip.id)
        }
        return expired.size
    }
}
