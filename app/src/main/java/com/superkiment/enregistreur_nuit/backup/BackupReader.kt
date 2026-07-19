package com.kiment.nightrecorder.backup

import android.content.Context
import androidx.room.withTransaction
import com.kiment.nightrecorder.data.SettingsRepository
import com.kiment.nightrecorder.data.db.AppDatabase
import com.kiment.nightrecorder.data.db.ClipEntity
import com.kiment.nightrecorder.data.db.NoiseSampleEntity
import com.kiment.nightrecorder.data.db.SessionEntity
import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Restauration d'une sauvegarde : REMPLACE toutes les données locales.
 * Atomique (EC-5) : validation complète du zip en staging avant la moindre
 * écriture ; la transaction Room échoue → base et fichiers locaux intacts.
 */
class BackupReader(private val context: Context) {

    sealed interface Result {
        data object Success : Result

        /** Zip illisible, incomplet ou tronqué. */
        data object Corrupted : Result

        /** Manifest d'une version plus récente que l'app. */
        data object TooRecent : Result
    }

    private val db = AppDatabase.get(context)
    private val clipsDir = File(context.filesDir, "clips").apply { mkdirs() }

    suspend fun restore(input: InputStream): Result {
        val staging = File(context.cacheDir, "restore-staging").apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            // 1. Lecture + validation complète en staging, aucune écriture app.
            var manifest: BackupManifest? = null
            var data: BackupData? = null
            val stagedAudio = mutableMapOf<Long, File>()
            try {
                ZipInputStream(input.buffered()).use { zip ->
                    var entry = zip.nextEntry
                    while (entry != null) {
                        when {
                            entry.name == BackupFormat.MANIFEST_ENTRY -> {
                                val parsed = BackupFormat.json.decodeFromString<BackupManifest>(
                                    zip.readBytes().decodeToString(),
                                )
                                manifest = parsed
                                // Refus au plus tôt : pas la peine d'extraire l'audio.
                                if (!BackupFormat.isRestorable(parsed)) return Result.TooRecent
                            }
                            entry.name == BackupFormat.DATA_ENTRY -> {
                                data = BackupFormat.json.decodeFromString<BackupData>(
                                    zip.readBytes().decodeToString(),
                                )
                            }
                            else -> {
                                val clipId = BackupFormat.clipIdOfAudioEntry(entry.name)
                                if (clipId != null) {
                                    val file = File(staging, "$clipId.m4a")
                                    file.outputStream().use { zip.copyTo(it) }
                                    stagedAudio[clipId] = file
                                }
                            }
                        }
                        zip.closeEntry()
                        entry = zip.nextEntry
                    }
                }
            } catch (e: Exception) {
                return Result.Corrupted
            }
            val m = manifest ?: return Result.Corrupted
            val d = data ?: return Result.Corrupted
            if (!BackupFormat.isRestorable(m)) return Result.TooRecent

            // 2. Fichiers audio : copie en place sous des noms dédiés, la base
            //    ne les référence qu'après la transaction réussie.
            val previousFiles = clipsDir.listFiles().orEmpty().toList()
            val restoredFiles = mutableListOf<File>()
            val pathByClipId = mutableMapOf<Long, String>()
            for ((clipId, staged) in stagedAudio) {
                val target = File(clipsDir, "restored_${m.createdEpochMs}_$clipId.m4a")
                staged.copyTo(target, overwrite = true)
                restoredFiles.add(target)
                pathByClipId[clipId] = target.absolutePath
            }

            // 3. Remplacement atomique de la base.
            try {
                db.withTransaction {
                    db.sessionDao().deleteAll() // CASCADE : clips + agrégats
                    for (s in d.sessions) {
                        db.sessionDao().insert(
                            SessionEntity(s.id, s.startEpochMs, s.endEpochMs),
                        )
                    }
                    for (c in d.clips) {
                        db.clipDao().insert(
                            ClipEntity(
                                id = c.id,
                                sessionId = c.sessionId,
                                startEpochMs = c.startEpochMs,
                                durationMs = c.durationMs,
                                filePath = pathByClipId[c.id],
                                peakDb = c.peakDb,
                                favorite = c.favorite,
                                incident = c.incident,
                                incidentMessage = c.incidentMessage,
                                category = c.category,
                            ),
                        )
                    }
                    for (n in d.noiseSamples) {
                        db.noiseSampleDao().insert(
                            NoiseSampleEntity(
                                sessionId = n.sessionId,
                                minuteEpochMs = n.minuteEpochMs,
                                avgDb = n.avgDb,
                                maxDb = n.maxDb,
                            ),
                        )
                    }
                }
            } catch (e: Exception) {
                restoredFiles.forEach { it.delete() }
                return Result.Corrupted
            }

            // 4. Succès : l'audio de l'ancienne base ne sert plus à rien.
            previousFiles.forEach { it.delete() }

            val settings = SettingsRepository(context)
            settings.setAutoStop(d.settings.autoStopHour, d.settings.autoStopMinute)
            settings.setRetentionDays(d.settings.retentionDays)
            settings.setMarginDb(d.settings.marginDb)
            return Result.Success
        } finally {
            staging.deleteRecursively()
        }
    }
}
