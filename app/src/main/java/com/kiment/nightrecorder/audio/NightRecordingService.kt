package com.kiment.nightrecorder.audio

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.kiment.nightrecorder.MainActivity
import com.kiment.nightrecorder.R
import com.kiment.nightrecorder.data.SessionRepository
import com.kiment.nightrecorder.data.SettingsRepository
import com.kiment.nightrecorder.data.db.ClipEntity
import com.kiment.nightrecorder.data.db.NoiseSampleEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.io.File
import java.util.Calendar

/** Prochaine occurrence de hour:minute strictement après [nowEpochMs]. */
internal fun nextAutoStopEpochMs(hour: Int, minute: Int, nowEpochMs: Long): Long =
    Calendar.getInstance().apply {
        timeInMillis = nowEpochMs
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (timeInMillis <= nowEpochMs) add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis

/**
 * Service de premier plan qui tient une session de nuit : capture micro,
 * détection sonore, écriture des clips, agrégats de bruit, arrêt auto.
 */
class NightRecordingService : Service() {

    companion object {
        const val ACTION_START = "com.kiment.nightrecorder.START"
        const val ACTION_STOP = "com.kiment.nightrecorder.STOP"
        private const val CHANNEL_ID = "night_session"
        private const val NOTIF_ID = 1

        /** Session active exposée à l'UI (null = pas de session en cours). */
        val activeSessionId: StateFlow<Long?> get() = _activeSessionId
        private val _activeSessionId = MutableStateFlow<Long?>(null)

        fun start(context: Context) {
            val intent = Intent(context, NightRecordingService::class.java)
                .setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, NightRecordingService::class.java)
                .setAction(ACTION_STOP)
            context.startService(intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private lateinit var repository: SessionRepository
    private lateinit var settingsRepository: SettingsRepository
    private var wakeLock: PowerManager.WakeLock? = null

    private val sampleRate = 16_000
    private var engine: AudioEngine? = null
    private var detector: SoundDetector? = null
    private val preRoll = PreRollBuffer(sampleRate, 5.0)
    private val clipWriter = ClipWriter(sampleRate)
    private lateinit var storageGuard: StorageGuard

    private var sessionId: Long = -1
    private var stopping = false
    private var autoStopJob: Job? = null

    // État du clip en cours (thread audio uniquement).
    private var clipFile: File? = null
    private var clipStartEpochMs = 0L
    private var clipPeakDb = SoundDetector.SILENCE_DB
    private var storageIncidentReported = false

    // Agrégat de bruit par minute (thread audio uniquement).
    private var currentMinuteEpochMs = -1L
    private var minuteSumDb = 0.0
    private var minuteMaxDb = SoundDetector.SILENCE_DB
    private var minuteFrameCount = 0

    override fun onCreate() {
        super.onCreate()
        repository = SessionRepository(this)
        settingsRepository = SettingsRepository(this)
        storageGuard = StorageGuard(repository.clipsDir)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSession()
                return START_NOT_STICKY
            }
            else -> {
                if (_activeSessionId.value == null) startSession()
            }
        }
        return START_STICKY
    }

    private fun startSession() {
        startForegroundWithNotification()

        wakeLock = (getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "nightrecorder:session")
            .apply { acquire(12 * 60 * 60 * 1000L) }

        val settings = runBlocking { settingsRepository.current() }
        sessionId = runBlocking { repository.startSession(System.currentTimeMillis()) }
        _activeSessionId.value = sessionId

        detector = SoundDetector(sampleRate = sampleRate, marginDb = settings.marginDb)
        preRoll.clear()
        storageIncidentReported = false
        scheduleAutoStop(settings.autoStopHour, settings.autoStopMinute)

        engine = AudioEngine(sampleRate).also {
            it.start(object : AudioEngine.Listener {
                override fun onFrame(frame: ShortArray) = handleFrame(frame)
                override fun onError(message: String) {
                    insertIncident(getString(R.string.incident_mic_error, message))
                }
            })
        }
    }

    private fun handleFrame(frame: ShortArray) {
        val result = detector?.processFrame(frame) ?: return
        accumulateNoise(result.levelDb)

        when (result.transition) {
            SoundDetector.Transition.EVENT_START -> {
                if (storageGuard.canWriteClip()) {
                    val now = System.currentTimeMillis()
                    val preRollPcm = preRoll.snapshot()
                    clipStartEpochMs = now - preRollPcm.size * 1000L / sampleRate
                    clipPeakDb = result.levelDb
                    val file = File(repository.clipsDir, "clip_$now.m4a")
                    runCatching {
                        clipWriter.open(file)
                        clipWriter.writePcm(preRollPcm)
                        clipWriter.writePcm(frame)
                        clipFile = file
                    }.onFailure {
                        clipFile = null
                        runCatching { clipWriter.close() }
                        insertIncident(getString(R.string.incident_clip_write_failed, it.message))
                    }
                } else if (!storageIncidentReported) {
                    storageIncidentReported = true
                    insertIncident(getString(R.string.incident_storage_full))
                }
            }
            SoundDetector.Transition.EVENT_ONGOING -> {
                if (clipPeakDb < result.levelDb) clipPeakDb = result.levelDb
                if (clipWriter.isOpen) runCatching { clipWriter.writePcm(frame) }
            }
            SoundDetector.Transition.EVENT_END -> finishClip()
            SoundDetector.Transition.IDLE -> Unit
        }
        preRoll.write(frame)
    }

    private fun finishClip() {
        val file = clipFile
        clipFile = null
        runCatching { clipWriter.close() }
        if (file == null) return
        val startMs = clipStartEpochMs
        val peak = clipPeakDb
        val durationMs = System.currentTimeMillis() - startMs
        scope.launch {
            repository.addClip(
                ClipEntity(
                    sessionId = sessionId,
                    startEpochMs = startMs,
                    durationMs = durationMs,
                    filePath = file.absolutePath,
                    peakDb = peak,
                ),
            )
        }
    }

    private fun accumulateNoise(levelDb: Double) {
        val minute = System.currentTimeMillis() / 60_000 * 60_000
        if (currentMinuteEpochMs == -1L) currentMinuteEpochMs = minute
        if (minute != currentMinuteEpochMs) {
            flushNoiseMinute()
            currentMinuteEpochMs = minute
        }
        minuteSumDb += levelDb
        if (levelDb > minuteMaxDb) minuteMaxDb = levelDb
        minuteFrameCount++
    }

    private fun flushNoiseMinute() {
        if (minuteFrameCount == 0) return
        val sample = NoiseSampleEntity(
            sessionId = sessionId,
            minuteEpochMs = currentMinuteEpochMs,
            avgDb = minuteSumDb / minuteFrameCount,
            maxDb = minuteMaxDb,
        )
        minuteSumDb = 0.0
        minuteMaxDb = SoundDetector.SILENCE_DB
        minuteFrameCount = 0
        scope.launch { repository.addNoiseSample(sample) }
    }

    private fun insertIncident(message: String) {
        val now = System.currentTimeMillis()
        scope.launch {
            repository.addClip(
                ClipEntity(
                    sessionId = sessionId,
                    startEpochMs = now,
                    durationMs = 0,
                    filePath = null,
                    peakDb = SoundDetector.SILENCE_DB,
                    incident = true,
                    incidentMessage = message,
                ),
            )
        }
    }

    private fun stopSession() {
        if (stopping) return
        stopping = true
        engine?.stop()
        engine = null
        if (clipWriter.isOpen) finishClip()
        flushNoiseMinute()
        cancelAutoStop()

        val id = sessionId
        runBlocking { repository.closeSession(id, System.currentTimeMillis()) }
        _activeSessionId.value = null

        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (!stopping && _activeSessionId.value != null) stopSession()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // ---- Arrêt auto ----

    private fun autoStopPendingIntent(): PendingIntent =
        PendingIntent.getBroadcast(
            this, 0,
            Intent(this, StopSessionReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun scheduleAutoStop(hour: Int, minute: Int) {
        val trigger = nextAutoStopEpochMs(hour, minute, System.currentTimeMillis())
        // Chemin nominal : timer en mémoire, précis car le WakeLock partiel garde le CPU.
        autoStopJob = scope.launch {
            delay(trigger - System.currentTimeMillis())
            stop(this@NightRecordingService)
        }
        // Filet si le process est tué : alarme inexacte, aucune permission requise.
        (getSystemService(Context.ALARM_SERVICE) as AlarmManager).setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP, trigger, autoStopPendingIntent(),
        )
    }

    private fun cancelAutoStop() {
        autoStopJob?.cancel()
        autoStopJob = null
        (getSystemService(Context.ALARM_SERVICE) as AlarmManager)
            .cancel(autoStopPendingIntent())
    }

    // ---- Notification ----

    private fun startForegroundWithNotification() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_session),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val contentIntent = PendingIntent.getActivity(
            this, 1,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, NightRecordingService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notif_moon)
            .setContentTitle(getString(R.string.notif_recording_title))
            .setContentText(getString(R.string.notif_recording_text))
            .setContentIntent(contentIntent)
            .addAction(0, getString(R.string.notif_stop_action), stopIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NOTIF_ID, notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
            )
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }
}
