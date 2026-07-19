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
 * Catégorie de son d'un clip, stockée par sa [key] en base.
 * [insignificant] : catégories repliées par défaut dans le rapport (bruits
 * de sommeil sans intérêt : respiration, mouvements du lit).
 */
enum class ClipCategory(val key: String, val insignificant: Boolean = false) {
    SNORING("snoring"),
    SPEECH("speech"),
    COUGH("cough"),
    LAUGH("laugh"),
    BREATH("breath", insignificant = true),
    MOVEMENT("movement", insignificant = true),
    OTHER("other");

    companion object {
        fun fromKey(key: String?): ClipCategory? = entries.firstOrNull { it.key == key }
    }
}

/**
 * Un événement de la timeline. Si [incident] est vrai, pas de fichier audio :
 * c'est un marqueur (stockage plein, erreur micro). [filePath] nul si l'audio
 * a été supprimé par la rétention ou jamais écrit. [category] nul tant que le
 * clip n'a pas été classifié (clés de [ClipCategory]).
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
    val category: String? = null,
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
