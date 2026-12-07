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
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.data.local.PersonalEventEntity
import ir.familyrose.app.data.local.SessionPrefs
import ir.familyrose.app.ui.MainActivity
import ir.familyrose.app.util.DailyPrayerTimes
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerSlot
import ir.familyrose.app.util.PrayerTimeCalculator
import ir.familyrose.app.util.TripleDateInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Calendar

object AdhanAudioPlayer {
    @Volatile
    private var player: MediaPlayer? = null

    fun play(context: Context, uriStr: String?) {
        stop()
        val uri: Uri = if (!uriStr.isNullOrBlank()) {
            Uri.parse(uriStr)
        } else {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        } ?: return

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(context.applicationContext, uri)
                isLooping = false
                prepare()
                start()
                setOnCompletionListener {
                    runCatching { it.release() }
                    if (player === it) player = null
                }
            }
            player = mp
        }
    }

    fun stop() {
        runCatching {
            player?.let {
                if (it.isPlaying) it.stop()
                it.release()
            }
        }
        player = null
    }
}

class CalendarStatusService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = applicationContext as FamilyRoseApp
        val session = app.sessionPrefs.current()
        startForeground(
            NOTIFICATION_ID,
            buildPersistentNotification(
                pendingTasks = -1,
                unsyncedCount = 0,
                session = session,
                todayOccasionText = null
            )
        )
        scheduleMidnightRefresh(this)
        scheduleDailyPrayerAlarms(this, session)
        scheduleMorningOccasionAlarm(this)

        serviceScope.launch {
            runCatching { app.repository.refreshWeatherIfNeeded(force = false) }
            val updatedSession = app.sessionPrefs.current()
            val today = PersianDateUtil.todayIso()
            val pendingTasks = app.db.taskDao().countPendingForDate(today)
            val unsynced = app.db.syncQueueDao().getCountOnce()
            val triple = PersianDateUtil.tripleFor(PersianDateUtil.todayLocal(), updatedSession.hijriOffsetDays)
            val events = app.db.personalEventDao().getAllOnce()
            val todayOcc = findTodayOccasionSummary(triple, events)

            val manager = getSystemService(NotificationManager::class.java)
            manager.notify(
                NOTIFICATION_ID,
                buildPersistentNotification(pendingTasks, unsynced, updatedSession, todayOcc)
            )
        }
        return START_STICKY
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun buildPersistentNotification(
        pendingTasks: Int,
        unsyncedCount: Int,
        session: ir.familyrose.app.data.local.UserSession,
        todayOccasionText: String?
    ): Notification {
        val todayLocal = PersianDateUtil.todayLocal()
        val triple = PersianDateUtil.tripleFor(todayLocal, session.hijriOffsetDays)
        val times = PrayerTimeCalculator.calculate(todayLocal, session.cityLat, session.cityLon)
        val nowTime = LocalTime.now(PersianDateUtil.tehranZone)
        val (nextSlot, nextTime) = times.nextPrayer(nowTime)

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val weatherPart = if (session.weatherTemp.isNotBlank()) {
            " | ${session.cityNameFa} ${session.weatherTemp} ${session.weatherCondition}"
        } else {
            " | ${session.cityNameFa}"
        }

        val title = "${triple.jalali.formattedShort()} • ${triple.hijri.formattedShort()}$weatherPart"

        val weatherLine = if (session.weatherForecastLine.isNotBlank()) {
            session.weatherForecastLine
        } else {
            "برای دریافت گزارش هوا اینترنت را وصل کنید"
        }

        val nextPrayerLine = "اذان بعدی: ${nextSlot.labelFa} ${DailyPrayerTimes.formatFa(nextTime)}"
        val tasksLine = when {
            pendingTasks < 0 -> "تقویم و نظم روزانه فعال"
            pendingTasks == 0 -> "همهٔ کارهای امروز انجام شد"
            else -> "${PersianDateUtil.toFaDigits(pendingTasks)} کار مانده"
        }

        val bigText = buildString {
            appendLine("${triple.jalali.weekdayName} ${triple.jalali.formattedFull()} (${triple.gregorian.formattedFull()})")
            appendLine("هوا: $weatherLine")
            append("$nextPrayerLine • $tasksLine")
            if (unsyncedCount > 0) append(" (${PersianDateUtil.toFaDigits(unsyncedCount)} در صف)")
            if (!todayOccasionText.isNullOrBlank()) {
                appendLine()
                append("مناسبت: $todayOccasionText")
            }
        }

        return NotificationCompat.Builder(this, CHANNEL_PERSISTENT)
            .setSmallIcon(createDayBadgeIcon(triple.jalali.day))
            .setContentTitle(title)
            .setContentText(weatherLine)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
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
        const val CHANNEL_PERSISTENT = "family_rose_persistent_calendar"
        const val CHANNEL_ADHAN = "family_rose_adhan_alerts"
        const val CHANNEL_PRAYER_CHECK = "family_rose_prayer_followup"
        const val CHANNEL_OCCASIONS = "family_rose_occasions"
        const val NOTIFICATION_ID = 4001

        fun ensureChannels(context: Context) {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (manager.getNotificationChannel(CHANNEL_PERSISTENT) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_PERSISTENT,
                        "تقویم، هوا و وضعیت همیشه‌بیدار",
                        NotificationManager.IMPORTANCE_LOW
                    ).apply {
                        description = "نمایش دائمی تاریخ شمسی و قمری، دمای هوا و پیش‌بینی تا فردا شب"
                        setShowBadge(false)
                    }
                )
            }
            if (manager.getNotificationChannel(CHANNEL_ADHAN) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_ADHAN,
                        "اذان اوقات شرعی",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "اعلان و پخش اذان در اوقات شرعی شهر انتخابی"
                        enableVibration(true)
                    }
                )
            }
            if (manager.getNotificationChannel(CHANNEL_PRAYER_CHECK) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_PRAYER_CHECK,
                        "یادآور ثبت نماز (۳۰ دقیقه بعد)",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "پیگیری نیم ساعت بعد از هر وقت شرعی برای ثبت ادا یا قضا"
                        enableVibration(true)
                    }
                )
            }
            if (manager.getNotificationChannel(CHANNEL_OCCASIONS) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        CHANNEL_OCCASIONS,
                        "مناسبت‌های رسمی و شخصی",
                        NotificationManager.IMPORTANCE_DEFAULT
                    ).apply {
                        description = "اعلان روزانهٔ مناسبت‌های تقویم و رویدادهای شخصی با رنگ انتخابی"
                    }
                )
            }
        }

        fun start(context: Context) {
            ensureChannels(context)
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
            } else {
                scheduleDailyPrayerAlarms(context, app.sessionPrefs.current())
                scheduleMorningOccasionAlarm(context)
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
                context, 4002,
                Intent(context, MidnightTickReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactOrInexact(alarm, cal.timeInMillis, pi)
        }

        fun scheduleMorningOccasionAlarm(context: Context) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val now = LocalDateTime.now(PersianDateUtil.tehranZone)
            var target = now.toLocalDate().atTime(8, 0)
            if (!target.isAfter(now)) target = target.plusDays(1)
            val triggerMs = target.atZone(PersianDateUtil.tehranZone).toInstant().toEpochMilli()
            val pi = PendingIntent.getBroadcast(
                context, 4099,
                Intent(context, OccasionAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactOrInexact(alarm, triggerMs, pi)
        }

        fun scheduleDailyPrayerAlarms(context: Context, session: ir.familyrose.app.data.local.UserSession) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val now = LocalDateTime.now(PersianDateUtil.tehranZone)
            val today = now.toLocalDate()
            val tomorrow = today.plusDays(1)
            val todayTimes = PrayerTimeCalculator.calculate(today, session.cityLat, session.cityLon)
            val tomorrowTimes = PrayerTimeCalculator.calculate(tomorrow, session.cityLat, session.cityLon)

            PrayerSlot.entries.forEachIndexed { index, slot ->
                val todayPrayerDt = today.atTime(todayTimes.timeFor(slot))
                val adhanTarget = if (todayPrayerDt.isAfter(now)) todayPrayerDt else tomorrow.atTime(tomorrowTimes.timeFor(slot))
                val adhanPi = PendingIntent.getBroadcast(
                    context,
                    4100 + index,
                    Intent(context, PrayerAlarmReceiver::class.java).putExtra("prayer_slot", slot.key),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                if (session.isAdhanEnabledFor(slot)) {
                    scheduleExactOrInexact(alarm, adhanTarget.atZone(PersianDateUtil.tehranZone).toInstant().toEpochMilli(), adhanPi)
                } else {
                    alarm.cancel(adhanPi)
                }

                val todayFollowDt = todayPrayerDt.plusMinutes(30)
                val followTarget = if (todayFollowDt.isAfter(now)) todayFollowDt else tomorrow.atTime(tomorrowTimes.timeFor(slot)).plusMinutes(30)
                val followPi = PendingIntent.getBroadcast(
                    context,
                    4200 + index,
                    Intent(context, PrayerFollowUpReceiver::class.java)
                        .putExtra("prayer_slot", slot.key)
                        .putExtra("prayer_date", followTarget.toLocalDate().toString()),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                if (session.prayerFollowUp30mEnabled) {
                    scheduleExactOrInexact(alarm, followTarget.atZone(PersianDateUtil.tehranZone).toInstant().toEpochMilli(), followPi)
                } else {
                    alarm.cancel(followPi)
                }
            }
        }

        private fun scheduleExactOrInexact(alarm: AlarmManager, triggerAtMillis: Long, pi: PendingIntent) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarm.canScheduleExactAlarms()) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
            } else {
                runCatching {
                    alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                }.onFailure {
                    alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
                }
            }
        }

        fun findTodayOccasionSummary(triple: TripleDateInfo, personalEvents: List<PersonalEventEntity>): String? {
            val official = PersianDateUtil.occasionsFor(triple).map { it.title }
            val personal = matchingPersonalEvents(triple, personalEvents).map { it.title }
            val all = personal + official
            return if (all.isEmpty()) null else all.joinToString(" • ")
        }

        fun matchingPersonalEvents(triple: TripleDateInfo, events: List<PersonalEventEntity>): List<PersonalEventEntity> {
            return events.filter { ev ->
                val (m, d, y) = when (ev.calendarType) {
                    "hijri" -> Triple(triple.hijri.month, triple.hijri.day, triple.hijri.year)
                    "gregorian" -> Triple(triple.gregorian.month, triple.gregorian.day, triple.gregorian.year)
                    else -> Triple(triple.jalali.month, triple.jalali.day, triple.jalali.year)
                }
                val dateMatch = ev.eventMonth == m && ev.eventDay == d
                val yearMatch = ev.isRecurring || ev.eventYear == null || ev.eventYear == y
                dateMatch && yearMatch
            }
        }

        fun postOccasionNotificationsNow(context: Context, session: SessionPrefs, events: List<PersonalEventEntity>) {
            ensureChannels(context)
            val current = session.current()
            if (!current.occasionNotificationEnabled) return
            val triple = PersianDateUtil.tripleFor(PersianDateUtil.todayLocal(), current.hijriOffsetDays)
            val manager = context.getSystemService(NotificationManager::class.java)

            val openIntent = PendingIntent.getActivity(
                context, 10,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val personalMatches = matchingPersonalEvents(triple, events).filter { it.notifyEnabled }
            personalMatches.forEachIndexed { idx, ev ->
                val color = runCatching { Color.parseColor(ev.colorHex) }.getOrDefault(Color.parseColor("#D88C9A"))
                val notif = NotificationCompat.Builder(context, CHANNEL_OCCASIONS)
                    .setSmallIcon(android.R.drawable.ic_menu_my_calendar)
                    .setContentTitle("مناسبت شخصی: ${ev.title}")
                    .setContentText("${triple.jalali.formattedFull()} • ${triple.hijri.formattedFull()}")
                    .setColor(color)
                    .setColorized(true)
                    .setAutoCancel(true)
                    .setContentIntent(openIntent)
                    .build()
                manager.notify(4500 + idx, notif)
            }

            val official = PersianDateUtil.occasionsFor(triple)
            if (official.isNotEmpty()) {
                val titles = official.joinToString(" • ") { it.title }
                val hasHoliday = official.any { it.isHoliday }
                val notif = NotificationCompat.Builder(context, CHANNEL_OCCASIONS)
                    .setSmallIcon(android.R.drawable.ic_menu_today)
                    .setContentTitle(if (hasHoliday) "مناسبت و تعطیلی امروز" else "مناسبت امروز")
                    .setContentText(titles)
                    .setColor(if (hasHoliday) Color.parseColor("#EF4444") else Color.parseColor("#D88C9A"))
                    .setAutoCancel(true)
                    .setContentIntent(openIntent)
                    .build()
                manager.notify(4490, notif)
            }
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

class OccasionAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val app = context.applicationContext as FamilyRoseApp
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val events = app.db.personalEventDao().getAllOnce()
                CalendarStatusService.postOccasionNotificationsNow(context, app.sessionPrefs, events)
                CalendarStatusService.scheduleMorningOccasionAlarm(context)
            }
            pending.finish()
        }
    }
}

class PrayerAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == ACTION_STOP_ADHAN) {
            AdhanAudioPlayer.stop()
            context.getSystemService(NotificationManager::class.java).cancel(4600)
            return
        }
        CalendarStatusService.ensureChannels(context)
        val slotKey = intent?.getStringExtra("prayer_slot") ?: PrayerSlot.DHUHR.key
        val slot = PrayerSlot.entries.firstOrNull { it.key == slotKey } ?: PrayerSlot.DHUHR
        val app = context.applicationContext as FamilyRoseApp
        val session = app.sessionPrefs.current()

        if (session.isAdhanEnabledFor(slot)) {
            AdhanAudioPlayer.play(context, session.adhanRingtoneUri)
        }

        val stopPi = PendingIntent.getBroadcast(
            context, 4601,
            Intent(context, PrayerAlarmReceiver::class.java).setAction(ACTION_STOP_ADHAN),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPi = PendingIntent.getActivity(
            context, 4602,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notif = NotificationCompat.Builder(context, CalendarStatusService.CHANNEL_ADHAN)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("وقت نماز ${slot.labelFa} (${session.cityNameFa})")
            .setContentText("اکنون وقت شرعی نماز ${slot.labelFa} است.")
            .setColor(Color.parseColor("#D88C9A"))
            .setAutoCancel(true)
            .setContentIntent(openPi)
            .addAction(0, "قطع صدا", stopPi)
            .build()

        context.getSystemService(NotificationManager::class.java).notify(4600, notif)
        CalendarStatusService.scheduleDailyPrayerAlarms(context, session)
    }

    companion object {
        const val ACTION_STOP_ADHAN = "ir.familyrose.app.STOP_ADHAN"
    }
}

class PrayerFollowUpReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val slotKey = intent?.getStringExtra("prayer_slot") ?: PrayerSlot.DHUHR.key
        val slot = PrayerSlot.entries.firstOrNull { it.key == slotKey } ?: PrayerSlot.DHUHR
        val dateIso = intent?.getStringExtra("prayer_date") ?: PersianDateUtil.todayIso()
        val app = context.applicationContext as FamilyRoseApp

        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                CalendarStatusService.ensureChannels(context)
                val existing = app.db.prayerDao().getForDateAndPrayer(dateIso, slot.key)
                if (existing == null || existing.status == "missed") {
                    val notifId = 4700 + slot.ordinal
                    val adaPi = PendingIntent.getBroadcast(
                        context,
                        notifId * 10 + 1,
                        Intent(context, PrayerActionReceiver::class.java)
                            .putExtra("prayer_slot", slot.key)
                            .putExtra("prayer_date", dateIso)
                            .putExtra("status", "completed")
                            .putExtra("notif_id", notifId),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val qadaPi = PendingIntent.getBroadcast(
                        context,
                        notifId * 10 + 2,
                        Intent(context, PrayerActionReceiver::class.java)
                            .putExtra("prayer_slot", slot.key)
                            .putExtra("prayer_date", dateIso)
                            .putExtra("status", "qada")
                            .putExtra("notif_id", notifId),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val openPi = PendingIntent.getActivity(
                        context, notifId,
                        Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    val notif = NotificationCompat.Builder(context, CalendarStatusService.CHANNEL_PRAYER_CHECK)
                        .setSmallIcon(android.R.drawable.ic_popup_reminder)
                        .setContentTitle("نماز ${slot.labelFa} را خواندید؟")
                        .setContentText("۳۰ دقیقه از وقت نماز ${slot.labelFa} گذشت — همین‌جا ثبت کنید:")
                        .setColor(Color.parseColor("#D88C9A"))
                        .setAutoCancel(true)
                        .setContentIntent(openPi)
                        .addAction(0, "اداء خواندم", adaPi)
                        .addAction(0, "قضا شد", qadaPi)
                        .build()

                    context.getSystemService(NotificationManager::class.java).notify(notifId, notif)
                }
            }
            pending.finish()
        }
    }
}

class PrayerActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val pending = goAsync()
        val slotKey = intent?.getStringExtra("prayer_slot") ?: run {
            pending.finish()
            return
        }
        val slot = PrayerSlot.entries.firstOrNull { it.key == slotKey } ?: run {
            pending.finish()
            return
        }
        val dateIso = intent.getStringExtra("prayer_date") ?: PersianDateUtil.todayIso()
        val status = intent.getStringExtra("status") ?: "completed"
        val notifId = intent.getIntExtra("notif_id", 4700)
        val app = context.applicationContext as FamilyRoseApp

        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                app.repository.setPrayerStatus(dateIso, slot, status)
                context.getSystemService(NotificationManager::class.java).cancel(notifId)
            }
            pending.finish()
        }
    }
}
