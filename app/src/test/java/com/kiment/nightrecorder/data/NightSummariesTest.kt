package com.kiment.nightrecorder.data

import com.kiment.nightrecorder.data.db.ClipCategory
import com.kiment.nightrecorder.data.db.ClipEntity
import com.kiment.nightrecorder.data.db.SessionEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class NightSummariesTest {

    private fun session(id: Long, start: Long) =
        SessionEntity(id = id, startEpochMs = start, endEpochMs = start + 8 * 3_600_000)

    private fun clip(
        sessionId: Long,
        durationS: Int,
        category: String? = null,
        incident: Boolean = false,
    ) = ClipEntity(
        id = (sessionId * 1000 + durationS),
        sessionId = sessionId,
        startEpochMs = 0,
        durationMs = durationS * 1000L,
        filePath = null,
        peakDb = -20.0,
        incident = incident,
        category = category,
    )

    @Test
    fun `nuits triees de la plus recente a la plus ancienne`() {
        val result = buildNightSummaries(
            listOf(session(1, 1000), session(2, 5000)),
            emptyList(),
        )
        assertEquals(listOf(2L, 1L), result.map { it.sessionId })
    }

    @Test
    fun `compteurs et ventilation par categorie`() {
        val result = buildNightSummaries(
            listOf(session(1, 0)),
            listOf(
                clip(1, 60, "snoring"),
                clip(1, 30, "snoring"),
                clip(1, 20, "speech"),
                clip(1, 10, null),
            ),
        )
        val night = result.single()
        assertEquals(4, night.eventCount)
        assertEquals(120L, night.noisySeconds)
        assertEquals(90L, night.secondsByCategory[ClipCategory.SNORING])
        assertEquals(20L, night.secondsByCategory[ClipCategory.SPEECH])
        assertEquals(10L, night.secondsByCategory[null])
    }

    @Test
    fun `incidents exclus des compteurs`() {
        val result = buildNightSummaries(
            listOf(session(1, 0)),
            listOf(clip(1, 60, "snoring"), clip(1, 5, incident = true)),
        )
        assertEquals(1, result.single().eventCount)
        assertEquals(60L, result.single().noisySeconds)
    }

    @Test
    fun `regroupement historique agrege souffle mouvement autre et non classifie`() {
        val night = buildNightSummaries(
            listOf(session(1, 0)),
            listOf(
                clip(1, 60, "snoring"),
                clip(1, 30, "breath"),
                clip(1, 20, "movement"),
                clip(1, 15, "other"),
                clip(1, 10, null),
                clip(1, 5, "cough"),
            ),
        ).single()
        assertEquals(75L, otherHistorySeconds(night))
        assertEquals(60L, night.secondsByCategory[ClipCategory.SNORING])
        assertEquals(5L, night.secondsByCategory[ClipCategory.COUGH])
        // Les 4 catégories principales du graphe n'incluent ni souffle ni mouvement.
        assertEquals(
            listOf(
                ClipCategory.SNORING, ClipCategory.SPEECH,
                ClipCategory.COUGH, ClipCategory.LAUGH,
            ),
            HISTORY_MAIN_CATEGORIES,
        )
    }

    @Test
    fun `nuit sans clips donne des compteurs a zero`() {
        val night = buildNightSummaries(listOf(session(1, 0)), emptyList()).single()
        assertEquals(0, night.eventCount)
        assertEquals(0L, night.noisySeconds)
        assertEquals(emptyMap<ClipCategory?, Long>(), night.secondsByCategory)
    }
}
