package com.kiment.nightrecorder.data

import com.kiment.nightrecorder.data.db.ClipCategory
import com.kiment.nightrecorder.data.db.ClipEntity
import com.kiment.nightrecorder.data.db.SessionEntity

/**
 * Résumé d'une nuit pour l'écran Historique. [secondsByCategory] ventile la
 * durée bruyante par catégorie de son ; clé nulle = clips non classifiés.
 */
data class NightSummary(
    val sessionId: Long,
    val startEpochMs: Long,
    val endEpochMs: Long?,
    val eventCount: Int,
    val noisySeconds: Long,
    val secondsByCategory: Map<ClipCategory?, Long>,
)

/**
 * Catégories tracées individuellement dans le graphe Historique. Les autres
 * (souffle, mouvement, autre, non classifié) sont agrégées en un seul segment
 * « autre » pour garder le graphe lisible (FR-5 2.1).
 */
val HISTORY_MAIN_CATEGORIES = listOf(
    ClipCategory.SNORING,
    ClipCategory.SPEECH,
    ClipCategory.COUGH,
    ClipCategory.LAUGH,
)

/** Secondes agrégées du segment « autre » de l'historique pour une nuit. */
fun otherHistorySeconds(summary: NightSummary): Long =
    summary.secondsByCategory
        .filterKeys { it !in HISTORY_MAIN_CATEGORIES }
        .values.sum()

/**
 * Agrège sessions + clips (hors incidents) en résumés de nuits, de la plus
 * récente à la plus ancienne. Logique pure, testée en JVM.
 */
fun buildNightSummaries(
    sessions: List<SessionEntity>,
    clips: List<ClipEntity>,
): List<NightSummary> {
    val clipsBySession = clips.filter { !it.incident }.groupBy { it.sessionId }
    return sessions
        .sortedByDescending { it.startEpochMs }
        .map { session ->
            val events = clipsBySession[session.id].orEmpty()
            NightSummary(
                sessionId = session.id,
                startEpochMs = session.startEpochMs,
                endEpochMs = session.endEpochMs,
                eventCount = events.size,
                noisySeconds = events.sumOf { it.durationMs } / 1000,
                secondsByCategory = events
                    .groupBy { ClipCategory.fromKey(it.category) }
                    .mapValues { (_, list) -> list.sumOf { it.durationMs } / 1000 },
            )
        }
}
