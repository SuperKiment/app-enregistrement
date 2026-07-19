package com.kiment.nightrecorder.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Déclenché par l'alarme d'arrêt auto le matin. */
class StopSessionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        NightRecordingService.stop(context)
    }
}
