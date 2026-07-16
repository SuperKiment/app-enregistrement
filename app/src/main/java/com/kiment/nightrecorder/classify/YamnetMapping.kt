package com.kiment.nightrecorder.classify

import com.kiment.nightrecorder.data.db.ClipCategory

/**
 * Réduction des 521 scores YAMNet (AudioSet) vers les 3 catégories de l'app.
 * Logique pure, testée en JVM ([com.kiment.nightrecorder.classify.YamnetMappingTest]).
 */
object YamnetMapping {

    /** Indices AudioSet assimilés au ronflement. */
    val SNORING_INDICES = intArrayOf(38, 41) // Snoring, Snort

    /** Indices AudioSet assimilés à de la parole (y compris cris nocturnes). */
    val SPEECH_INDICES = intArrayOf(
        0, // Speech
        1, // Child speech
        2, // Conversation
        3, // Narration, monologue
        4, // Babbling
        6, // Shout
        9, // Yell
        11, // Screaming
        12, // Whispering
        65, // Hubbub, speech babble
    )

    /** En dessous de ce score max, on ne tranche pas : catégorie « autre ». */
    const val CONFIDENCE_THRESHOLD = 0.1f

    /**
     * Catégorise un clip à partir des scores de chacune de ses fenêtres
     * d'analyse. Les scores sont moyennés fenêtre par fenêtre avant décision :
     * un ronflement régulier domine ainsi un bruit isolé.
     */
    fun categorize(
        windowScores: List<FloatArray>,
        threshold: Float = CONFIDENCE_THRESHOLD,
    ): ClipCategory {
        if (windowScores.isEmpty()) return ClipCategory.OTHER
        val snoring = meanOfMax(windowScores, SNORING_INDICES)
        val speech = meanOfMax(windowScores, SPEECH_INDICES)
        return when {
            snoring < threshold && speech < threshold -> ClipCategory.OTHER
            snoring >= speech -> ClipCategory.SNORING
            else -> ClipCategory.SPEECH
        }
    }

    /** Moyenne sur les fenêtres du meilleur score parmi [indices]. */
    private fun meanOfMax(windowScores: List<FloatArray>, indices: IntArray): Float {
        var sum = 0f
        for (scores in windowScores) {
            var best = 0f
            for (i in indices) {
                if (i < scores.size && scores[i] > best) best = scores[i]
            }
            sum += best
        }
        return sum / windowScores.size
    }
}
