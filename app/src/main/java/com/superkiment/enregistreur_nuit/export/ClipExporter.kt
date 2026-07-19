package com.kiment.nightrecorder.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.kiment.nightrecorder.data.db.ClipEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Sortie d'un clip hors de l'app : share sheet (FileProvider) ou copie dans
 * Downloads (MediaStore, API 29+ — en dessous il faudrait WRITE_EXTERNAL_STORAGE,
 * le partage couvre le besoin).
 */
object ClipExporter {

    private const val MIME = "audio/mp4"

    /** Downloads via MediaStore sans permission : API 29+. */
    val canSaveToDownloads: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Nom lisible et triable : night-clip_2026-07-16_03-24-05.m4a */
    fun exportFileName(startEpochMs: Long): String {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US)
            .format(Date(startEpochMs))
        return "night-clip_$stamp.m4a"
    }

    /** Ajoute " (n)" avant l'extension jusqu'à trouver un nom libre. */
    fun uniqueName(base: String, taken: (String) -> Boolean): String {
        if (!taken(base)) return base
        val dot = base.lastIndexOf('.')
        val stem = if (dot >= 0) base.substring(0, dot) else base
        val ext = if (dot >= 0) base.substring(dot) else ""
        var n = 1
        while (true) {
            val candidate = "$stem ($n)$ext"
            if (!taken(candidate)) return candidate
            n++
        }
    }

    /**
     * Intent de partage (chooser). Copie le clip dans le cache sous un nom
     * lisible : c'est ce nom que verra le destinataire.
     */
    fun shareIntent(context: Context, clip: ClipEntity): Intent? {
        val source = clip.filePath?.let(::File)?.takeIf { it.exists() } ?: return null
        val shareDir = File(context.cacheDir, "share").apply { mkdirs() }
        val name = uniqueName(exportFileName(clip.startEpochMs)) {
            File(shareDir, it).exists()
        }
        val copy = File(shareDir, name)
        source.copyTo(copy, overwrite = true)
        val uri = FileProvider.getUriForFile(
            context, "${context.packageName}.fileprovider", copy,
        )
        val send = Intent(Intent.ACTION_SEND).apply {
            type = MIME
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, null)
    }

    /**
     * Copie le clip dans Downloads. @return nom du fichier créé, ou null en cas
     * d'échec (EC-5 : rien de partiel — MediaStore supprime l'entrée en erreur).
     */
    fun saveToDownloads(context: Context, clip: ClipEntity): String? {
        if (!canSaveToDownloads) return null
        val source = clip.filePath?.let(::File)?.takeIf { it.exists() } ?: return null
        val name = exportFileName(clip.startEpochMs)
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: return null
        return try {
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { it.copyTo(out) }
            } ?: throw IllegalStateException("no output stream")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            name
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }
}
