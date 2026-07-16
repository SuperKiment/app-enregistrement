package com.kiment.nightrecorder.classify

import com.kiment.nightrecorder.data.db.ClipCategory
import org.junit.Assert.assertEquals
import org.junit.Test

class YamnetMappingTest {

    private fun scores(vararg pairs: Pair<Int, Float>): FloatArray =
        FloatArray(521).also { arr -> pairs.forEach { (i, v) -> arr[i] = v } }

    @Test
    fun `ronflement dominant donne SNORING`() {
        val windows = listOf(scores(38 to 0.7f, 0 to 0.2f))
        assertEquals(ClipCategory.SNORING, YamnetMapping.categorize(windows))
    }

    @Test
    fun `parole dominante donne SPEECH`() {
        val windows = listOf(scores(0 to 0.6f, 38 to 0.1f))
        assertEquals(ClipCategory.SPEECH, YamnetMapping.categorize(windows))
    }

    @Test
    fun `chuchotement compte comme parole`() {
        val windows = listOf(scores(12 to 0.5f))
        assertEquals(ClipCategory.SPEECH, YamnetMapping.categorize(windows))
    }

    @Test
    fun `scores tous sous le seuil donnent OTHER`() {
        val windows = listOf(scores(38 to 0.05f, 0 to 0.04f, 100 to 0.9f))
        assertEquals(ClipCategory.OTHER, YamnetMapping.categorize(windows))
    }

    @Test
    fun `aucune fenetre donne OTHER`() {
        assertEquals(ClipCategory.OTHER, YamnetMapping.categorize(emptyList()))
    }

    @Test
    fun `moyenne sur les fenetres lisse un pic isole`() {
        // Une fenêtre de parole isolée au milieu d'un long ronflement.
        val windows = listOf(
            scores(38 to 0.6f),
            scores(0 to 0.9f),
            scores(38 to 0.7f),
            scores(38 to 0.65f),
        )
        assertEquals(ClipCategory.SNORING, YamnetMapping.categorize(windows))
    }

    @Test
    fun `fromKey retrouve la categorie et tolere l'inconnu`() {
        assertEquals(ClipCategory.SNORING, ClipCategory.fromKey("snoring"))
        assertEquals(null, ClipCategory.fromKey("unknown"))
        assertEquals(null, ClipCategory.fromKey(null))
    }
}
