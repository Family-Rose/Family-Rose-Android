package ir.familyrose.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.ui.MainActivity
import ir.familyrose.app.util.AudioCatalog
import ir.familyrose.app.util.PersianDateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class StudyTimerState(
    val isRunning: Boolean = false,
    val isBreak: Boolean = false,
    val workMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val remainingSec: Int = 25 * 60,
    val totalSec: Int = 25 * 60
)

object StudyAmbientManager {
    private val players = mutableMapOf<String, MediaPlayer>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null

    private val _levels = MutableStateFlow<Map<String, Float>>(emptyMap())
    val levels: StateFlow<Map<String, Float>> = _levels.asStateFlow()

    private val _timer = MutableStateFlow(StudyTimerState())
    val timer: StateFlow<StudyTimerState> = _timer.asStateFlow()

    fun syncDurationsFromPrefs(context: Context) {
        val app = context.applicationContext as FamilyRoseApp
        val s = app.sessionPrefs.current()
        val cur = _timer.value
        if (!cur.isRunning && (cur.workMinutes != s.studyWorkMinutes || cur.breakMinutes != s.studyBreakMinutes)) {
            val sec = (if (cur.isBreak) s.studyBreakMinutes else s.studyWorkMinutes) * 60
            _timer.value = cur.copy(
                workMinutes = s.studyWorkMinutes,
                breakMinutes = s.studyBreakMinutes,
                remainingSec = sec,
                totalSec = sec
            )
        }
    }

    fun setSoundVolume(context: Context, soundId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        val map = _levels.value.toMutableMap()
        if (clamped <= 0.02f) {
            map.remove(soundId)
            players.remove(soundId)?.let { mp ->
                runCatching {
                    if (mp.isPlaying) mp.stop()
                    mp.release()
                }
            }
        } else {
            map[soundId] = clamped
            val existing = players[soundId]
            if (existing != null) {
                runCatching { existing.setVolume(clamped, clamped) }
            } else {
                val def = AudioCatalog.byId(soundId)
                if (def != null) {
                    runCatching {
                        val mp = MediaPlayer.create(context.applicationContext, def.rawRes)
                        if (mp != null) {
                            mp.isLooping = true
                            mp.setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                    .build()
                            )
                            mp.setVolume(clamped, clamped)
                            mp.start()
                            players[soundId] = mp
                        }
                    }
                }
            }
        }
        _levels.value = map
        updateServiceState(context)
    }

    fun applyMix(context: Context, mix: Map<String, Float>) {
        val toRemove = _levels.value.keys - mix.keys
        toRemove.forEach { setSoundVolume(context, it, 0f) }
        mix.forEach { (id, vol) -> setSoundVolume(context, id, vol) }
    }

    fun stopAllSounds(context: Context) {
        players.values.forEach { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
                mp.release()
            }
        }
        players.clear()
        _levels.value = emptyMap()
        updateServiceState(context)
    }

    fun pauseForAdhan(context: Context) {
        if (players.isNotEmpty()) {
            stopAllSounds(context)
        }
    }

    fun startTimer(context: Context) {
        if (_timer.value.isRunning) return
        val cur = _timer.value
        _timer.value = cur.copy(isRunning = true)
        timerJob?.cancel()
        timerJob = scope.launch {
            while (_timer.value.isRunning && _timer.value.remainingSec > 0) {
                delay(1000L)
                val now = _timer.value
                if (!now.isRunning) break
                val next = (now.remainingSec - 1).coerceAtLeast(0)
                _timer.value = now.copy(remainingSec = next)
                if (next % 15 == 0 || next <= 3) {
                    StudyAmbientService.refreshNotification(context)
                }
                if (next == 0) {
                    onTimerCompleted(context)
                    break
                }
            }
        }
        updateServiceState(context)
    }

    fun pauseTimer(context: Context) {
        timerJob?.cancel()
        timerJob = null
        _timer.value = _timer.value.copy(isRunning = false)
        updateServiceState(context)
    }

    fun resetTimer(context: Context, switchBreak: Boolean? = null) {
        timerJob?.cancel()
        timerJob = null
        val cur = _timer.value
        val nextBreak = switchBreak ?: cur.isBreak
        val sec = (if (nextBreak) cur.breakMinutes else cur.workMinutes) * 60
        _timer.value = cur.copy(
            isRunning = false,
            isBreak = nextBreak,
            remainingSec = sec,
            totalSec = sec
        )
        updateServiceState(context)
    }

    fun setDurations(context: Context, workMin: Int, breakMin: Int) {
        val app = context.applicationContext as FamilyRoseApp
        app.sessionPrefs.setStudyDurations(workMin, breakMin)
        val cur = _timer.value
        val nextTotal = (if (cur.isBreak) breakMin else workMin) * 60
        _timer.value = cur.copy(
            workMinutes = workMin,
            breakMinutes = breakMin,
            remainingSec = if (cur.isRunning) cur.remainingSec else nextTotal,
            totalSec = nextTotal
        )
    }

    private fun onTimerCompleted(context: Context) {
        val cur = _timer.value
        val app = context.applicationContext as FamilyRoseApp
        if (!cur.isBreak) {
            app.sessionPrefs.addStudyMinutesToday(PersianDateUtil.todayIso(), cur.workMinutes)
        }
        playChime(context)
        val nextBreak = !cur.isBreak
        val nextSec = (if (nextBreak) cur.breakMinutes else cur.workMinutes) * 60
        _timer.value = cur.copy(
            isRunning = false,
            isBreak = nextBreak,
            remainingSec = nextSec,
            totalSec = nextSec
        )
        updateServiceState(context)
    }

    private fun playChime(context: Context) {
        runCatching {
            val mp = MediaPlayer.create(context.applicationContext, AudioCatalog.studyBellRes) ?: return
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setOnCompletionListener { runCatching { it.release() } }
            mp.start()
        }
    }

    private fun updateServiceState(context: Context) {
        val active = _levels.value.isNotEmpty() || _timer.value.isRunning
        if (active) {
            StudyAmbientService.start(context)
        } else {
            StudyAmbientService.stop(context)
        }
    }
}

class StudyAmbientService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALL) {
            StudyAmbientManager.pauseTimer(this)
            StudyAmbientManager.stopAllSounds(this)
            stopSelf()
            return START_NOT_STICKY
        }
        startForeground(NOTIF_ID, buildNotification(this))
        return START_STICKY
    }

    companion object {
        private const val CHANNEL_ID = "family_rose_study_ambient"
        private const val NOTIF_ID = 4088
        const val ACTION_STOP_ALL = "ir.familyrose.app.STUDY_STOP_ALL"

        fun ensureChannel(context: Context) {
            val nm = context.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ID,
                        "حالت مطالعه و صدای محیطی",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "پخش صداهای محیطی و تایمر تمرکز در پس‌زمینه"
                        setShowBadge(false)
                    }
                )
            }
        }

        fun start(context: Context) {
            ensureChannel(context)
            ContextCompat.startForegroundService(context, Intent(context, StudyAmbientService::class.java))
        }

        fun refreshNotification(context: Context) {
            val levels = StudyAmbientManager.levels.value
            val timer = StudyAmbientManager.timer.value
            if (levels.isNotEmpty() || timer.isRunning) {
                ensureChannel(context)
                context.getSystemService(NotificationManager::class.java).notify(NOTIF_ID, buildNotification(context))
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, StudyAmbientService::class.java))
        }

        private fun buildNotification(context: Context): Notification {
            val levels = StudyAmbientManager.levels.value
            val timer = StudyAmbientManager.timer.value
            val mins = timer.remainingSec / 60
            val secs = timer.remainingSec % 60
            val timerText = if (timer.isRunning) {
                val mode = if (timer.isBreak) "استراحت" else "تمرکز"
                "$mode: ${PersianDateUtil.toFaDigits("%02d:%02d".format(mins, secs))}"
            } else {
                "حالت مطالعه فعال"
            }
            val soundNames = levels.keys.mapNotNull { AudioCatalog.byId(it)?.titleFa }.take(3)
            val contentText = if (soundNames.isEmpty()) "تایمر مطالعه در حال اجراست" else "صداها: ${soundNames.joinToString(" • ")}"

            val openPi = PendingIntent.getActivity(
                context, 4089,
                Intent(context, MainActivity::class.java).putExtra("open_tab", 3),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val stopPi = PendingIntent.getService(
                context, 4090,
                Intent(context, StudyAmbientService::class.java).setAction(ACTION_STOP_ALL),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_media_play)
                .setContentTitle(timerText)
                .setContentText(contentText)
                .setColor(android.graphics.Color.parseColor("#14B8A6"))
                .setOngoing(true)
                .setSilent(true)
                .setContentIntent(openPi)
                .addAction(0, "توقف همه", stopPi)
                .build()
        }
    }
}
