package com.kiment.nightrecorder.audio

import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Détecteur d'événements sonores sur flux PCM 16 bits mono.
 *
 * Le plancher de bruit est une moyenne glissante exponentielle (~[floorWindowSeconds])
 * mise à jour uniquement hors événement, pour que les bruits détectés ne remontent
 * pas le plancher. Seuil = plancher + [marginDb]. Un événement se termine après
 * [hangoverSeconds] consécutives sous le seuil (hystérésis).
 */
class SoundDetector(
    private val sampleRate: Int = 16_000,
    private val marginDb: Double = 12.0,
    private val floorWindowSeconds: Double = 300.0,
    private val hangoverSeconds: Double = 3.0,
    private val warmupSeconds: Double = 5.0,
) {
    enum class Transition { IDLE, EVENT_START, EVENT_ONGOING, EVENT_END }

    data class FrameResult(
        val levelDb: Double,
        val floorDb: Double,
        val thresholdDb: Double,
        val transition: Transition,
    )

    companion object {
        const val SILENCE_DB = -96.0
    }

    private var floorDb = SILENCE_DB
    private var warmedUpSeconds = 0.0
    private var inEvent = false
    private var quietSeconds = 0.0

    fun processFrame(frame: ShortArray): FrameResult {
        val frameSeconds = frame.size.toDouble() / sampleRate
        val levelDb = rmsDb(frame)

        if (warmedUpSeconds < warmupSeconds) {
            // Calibration initiale : moyenne rapide du bruit ambiant, pas de détection.
            val n = warmedUpSeconds / frameSeconds
            floorDb = if (n == 0.0) levelDb else (floorDb * n + levelDb) / (n + 1)
            warmedUpSeconds += frameSeconds
            return FrameResult(levelDb, floorDb, floorDb + marginDb, Transition.IDLE)
        }

        val thresholdDb = floorDb + marginDb
        val loud = levelDb > thresholdDb

        if (!inEvent && !loud) {
            // Plancher glissant : EMA dont la constante de temps vaut floorWindowSeconds.
            val alpha = frameSeconds / floorWindowSeconds
            floorDb += alpha * (levelDb - floorDb)
        }

        val transition: Transition
        if (!inEvent) {
            if (loud) {
                inEvent = true
                quietSeconds = 0.0
                transition = Transition.EVENT_START
            } else {
                transition = Transition.IDLE
            }
        } else {
            if (loud) {
                quietSeconds = 0.0
                transition = Transition.EVENT_ONGOING
            } else {
                quietSeconds += frameSeconds
                if (quietSeconds >= hangoverSeconds) {
                    inEvent = false
                    transition = Transition.EVENT_END
                } else {
                    transition = Transition.EVENT_ONGOING
                }
            }
        }
        return FrameResult(levelDb, floorDb, thresholdDb, transition)
    }

    private fun rmsDb(frame: ShortArray): Double {
        if (frame.isEmpty()) return SILENCE_DB
        var sum = 0.0
        for (s in frame) {
            val v = s.toDouble() / Short.MAX_VALUE
            sum += v * v
        }
        val rms = sqrt(sum / frame.size)
        if (rms <= 0.0) return SILENCE_DB
        return (20 * log10(rms)).coerceAtLeast(SILENCE_DB)
    }
}
