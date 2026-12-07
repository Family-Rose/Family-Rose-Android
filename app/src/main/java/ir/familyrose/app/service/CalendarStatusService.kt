package ir.familyrose.app.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.ui.MainActivity
import ir.familyrose.app.util.PersianDateUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.Calendar

class CalendarStatusService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotificationSync(pendingTasks = -1, unsyncedCount = 0))
        scheduleMidnightRefresh(this)

        serviceScope.launch {
            val app = applicationContext as FamilyRoseApp
            val today = PersianDateUtil.todayIso()
            val pendingTasks = app.db.taskDao().countPendingForDate(today)
            val unsynced = app.db.syncQueueDao().getCountOnce()
            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(NOTIFICATION_ID, buildNotificationSync(pendingTasks, unsynced))
        }
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildNotificationSync(pendingTasks: Int, unsyncedCount: Int): Notification {
        val jalali = PersianDateUtil.todayJalali()
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusLine = buildString {
            if (pendingTasks >= 0) {
                append(
                    if (pendingTasks == 0) "همهٔ کارهای امروز انجام شد"
                    else "${PersianDateUtil.toFaDigits(pendingTasks)} کار باقی‌مانده برای امروز"
                )
            } else {
                append("تقویم و نظم روزانه فعال است")
            }
            if (unsyncedCount > 0) {
                append(" • ${PersianDateUtil.toFaDigits(unsyncedCount)} در صف همگام‌سازی")
            }
        }

        val dayIcon = createDayBadgeIcon(jalali.day)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(dayIcon)
            .setContentTitle(jalali.formattedFull())
            .setContentText(statusLine)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPending)
            .build()
    }

    private fun createDayBadgeIcon(day: Int): IconCompat {
        val size = 96
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.TRANSPARENT
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        val boxPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 6f
        }
        canvas.drawRoundRect(RectF(8f, 10f, size - 8f, size - 10f), 18f, 18f, boxPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 46f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val label = day.toString()
        val yPos = (canvas.height / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(label, canvas.width / 2f, yPos, textPaint)
        return IconCompat.createWithBitmap(bmp)
    }

    companion object {
        const val CHANNEL_ID = "family_rose_persistent_calendar"
        const val NOTIFICATION_ID = 4001

        fun ensureChannel(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "تقویم و نظم همیشه‌بیدار",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "نمایش دائمی تاریخ شمسی و وضعیت کارهای امروز در نوار اعلان"
                    setShowBadge(false)
                }
                manager.createNotificationChannel(ch)
            }
        }

        fun start(context: Context) {
            ensureChannel(context)
            ContextCompat.startForegroundService(
                context,
                Intent(context, CalendarStatusService::class.java)
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, CalendarStatusService::class.java))
        }

        fun refreshIfEnabled(context: Context) {
            val app = context.applicationContext as FamilyRoseApp
            if (app.sessionPrefs.current().persistentNotificationEnabled) {
                runCatching { start(context) }
            }
        }

        fun scheduleMidnightRefresh(context: Context) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val cal = Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 5)
                set(Calendar.MILLISECOND, 0)
            }
            val pi = PendingIntent.getBroadcast(
                context,
                4002,
                Intent(context, MidnightTickReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pi)
        }
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        CalendarStatusService.refreshIfEnabled(context)
    }
}

class MidnightTickReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        CalendarStatusService.refreshIfEnabled(context)
    }
}
