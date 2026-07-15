package com.kiment.nightrecorder.audio

/**
 * Buffer circulaire de PCM 16 bits gardant les [capacitySeconds] dernières secondes.
 * [snapshot] rend les échantillons dans l'ordre chronologique.
 */
class PreRollBuffer(
    sampleRate: Int = 16_000,
    capacitySeconds: Double = 5.0,
) {
    private val capacity = (sampleRate * capacitySeconds).toInt()
    private val buffer = ShortArray(capacity)
    private var writePos = 0
    private var filled = 0

    fun write(frame: ShortArray) {
        for (s in frame) {
            buffer[writePos] = s
            writePos = (writePos + 1) % capacity
            if (filled < capacity) filled++
        }
    }

    fun snapshot(): ShortArray {
        val out = ShortArray(filled)
        val start = if (filled < capacity) 0 else writePos
        for (i in 0 until filled) {
            out[i] = buffer[(start + i) % capacity]
        }
        return out
    }

    fun clear() {
        writePos = 0
        filled = 0
    }
}
