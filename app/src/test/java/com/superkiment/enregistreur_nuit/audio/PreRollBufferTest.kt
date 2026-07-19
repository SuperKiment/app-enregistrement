package com.kiment.nightrecorder.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class PreRollBufferTest {

    @Test
    fun `snapshot vide au depart`() {
        val buf = PreRollBuffer(sampleRate = 10, capacitySeconds = 1.0)
        assertEquals(0, buf.snapshot().size)
    }

    @Test
    fun `snapshot partiel avant remplissage`() {
        val buf = PreRollBuffer(sampleRate = 10, capacitySeconds = 1.0) // capacité 10
        buf.write(shortArrayOf(1, 2, 3))
        assertArrayEquals(shortArrayOf(1, 2, 3), buf.snapshot())
    }

    @Test
    fun `garde uniquement les derniers echantillons apres depassement`() {
        val buf = PreRollBuffer(sampleRate = 10, capacitySeconds = 1.0) // capacité 10
        buf.write(ShortArray(10) { (it + 1).toShort() })   // 1..10
        buf.write(shortArrayOf(11, 12, 13))
        assertArrayEquals(
            shortArrayOf(4, 5, 6, 7, 8, 9, 10, 11, 12, 13),
            buf.snapshot(),
        )
    }

    @Test
    fun `clear vide le buffer`() {
        val buf = PreRollBuffer(sampleRate = 10, capacitySeconds = 1.0)
        buf.write(shortArrayOf(1, 2, 3))
        buf.clear()
        assertEquals(0, buf.snapshot().size)
    }
}
