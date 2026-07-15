package com.kiment.nightrecorder.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.kiment.nightrecorder.data.SessionRepository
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
 * Build debug uniquement : insère une nuit de démonstration réaliste pour les
 * captures d'écran de la fiche Play Store.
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

    private suspend fun seed(context: Context) {
        val repository = SessionRepository(context)
        val start = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 12)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val durationMinutes = 8 * 60 + 18 // 23h12 → 07h30
        val sessionId = repository.startSession(start)

        // offsetMin, durée s, pic dBFS, favori
        data class Event(val minute: Int, val seconds: Int, val peakDb: Double, val favorite: Boolean)
        val events = listOf(
            Event(95, 32, -18.0, false),
            Event(183, 8, -26.0, false),
            Event(280, 66, -12.0, true),
            Event(288, 24, -16.0, false),
            Event(358, 14, -23.0, false),
            Event(446, 21, -19.0, false),
        )

        for (event in events) {
            repository.addClip(
                ClipEntity(
                    sessionId = sessionId,
                    startEpochMs = start + event.minute * 60_000L,
                    durationMs = event.seconds * 1000L,
                    filePath = "/demo/clip_${event.minute}.m4a",
                    peakDb = event.peakDb,
                    favorite = event.favorite,
                ),
            )
        }

        val random = Random(42)
        val floorDb = -68.0
        for (minute in 0 until durationMinutes) {
            // Respiration lente du bruit de fond + bosses gaussiennes aux événements.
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
