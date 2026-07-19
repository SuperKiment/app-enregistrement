package com.kiment.nightrecorder.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Capture micro PCM 16 bits mono à [sampleRate], délivrée par frames de
 * [frameMillis] ms sur un thread dédié.
 */
class AudioEngine(
    private val sampleRate: Int = 16_000,
    frameMillis: Int = 100,
) {
    interface Listener {
        fun onFrame(frame: ShortArray)
        fun onError(message: String)
    }

    private val frameSize = sampleRate * frameMillis / 1000
    private val running = AtomicBoolean(false)
    private var thread: Thread? = null
    private var audioRecord: AudioRecord? = null

    val isRunning: Boolean get() = running.get()

    @SuppressLint("MissingPermission") // RECORD_AUDIO vérifiée par l'appelant avant démarrage
    fun start(listener: Listener) {
        if (!running.compareAndSet(false, true)) return

        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuf * 2, frameSize * 4 * 2),
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            running.set(false)
            listener.onError("AudioRecord non initialisé (micro indisponible ?)")
            return
        }
        audioRecord = record
        record.startRecording()

        thread = Thread({
            val frame = ShortArray(frameSize)
            while (running.get()) {
                var offset = 0
                while (offset < frameSize && running.get()) {
                    val read = record.read(frame, offset, frameSize - offset)
                    if (read < 0) {
                        running.set(false)
                        listener.onError("Erreur lecture micro (code $read)")
                        return@Thread
                    }
                    offset += read
                }
                if (offset == frameSize) listener.onFrame(frame.copyOf())
            }
        }, "AudioEngine").also { it.start() }
    }

    fun stop() {
        running.set(false)
        thread?.join(2_000)
        thread = null
        audioRecord?.let {
            runCatching { it.stop() }
            it.release()
        }
        audioRecord = null
    }
}
