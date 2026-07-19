package com.kiment.nightrecorder.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AutoStopTimeTest {

    private fun epochOf(hour: Int, minute: Int, dayOffset: Int = 0): Long =
        Calendar.getInstance().apply {
            set(2026, Calendar.JULY, 15 + dayOffset, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun `le soir, l'arret vise le lendemain matin`() {
        val now = epochOf(23, 30)
        assertEquals(epochOf(9, 0, dayOffset = 1), nextAutoStopEpochMs(9, 0, now))
    }

    @Test
    fun `avant l'heure limite le meme jour, l'arret vise aujourd'hui`() {
        val now = epochOf(3, 12)
        assertEquals(epochOf(9, 0), nextAutoStopEpochMs(9, 0, now))
    }

    @Test
    fun `pile a l'heure limite, l'arret vise le lendemain`() {
        val now = epochOf(9, 0)
        assertEquals(epochOf(9, 0, dayOffset = 1), nextAutoStopEpochMs(9, 0, now))
    }

    @Test
    fun `le declencheur est toujours strictement dans le futur`() {
        val now = System.currentTimeMillis()
        for (hour in 4..12) {
            assertTrue(nextAutoStopEpochMs(hour, 30, now) > now)
        }
    }
}
