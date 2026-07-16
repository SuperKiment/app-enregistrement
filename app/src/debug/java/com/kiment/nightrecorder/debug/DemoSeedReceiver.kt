package com.kiment.nightrecorder.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kiment.nightrecorder.data.SessionRepository
import com.kiment.nightrecorder.data.db.ClipCategory
import com.kiment.nightrecorder.data.db.ClipEntity
import com.kiment.nightrecorder.data.db.NoiseSampleEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Build debug uniquement : insère ~2 semaines de nuits de démonstration
 * réalistes (catégories comprises) pour les captures d'écran de la fiche Play.
 *
 * adb shell am broadcast -a com.kiment.nightrecorder.SEED_DEMO \
 *   -n com.kiment.nightrecorder/.debug.DemoSeedReceiver
 */
class DemoSeedReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                seed(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }

    private data class Event(
        val minute: Int,
        val seconds: Int,
        val peakDb: Double,
        val category: ClipCategory?,
        val favorite: Boolean = false,
    )

    private suspend fun seed(context: Context) {
        val repository = SessionRepository(context)
        val random = Random(42)

        // 14 nuits, de la plus ancienne (il y a 14 jours) à la veille.
        for (daysAgo in 14 downTo 1) {
            val start = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, -daysAgo)
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, random.nextInt(0, 45))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val durationMinutes = random.nextInt(7 * 60, 8 * 60 + 40)

            // La veille = la nuit vedette du rapport ; ailleurs, nuits variées.
            val events = if (daysAgo == 1) {
                listOf(
                    Event(95, 32, -18.0, ClipCategory.SNORING),
                    Event(120, 12, -30.0, ClipCategory.BREATH),
                    Event(183, 8, -26.0, ClipCategory.SPEECH),
                    Event(211, 9, -27.0, ClipCategory.MOVEMENT),
                    Event(245, 11, -22.0, ClipCategory.COUGH),
                    Event(280, 66, -12.0, ClipCategory.SNORING, favorite = true),
                    Event(288, 24, -16.0, ClipCategory.SNORING),
                    Event(310, 14, -29.0, ClipCategory.BREATH),
                    Event(358, 14, -23.0, ClipCategory.SPEECH),
                    Event(402, 7, -25.0, ClipCategory.LAUGH),
                    Event(431, 10, -28.0, ClipCategory.MOVEMENT),
                    Event(446, 21, -19.0, ClipCategory.OTHER),
                )
            } else {
                // Le ronflement s'installe sur la seconde semaine : la
                // tendance se voit sur le graphe croisé de l'Historique.
                val snoringBias = if (daysAgo <= 7) 0.45 else 0.2
                List(random.nextInt(3, 10)) {
                    val roll = random.nextDouble()
                    val category = when {
                        roll < snoringBias -> ClipCategory.SNORING
                        roll < snoringBias + 0.2 -> ClipCategory.SPEECH
                        roll < snoringBias + 0.28 -> ClipCategory.COUGH
                        roll < snoringBias + 0.33 -> ClipCategory.LAUGH
                        roll < snoringBias + 0.45 -> ClipCategory.BREATH
                        roll < snoringBias + 0.55 -> ClipCategory.MOVEMENT
                        else -> ClipCategory.OTHER
                    }
                    val seconds = when (category) {
                        ClipCategory.SNORING -> random.nextInt(25, 110)
                        ClipCategory.SPEECH -> random.nextInt(5, 25)
                        ClipCategory.COUGH, ClipCategory.LAUGH -> random.nextInt(5, 15)
                        ClipCategory.BREATH -> random.nextInt(10, 30)
                        ClipCategory.MOVEMENT -> random.nextInt(5, 15)
                        else -> random.nextInt(5, 40)
                    }
                    Event(
                        minute = random.nextInt(30, durationMinutes - 30),
                        seconds = seconds,
                        peakDb = random.nextDouble(-28.0, -11.0),
                        category = category,
                    )
                }.sortedBy { it.minute }
            }

            val sessionId = repository.startSession(start)
            for (event in events) {
                repository.addClip(
                    ClipEntity(
                        sessionId = sessionId,
                        startEpochMs = start + event.minute * 60_000L,
                        durationMs = event.seconds * 1000L,
                        filePath = "/demo/clip_${sessionId}_${event.minute}.m4a",
                        peakDb = event.peakDb,
                        favorite = event.favorite,
                        category = event.category?.key,
                    ),
                )
            }

            val floorDb = -68.0
            for (minute in 0 until durationMinutes) {
                // Respiration lente du bruit de fond + bosses aux événements.
                var avg = floorDb + 1.5 * sin(minute / 47.0) + random.nextDouble(-0.8, 0.8)
                var max = avg + random.nextDouble(2.0, 5.0)
                for (event in events) {
                    val d = (minute - event.minute).toDouble()
                    val bump = exp(-d * d / 8.0)
                    avg += (event.peakDb + 8 - avg) * bump * 0.5
                    if (bump > 0.6) max = maxOf(max, event.peakDb + random.nextDouble(-1.0, 1.0))
                }
                repository.addNoiseSample(
                    NoiseSampleEntity(
                        sessionId = sessionId,
                        minuteEpochMs = start + minute * 60_000L,
                        avgDb = avg,
                        maxDb = max,
                    ),
                )
            }

            repository.closeSession(sessionId, start + durationMinutes * 60_000L)
        }
    }
}
