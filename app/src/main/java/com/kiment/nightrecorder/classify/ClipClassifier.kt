package com.kiment.nightrecorder.classify

import android.content.Context
import com.kiment.nightrecorder.data.db.ClipCategory
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Classifie un clip audio en {ronflement, parole, autre} avec YAMNet embarqué
 * dans les assets (100 % on-device : l'app n'a pas d'accès réseau).
 *
 * L'interpréteur TFLite n'est pas thread-safe : les inférences sont
 * sérialisées par un mutex. Instance unique via [get].
 */
class ClipClassifier private constructor(context: Context) {

    private val mutex = Mutex()
    private val interpreter: Interpreter by lazy {
        Interpreter(loadModel(context))
    }

    /** Fenêtre d'entrée du modèle (15 600 échantillons = 0,975 s à 16 kHz). */
    private val windowSize: Int by lazy {
        interpreter.getInputTensor(0).shape().last().takeIf { it > 1 } ?: 15_600
    }
    private val numClasses: Int by lazy {
        interpreter.getOutputTensor(0).shape().last()
    }

    /**
     * @return catégorie du clip ; [ClipCategory.OTHER] si l'audio est
     * illisible ou le modèle peu confiant (EC-3 : jamais d'échec bloquant).
     */
    suspend fun classify(path: String): ClipCategory = mutex.withLock {
        try {
            val pcm = AudioDecoder.decodeToMono16k(path) ?: return@withLock ClipCategory.OTHER
            if (pcm.size < windowSize) return@withLock ClipCategory.OTHER
            val windowScores = ArrayList<FloatArray>()
            var offset = 0
            while (offset + windowSize <= pcm.size && windowScores.size < MAX_WINDOWS) {
                val input = ByteBuffer.allocateDirect(windowSize * 4)
                    .order(ByteOrder.nativeOrder())
                for (i in 0 until windowSize) input.putFloat(pcm[offset + i])
                input.rewind()
                val output = Array(1) { FloatArray(numClasses) }
                interpreter.run(input, output)
                windowScores.add(output[0])
                offset += windowSize
            }
            YamnetMapping.categorize(windowScores)
        } catch (_: Exception) {
            ClipCategory.OTHER
        }
    }

    private fun loadModel(context: Context): ByteBuffer {
        val bytes = context.assets.open(MODEL_ASSET).use { it.readBytes() }
        return ByteBuffer.allocateDirect(bytes.size)
            .order(ByteOrder.nativeOrder())
            .put(bytes)
            .apply { rewind() }
    }

    companion object {
        private const val MODEL_ASSET = "yamnet.tflite"

        /** Borne le travail par clip : 120 fenêtres ≈ 2 min d'audio analysées. */
        private const val MAX_WINDOWS = 120

        @Volatile
        private var instance: ClipClassifier? = null

        fun get(context: Context): ClipClassifier =
            instance ?: synchronized(this) {
                instance ?: ClipClassifier(context.applicationContext)
                    .also { instance = it }
            }
    }
}
