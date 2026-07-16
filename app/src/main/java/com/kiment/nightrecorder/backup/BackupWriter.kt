package com.kiment.nightrecorder.backup

import android.content.Context
import com.kiment.nightrecorder.data.SettingsRepository
import com.kiment.nightrecorder.data.db.AppDatabase
import kotlinx.serialization.encodeToString
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Export de la sauvegarde : base complète + réglages + audio des favoris,
 * écrits en streaming dans un zip (jamais tout en RAM — NFR-4).
 */
class BackupWriter(private val context: Context) {

    private val db = AppDatabase.get(context)
    private val settingsRepository = SettingsRepository(context)

    /** Taille estimée du zip : fichiers audio des favoris + marge base. */
    suspend fun estimateBytes(): Long {
        val favoritesAudio = db.clipDao().findAll()
            .filter { it.favorite && it.filePath != null }
            .sumOf { File(it.filePath!!).length() }
        val rowCount = db.clipDao().findAll().size + db.noiseSampleDao().findAll().size
        return favoritesAudio + rowCount * 120L // ~120 octets/ligne JSON
    }

    /** Écrit le zip complet dans [output] (déjà ouvert, fermé par l'appelant). */
    suspend fun write(output: OutputStream) {
        val sessions = db.sessionDao().findAll()
        val clips = db.clipDao().findAll()
        val samples = db.noiseSampleDao().findAll()
        val settings = settingsRepository.current()

        // L'audio n'est exporté que pour les favoris dont le fichier existe.
        val audioFiles = clips
            .filter { it.favorite && it.filePath != null }
            .mapNotNull { clip ->
                val file = File(clip.filePath!!)
                if (file.exists()) clip.id to file else null
            }
            .toMap()

        val data = BackupData(
            sessions = sessions.map { BackupSession(it.id, it.startEpochMs, it.endEpochMs) },
            clips = clips.map {
                BackupClip(
                    id = it.id,
                    sessionId = it.sessionId,
                    startEpochMs = it.startEpochMs,
                    durationMs = it.durationMs,
                    peakDb = it.peakDb,
                    favorite = it.favorite,
                    incident = it.incident,
                    incidentMessage = it.incidentMessage,
                    category = it.category,
                    hasAudio = audioFiles.containsKey(it.id),
                )
            },
            noiseSamples = samples.map {
                BackupNoiseSample(it.sessionId, it.minuteEpochMs, it.avgDb, it.maxDb)
            },
            settings = BackupSettings(
                autoStopHour = settings.autoStopHour,
                autoStopMinute = settings.autoStopMinute,
                retentionDays = settings.retentionDays,
                marginDb = settings.marginDb,
            ),
        )
        val manifest = BackupManifest(
            formatVersion = BackupFormat.FORMAT_VERSION,
            dbSchemaVersion = BackupFormat.DB_SCHEMA_VERSION,
            appVersionCode = context.packageManager
                .getPackageInfo(context.packageName, 0).longVersionCode.toInt(),
            createdEpochMs = System.currentTimeMillis(),
        )

        ZipOutputStream(output.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(BackupFormat.MANIFEST_ENTRY))
            zip.write(BackupFormat.json.encodeToString(manifest).toByteArray())
            zip.closeEntry()

            zip.putNextEntry(ZipEntry(BackupFormat.DATA_ENTRY))
            zip.write(BackupFormat.json.encodeToString(data).toByteArray())
            zip.closeEntry()

            for ((clipId, file) in audioFiles) {
                zip.putNextEntry(ZipEntry(BackupFormat.audioEntryName(clipId)))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}
