package com.kiment.nightrecorder.ui.report

import com.kiment.nightrecorder.data.db.ClipEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class ClipFoldingTest {

    private fun clip(
        category: String? = null,
        favorite: Boolean = false,
        incident: Boolean = false,
    ) = ClipEntity(
        sessionId = 1,
        startEpochMs = 0,
        durationMs = 10_000,
        filePath = "/x.m4a",
        peakDb = -20.0,
        favorite = favorite,
        incident = incident,
        category = category,
    )

    @Test
    fun `souffle et mouvement sont replies`() {
        assertEquals(true, isFoldable(clip(category = "breath")))
        assertEquals(true, isFoldable(clip(category = "movement")))
    }

    @Test
    fun `categories interessantes jamais repliees`() {
        for (key in listOf("snoring", "speech", "cough", "laugh", "other")) {
            assertEquals(key, false, isFoldable(clip(category = key)))
        }
    }

    @Test
    fun `non classifie jamais replie`() {
        assertEquals(false, isFoldable(clip(category = null)))
    }

    @Test
    fun `favori et incident jamais replies meme insignifiants`() {
        assertEquals(false, isFoldable(clip(category = "breath", favorite = true)))
        assertEquals(false, isFoldable(clip(category = "movement", incident = true)))
    }
}
