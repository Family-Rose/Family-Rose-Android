package ir.familyrose.app.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.ui.AdhanActivity
import ir.familyrose.app.util.PrayerSlot

/**
 * Dedicated foreground service so Adhan audio is never silently killed by Android,
 * always shows a prominent Stop button, wakes the screen cleanly, and honors
 * BadSaba-style screen-aware playback (silent notification when screen is ON & unlocked).
 */
class AdhanPlaybackService : Service() {
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        CalendarStatusService.ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            AdhanAudioPlayer.stop()
            releaseWakeLock()
            stopForeground(STOP_FOREGROUND_REMOVE)
            getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
            stopSelf()
            return START_NOT_STICKY
        }

        val slotKey = intent?.getStringExtra("prayer_slot") ?: PrayerSlot.DHUHR.key
        val slot = PrayerSlot.entries.firstOrNull { it.key == slotKey } ?: PrayerSlot.DHUHR
        val forcePlay = intent?.getBooleanExtra("force_play", false) ?: false

        val app = applicationContext as FamilyRoseApp
        val session = app.sessionPrefs.current()

        val pm = getSystemService(PowerManager::class.java)
        val km = getSystemService(KeyguardManager::class.java)
        val screenOnAndUnlocked = (pm?.isInteractive == true) && (km?.isKeyguardLocked == false)

        val shouldPlayAudio = when {
            forcePlay -> true
            session.adhanPlayMode == "silent_notif" -> false
            session.adhanPlayMode == "screen_off_only" -> !screenOnAndUnlocked
            else -> true // "always"
        }

        val adhanIntent = Intent(this, AdhanActivity::class.java).apply {
            this.flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("prayer_slot", slot.key)
            putExtra("is_preview", false)
        }
        val fullScreenPi = PendingIntent.getActivity(
            this, 4602, adhanIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopPi = PendingIntent.getService(
            this, 4601,
            Intent(this, AdhanPlaybackService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val playNowPi = PendingIntent.getService(
            this, 4603,
            Intent(this, AdhanPlaybackService::class.java)
                .putExtra("prayer_slot", slot.key)
                .putExtra("force_play", true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val warmTitle = if (shouldPlayAudio) {
            "اذان ${slot.labelFa} به افق ${session.cityNameFa}"
        } else {
            "وقت نماز ${slot.labelFa} رسیده ✨"
        }
        val warmText = if (shouldPlayAudio) {
            "برای دیدن قبله‌نما، دعا و خاموش کردن اذان لمس کنید"
        } else {
            "چون صفحه‌تون روشن بود اذان پخش نشد — برای پخش یا ثبت لمس کنید"
        }

        val notifBuilder = NotificationCompat.Builder(this, CalendarStatusService.CHANNEL_ADHAN)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(warmTitle)
            .setContentText(warmText)
            .setColor(Color.parseColor("#D88C9A"))
            .setColorized(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(shouldPlayAudio)
            .setAutoCancel(!shouldPlayAudio)
            .setContentIntent(fullScreenPi)

        if (shouldPlayAudio) {
            notifBuilder.addAction(0, "خاموش کردن اذان", stopPi)
            notifBuilder.addAction(0, "صفحه اذان", fullScreenPi)
            if (session.adhanFullScreenEnabled) {
                notifBuilder.setFullScreenIntent(fullScreenPi, true)
            }
        } else {
            notifBuilder.addAction(0, "پخش اذان", playNowPi)
            notifBuilder.addAction(0, "باز کردن صفحه", fullScreenPi)
        }

        startForeground(NOTIF_ID, notifBuilder.build())

        if (shouldPlayAudio) {
            acquireBriefWakeLock(pm)
            AdhanAudioPlayer.playTrack(this, session.trackIdFor(slot), session.adhanRingtoneUri)
            // Fallback direct launch for OEMs (e.g. Xiaomi/Samsung) when permission allows
            if (session.adhanFullScreenEnabled) {
                runCatching { startActivity(adhanIntent) }
            }
            // Auto-release foreground notification once playback completes
            AdhanAudioPlayer.onCompletionCallback = {
                releaseWakeLock()
                runCatching {
                    stopForeground(STOP_FOREGROUND_DETACH)
                    stopSelf()
                }
            }
        } else {
            // Leave gentle notification visible and stop foreground immediately
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun acquireBriefWakeLock(pm: PowerManager?) {
        runCatching {
            releaseWakeLock()
            @Suppress("DEPRECATION")
            wakeLock = pm?.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "FamilyRose:AdhanWake"
            )?.apply {
                setReferenceCounted(false)
                acquire(15_000L)
            }
        }
    }

    private fun releaseWakeLock() {
        runCatching {
            wakeLock?.let { if (it.isHeld) it.release() }
        }
        wakeLock = null
    }

    override fun onDestroy() {
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "ir.familyrose.app.ADHAN_SERVICE_STOP"
        const val NOTIF_ID = 4600

        fun start(context: Context, slotKey: String, forcePlay: Boolean = false) {
            CalendarStatusService.ensureChannels(context)
            val intent = Intent(context, AdhanPlaybackService::class.java)
                .putExtra("prayer_slot", slotKey)
                .putExtra("force_play", forcePlay)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            AdhanAudioPlayer.stop()
            val intent = Intent(context, AdhanPlaybackService::class.java).setAction(ACTION_STOP)
            runCatching { context.startService(intent) }
            context.getSystemService(NotificationManager::class.java).cancel(NOTIF_ID)
        }
    }
}
