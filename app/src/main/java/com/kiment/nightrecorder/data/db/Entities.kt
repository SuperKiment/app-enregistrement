package com.kiment.nightrecorder.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startEpochMs: Long,
    val endEpochMs: Long? = null,
)

/**
 * Un événement de la timeline. Si [incident] est vrai, pas de fichier audio :
 * c'est un marqueur (stockage plein, erreur micro). [filePath] nul si l'audio
 * a été supprimé par la rétention ou jamais écrit.
 */
@Entity(
    tableName = "clips",
    foreignKeys = [ForeignKey(
        entity = SessionEntity::class,
        parentColumns = ["id"],
        childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("sessionId")],
)
data class ClipEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val startEpochMs: Long,
    val durationMs: Long,
    val filePath: String?,
    val peakDb: Double,
    val favorite: Boolean = false,
    val incident: Boolean = false,
    val incidentMessage: String? = null,
)

/** Agrégat de bruit par minute pour le graphe de nuit. */
@Entity(
    tableName = "noise_samples",
    foreignKeys = [ForeignKey(
        entity = SessionEntity::class,
        parentColumns = ["id"],
        childColumns = ["sessionId"],
        onDelete = ForeignKey.CASCADE,
    )],
    indices = [Index("sessionId")],
)
data class NoiseSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val minuteEpochMs: Long,
    val avgDb: Double,
    val maxDb: Double,
)
