package com.kiment.nightrecorder.classify

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteOrder

/**
 * Décode un fichier audio (M4A/AAC) en PCM float mono 16 kHz, le format
 * d'entrée de YAMNet. Rééchantillonnage linéaire : suffisant pour de la
 * classification (pas de la lecture).
 */
object AudioDecoder {

    const val TARGET_SAMPLE_RATE = 16_000

    /** Durée max décodée par clip : borne la mémoire (120 s ≈ 7,7 Mo de floats). */
    private const val MAX_SECONDS = 120

    /** @return échantillons mono 16 kHz dans [-1, 1], ou null si le fichier est illisible. */
    fun decodeToMono16k(path: String): FloatArray? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(path)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) {
                    trackIndex = i
                    format = f
                    break
                }
            }
            if (trackIndex < 0 || format == null) return null
            extractor.selectTrack(trackIndex)

            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val out = ArrayList<FloatArray>()
            var totalSamples = 0L
            var sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var inputDone = false
            var outputDone = false
            val info = MediaCodec.BufferInfo()

            while (!outputDone) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val buffer = codec.getInputBuffer(inIndex)!!
                        val size = extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(
                                inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                when {
                    outIndex >= 0 -> {
                        val buffer = codec.getOutputBuffer(outIndex)!!
                        if (info.size > 0) {
                            // PCM 16 bits little-endian → mono float.
                            val shorts = buffer.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val frames = shorts.remaining() / channels
                            val mono = FloatArray(frames)
                            for (f in 0 until frames) {
                                var acc = 0f
                                for (c in 0 until channels) {
                                    acc += shorts.get(f * channels + c) / 32768f
                                }
                                mono[f] = acc / channels
                            }
                            out.add(mono)
                            totalSamples += frames
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                            outputDone = true
                        }
                        if (totalSamples > sampleRate.toLong() * MAX_SECONDS) outputDone = true
                    }
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val f = codec.outputFormat
                        sampleRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                }
            }

            val pcm = concat(out, totalSamples.toInt())
            return if (sampleRate == TARGET_SAMPLE_RATE) pcm else resample(pcm, sampleRate)
        } catch (_: Exception) {
            return null
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            codec?.release()
            extractor.release()
        }
    }

    private fun concat(chunks: List<FloatArray>, total: Int): FloatArray {
        val result = FloatArray(total)
        var offset = 0
        for (chunk in chunks) {
            val n = minOf(chunk.size, total - offset)
            if (n <= 0) break
            System.arraycopy(chunk, 0, result, offset, n)
            offset += n
        }
        return result
    }

    private fun resample(input: FloatArray, fromRate: Int): FloatArray {
        if (input.isEmpty()) return input
        val outSize = (input.size.toLong() * TARGET_SAMPLE_RATE / fromRate).toInt()
        val output = FloatArray(outSize)
        val ratio = fromRate.toDouble() / TARGET_SAMPLE_RATE
        for (i in 0 until outSize) {
            val src = i * ratio
            val i0 = src.toInt().coerceAtMost(input.size - 1)
            val i1 = (i0 + 1).coerceAtMost(input.size - 1)
            val frac = (src - i0).toFloat()
            output[i] = input[i0] * (1 - frac) + input[i1] * frac
        }
        return output
    }
}
