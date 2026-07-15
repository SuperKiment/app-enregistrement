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
}

@Dao
interface NoiseSampleDao {
    @Insert
    suspend fun insert(sample: NoiseSampleEntity)

    @Query("SELECT * FROM noise_samples WHERE sessionId = :sessionId ORDER BY minuteEpochMs")
    fun observeForSession(sessionId: Long): Flow<List<NoiseSampleEntity>>
}
