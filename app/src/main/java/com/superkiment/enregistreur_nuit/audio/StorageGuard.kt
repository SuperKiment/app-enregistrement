package com.kiment.nightrecorder.audio

import java.io.File

/**
 * Garde-fou stockage : refuse d'écrire de nouveaux clips sous [minFreeBytes]
 * (EC-1 : la détection/stats continuent, seule la sauvegarde audio s'arrête).
 */
class StorageGuard(
    private val directory: File,
    private val minFreeBytes: Long = 200L * 1024 * 1024,
) {
    fun canWriteClip(): Boolean = directory.usableSpace > minFreeBytes
}
