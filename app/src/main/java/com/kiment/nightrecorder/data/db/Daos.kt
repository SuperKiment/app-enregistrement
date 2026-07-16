package com.kiment.nightrecorder.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Query("UPDATE sessions SET endEpochMs = :endEpochMs WHERE id = :id")
    suspend fun close(id: Long, endEpochMs: Long)

    @Query("SELECT * FROM sessions ORDER BY startEpochMs DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY startEpochMs DESC LIMIT 1")
    fun observeLatest(): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observeById(id: Long): Flow<SessionEntity?>

    @Query("SELECT * FROM sessions WHERE endEpochMs IS NULL ORDER BY startEpochMs DESC LIMIT 1")
    suspend fun findOpen(): SessionEntity?

    @Query("SELECT * FROM sessions ORDER BY startEpochMs")
    suspend fun findAll(): List<SessionEntity>

    /** Restauration : vide tout (clips et agrégats suivent par CASCADE). */
    @Query("DELETE FROM sessions")
    suspend fun deleteAll()
}

@Dao
interface ClipDao {
    @Insert
    suspend fun insert(clip: ClipEntity): Long

    @Update
    suspend fun update(clip: ClipEntity)

    @Query("SELECT * FROM clips WHERE sessionId = :sessionId ORDER BY startEpochMs")
    fun observeForSession(sessionId: Long): Flow<List<ClipEntity>>

    @Query("UPDATE clips SET favorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query(
        "SELECT * FROM clips WHERE favorite = 0 AND incident = 0 " +
            "AND filePath IS NOT NULL AND startEpochMs < :beforeEpochMs",
    )
    suspend fun findExpired(beforeEpochMs: Long): List<ClipEntity>

    @Query("UPDATE clips SET filePath = NULL WHERE id = :id")
    suspend fun clearFilePath(id: Long)

    @Query("SELECT COUNT(*) FROM clips WHERE sessionId = :sessionId AND incident = 0")
    suspend fun countEvents(sessionId: Long): Int

    @Query("UPDATE clips SET category = :category WHERE id = :id")
    suspend fun setCategory(id: Long, category: String)

    @Query(
        "SELECT * FROM clips WHERE sessionId = :sessionId AND incident = 0 " +
            "AND category IS NULL AND filePath IS NOT NULL",
    )
    suspend fun findUnclassifiedForSession(sessionId: Long): List<ClipEntity>

    @Query(
        "SELECT * FROM clips WHERE incident = 0 AND category IS NULL " +
            "AND filePath IS NOT NULL",
    )
    suspend fun findUnclassifiedWithAudio(): List<ClipEntity>

    @Query(
        "SELECT * FROM clips WHERE incident = 0 AND category = 'other' " +
            "AND filePath IS NOT NULL",
    )
    suspend fun findOtherWithAudio(): List<ClipEntity>

    @Query("SELECT * FROM clips WHERE incident = 0")
    fun observeAll(): Flow<List<ClipEntity>>

    @Query("SELECT * FROM clips ORDER BY id")
    suspend fun findAll(): List<ClipEntity>
}

@Dao
interface NoiseSampleDao {
    @Insert
    suspend fun insert(sample: NoiseSampleEntity)

    @Query("SELECT * FROM noise_samples WHERE sessionId = :sessionId ORDER BY minuteEpochMs")
    fun observeForSession(sessionId: Long): Flow<List<NoiseSampleEntity>>

    @Query("SELECT * FROM noise_samples ORDER BY id")
    suspend fun findAll(): List<NoiseSampleEntity>
}
