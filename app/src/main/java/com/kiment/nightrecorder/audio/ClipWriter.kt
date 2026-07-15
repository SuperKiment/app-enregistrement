package com.kiment.nightrecorder.audio

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Encode un clip PCM 16 bits mono en AAC dans un conteneur M4A.
 * Usage : [open] → [writePcm]* → [close]. Non réentrant, un clip à la fois.
 */
class ClipWriter(
    private val sampleRate: Int = 16_000,
    private val bitRate: Int = 32_000,
) {
    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var trackIndex = -1
    private var muxerStarted = false
    private var presentationTimeUs = 0L
    private val bufferInfo = MediaCodec.BufferInfo()

    val isOpen: Boolean get() = codec != null

    fun open(outputFile: File) {
        check(codec == null) { "Clip déjà ouvert" }
        val format = MediaFormat.createAudioFormat(
            MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, 1,
        ).apply {
            setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
            setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
            setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 64 * 1024)
        }
        codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
            configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            start()
        }
        muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        trackIndex = -1
        muxerStarted = false
        presentationTimeUs = 0L
    }

    fun writePcm(pcm: ShortArray) {
        val codec = codec ?: return
        val bytes = ByteBuffer.allocate(pcm.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (s in pcm) bytes.putShort(s)
        bytes.flip()

        while (bytes.hasRemaining()) {
            val inIndex = codec.dequeueInputBuffer(10_000)
            if (inIndex >= 0) {
                val inBuf = codec.getInputBuffer(inIndex)!!
                inBuf.clear()
                val chunk = minOf(inBuf.remaining(), bytes.remaining())
                val slice = ByteArray(chunk)
                bytes.get(slice)
                inBuf.put(slice)
                codec.queueInputBuffer(inIndex, 0, chunk, presentationTimeUs, 0)
                // 2 octets par échantillon mono.
                presentationTimeUs += chunk / 2 * 1_000_000L / sampleRate
            }
            drain(endOfStream = false)
        }
    }

    fun close() {
        val codec = codec ?: return
        val inIndex = codec.dequeueInputBuffer(10_000)
        if (inIndex >= 0) {
            codec.queueInputBuffer(
                inIndex, 0, 0, presentationTimeUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM,
            )
        }
        drain(endOfStream = true)
        runCatching { codec.stop() }
        codec.release()
        this.codec = null
        muxer?.let {
            runCatching { if (muxerStarted) it.stop() }
            it.release()
        }
        muxer = null
        muxerStarted = false
    }

    private fun drain(endOfStream: Boolean) {
        val codec = codec ?: return
        val muxer = muxer ?: return
        while (true) {
            val outIndex = codec.dequeueOutputBuffer(bufferInfo, if (endOfStream) 10_000 else 0)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) return
                    return
                }
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    trackIndex = muxer.addTrack(codec.outputFormat)
                    muxer.start()
                    muxerStarted = true
                }
                outIndex >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIndex)!!
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0 &&
                        bufferInfo.size > 0 && muxerStarted
                    ) {
                        muxer.writeSampleData(trackIndex, outBuf, bufferInfo)
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }
}
