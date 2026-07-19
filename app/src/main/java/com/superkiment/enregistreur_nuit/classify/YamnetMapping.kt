package com.kiment.nightrecorder.classify

import com.kiment.nightrecorder.data.db.ClipCategory

/**
 * Réduction des 521 scores YAMNet (AudioSet) vers les catégories de l'app.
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

    /** Toux et assimilés. */
    val COUGH_INDICES = intArrayOf(
        42, // Cough
        43, // Throat clearing
        44, // Sneeze
    )

    /** Rires. */
    val LAUGH_INDICES = intArrayOf(
        13, // Laughter
        14, // Baby laughter
        15, // Giggle
        16, // Snicker
        17, // Belly laugh
        18, // Chuckle, chortle
    )

    /** Respiration audible — catégorie repliée par défaut dans le rapport. */
    val BREATH_INDICES = intArrayOf(
        23, // Sigh
        36, // Breathing
        37, // Wheeze
        39, // Gasp
        40, // Pant
        45, // Sniff
    )

    /** Mouvements du lit / frottements — catégorie repliée par défaut. */
    val MOVEMENT_INDICES = intArrayOf(
        355, // Squeak
        454, // Thump, thud
        480, // Creak
        481, // Rustle
    )

    /**
     * Groupes évalués dans l'ordre : en cas d'égalité parfaite de score,
     * le premier gagne (les catégories « intéressantes » d'abord).
     */
    private val GROUPS: List<Pair<ClipCategory, IntArray>> = listOf(
        ClipCategory.SNORING to SNORING_INDICES,
        ClipCategory.SPEECH to SPEECH_INDICES,
        ClipCategory.COUGH to COUGH_INDICES,
        ClipCategory.LAUGH to LAUGH_INDICES,
        ClipCategory.BREATH to BREATH_INDICES,
        ClipCategory.MOVEMENT to MOVEMENT_INDICES,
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
        var best = ClipCategory.OTHER
        var bestScore = 0f
        for ((category, indices) in GROUPS) {
            val score = meanOfMax(windowScores, indices)
            if (score >= threshold && score > bestScore) {
                best = category
                bestScore = score
            }
        }
        return best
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
