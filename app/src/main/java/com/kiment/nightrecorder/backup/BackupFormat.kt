package com.kiment.nightrecorder.backup

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Format du zip de sauvegarde (FR-7/FR-8 2.2) :
 * - `manifest.json`  — versions, à valider AVANT toute écriture
 * - `data.json`      — base complète (sessions, clips, agrégats) + réglages
 * - `clips/<id>.m4a` — audio des clips favoris uniquement
 *
 * Sérialisation pure, testée en JVM ([BackupFormatTest]).
 */
object BackupFormat {
    /** Version du format de zip. Un zip d'une version supérieure est refusé. */
    const val FORMAT_VERSION = 1

    /** Version de schéma Room que ce binaire sait restaurer. */
    const val DB_SCHEMA_VERSION = 2

    const val MANIFEST_ENTRY = "manifest.json"
    const val DATA_ENTRY = "data.json"
    private const val AUDIO_PREFIX = "clips/"

    val json = Json { ignoreUnknownKeys = true }

    fun audioEntryName(clipId: Long) = "$AUDIO_PREFIX$clipId.m4a"

    /** Id du clip si [entryName] est une entrée audio, null sinon. */
    fun clipIdOfAudioEntry(entryName: String): Long? {
        if (!entryName.startsWith(AUDIO_PREFIX) || !entryName.endsWith(".m4a")) return null
        return entryName.removePrefix(AUDIO_PREFIX).removeSuffix(".m4a").toLongOrNull()
    }

    /** Le manifest est-il restaurable par ce binaire ? */
    fun isRestorable(manifest: BackupManifest): Boolean =
        manifest.formatVersion in 1..FORMAT_VERSION &&
            manifest.dbSchemaVersion in 1..DB_SCHEMA_VERSION
}

@Serializable
data class BackupManifest(
    val formatVersion: Int,
    val dbSchemaVersion: Int,
    val appVersionCode: Int,
    val createdEpochMs: Long,
)

@Serializable
data class BackupSession(
    val id: Long,
    val startEpochMs: Long,
    val endEpochMs: Long?,
)

@Serializable
data class BackupClip(
    val id: Long,
    val sessionId: Long,
    val startEpochMs: Long,
    val durationMs: Long,
    val peakDb: Double,
    val favorite: Boolean,
    val incident: Boolean,
    val incidentMessage: String?,
    val category: String?,
    /** Vrai si le zip contient l'entrée audio `clips/<id>.m4a`. */
    val hasAudio: Boolean,
)

@Serializable
data class BackupNoiseSample(
    val sessionId: Long,
    val minuteEpochMs: Long,
    val avgDb: Double,
    val maxDb: Double,
)

@Serializable
data class BackupSettings(
    val autoStopHour: Int,
    val autoStopMinute: Int,
    val retentionDays: Int,
    val marginDb: Double,
)

@Serializable
data class BackupData(
    val sessions: List<BackupSession>,
    val clips: List<BackupClip>,
    val noiseSamples: List<BackupNoiseSample>,
    val settings: BackupSettings,
)
