package com.kiment.nightrecorder.audio

import com.kiment.nightrecorder.audio.SoundDetector.Transition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SoundDetectorTest {

    private val sampleRate = 16_000
    private val frameSize = sampleRate / 10 // 100 ms

    /** Frame sinusoïdale d'amplitude [amplitude] (0..1). */
    private fun tone(amplitude: Double): ShortArray =
        ShortArray(frameSize) { i ->
            (sin(2 * PI * 440 * i / sampleRate) * amplitude * Short.MAX_VALUE).toInt().toShort()
        }

    private fun silence(): ShortArray = tone(0.0001) // bruit de fond très faible

    private fun newDetector() = SoundDetector(
        sampleRate = sampleRate,
        marginDb = 12.0,
        floorWindowSeconds = 300.0,
        hangoverSeconds = 3.0,
        warmupSeconds = 5.0,
        minTriggerSeconds = 0.4,
        triggerGraceSeconds = 0.15,
    )

    private fun warmup(detector: SoundDetector, frame: () -> ShortArray = ::silence) {
        repeat(51) { detector.processFrame(frame()) } // > 5 s de warmup
    }

    /** Son soutenu : 4 frames de 100 ms au-dessus du seuil → EVENT_START sur la 4e. */
    private fun trigger(detector: SoundDetector): SoundDetector.FrameResult {
        repeat(3) {
            val r = detector.processFrame(tone(0.5))
            assertEquals(Transition.IDLE, r.transition)
        }
        return detector.processFrame(tone(0.5))
    }

    @Test
    fun `silence continu ne declenche rien`() {
        val detector = newDetector()
        warmup(detector)
        repeat(600) { // 1 minute
            val r = detector.processFrame(silence())
            assertEquals(Transition.IDLE, r.transition)
        }
    }

    @Test
    fun `pic sonore declenche un evenement puis hysteresis le clot apres 3s`() {
        val detector = newDetector()
        warmup(detector)

        val start = trigger(detector)
        assertEquals(Transition.EVENT_START, start.transition)

        // Retour au calme : l'événement reste ouvert pendant le hangover…
        repeat(29) { // 2.9 s
            val r = detector.processFrame(silence())
            assertEquals(Transition.EVENT_ONGOING, r.transition)
        }
        // …et se clôt à 3 s.
        val end = detector.processFrame(silence())
        assertEquals(Transition.EVENT_END, end.transition)

        val after = detector.processFrame(silence())
        assertEquals(Transition.IDLE, after.transition)
    }

    @Test
    fun `bruit pendant hangover relance le compteur`() {
        val detector = newDetector()
        warmup(detector)

        trigger(detector) // EVENT_START
        repeat(20) { detector.processFrame(silence()) } // 2 s de calme
        detector.processFrame(tone(0.5)) // re-bruit → compteur remis à zéro
        repeat(29) { // encore 2.9 s de calme : toujours ouvert
            val r = detector.processFrame(silence())
            assertEquals(Transition.EVENT_ONGOING, r.transition)
        }
        val end = detector.processFrame(silence())
        assertEquals(Transition.EVENT_END, end.transition)
    }

    @Test
    fun `choc bref sous la duree minimale ne declenche pas`() {
        val detector = newDetector()
        warmup(detector)

        // 300 ms de bruit fort (3 frames) : sous les 400 ms requis.
        repeat(3) {
            val r = detector.processFrame(tone(0.8))
            assertEquals(Transition.IDLE, r.transition)
        }
        repeat(60) {
            val r = detector.processFrame(silence())
            assertEquals(Transition.IDLE, r.transition)
        }
    }

    @Test
    fun `chocs brefs repetes mais espaces ne declenchent pas`() {
        val detector = newDetector()
        warmup(detector)

        repeat(10) {
            repeat(2) { // 200 ms de choc
                assertEquals(Transition.IDLE, detector.processFrame(tone(0.8)).transition)
            }
            repeat(5) { // 500 ms de calme : le cumul est réinitialisé (grace 150 ms dépassée)
                assertEquals(Transition.IDLE, detector.processFrame(silence()).transition)
            }
        }
    }

    @Test
    fun `micro-creux pendant le declenchement est tolere`() {
        val detector = newDetector()
        warmup(detector)

        // 2 frames fortes, 1 creux de 100 ms (< grace 150 ms), 2 frames fortes :
        // le cumul atteint 400 ms → EVENT_START.
        repeat(2) { assertEquals(Transition.IDLE, detector.processFrame(tone(0.5)).transition) }
        assertEquals(Transition.IDLE, detector.processFrame(silence()).transition)
        assertEquals(Transition.IDLE, detector.processFrame(tone(0.5)).transition)
        assertEquals(Transition.EVENT_START, detector.processFrame(tone(0.5)).transition)
    }

    @Test
    fun `plancher glissant suit une montee lente du bruit de fond`() {
        val detector = newDetector()
        // Warmup sur bruit modéré.
        warmup(detector) { tone(0.01) }

        // Montée très progressive du fond sur ~10 minutes : jamais > plancher+12dB.
        var amplitude = 0.01
        var triggered = false
        repeat(6_000) { // 10 min de frames de 100 ms
            amplitude *= 1.0005 // +~26 dB au total, mais lentement
            val r = detector.processFrame(tone(amplitude))
            if (r.transition == Transition.EVENT_START) triggered = true
        }
        assertTrue("Le plancher doit suivre la montée lente sans déclencher", !triggered)

        // Le plancher a effectivement monté.
        val r = detector.processFrame(tone(amplitude))
        assertTrue(r.floorDb > -35.0)
    }

    @Test
    fun `un pic ne remonte pas le plancher`() {
        val detector = newDetector()
        warmup(detector)
        val floorBefore = detector.processFrame(silence()).floorDb

        detector.processFrame(tone(0.8)) // pic fort
        repeat(30) { detector.processFrame(silence()) } // clôture

        val floorAfter = detector.processFrame(silence()).floorDb
        assertTrue(
            "Plancher stable (avant=$floorBefore après=$floorAfter)",
            floorAfter < floorBefore + 1.0,
        )
    }
}
