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
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.view.View
import android.widget.RemoteViews
import androidx.annotation.RawRes
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.R
import ir.familyrose.app.data.local.PersonalEventEntity
import ir.familyrose.app.data.local.SessionPrefs
import ir.familyrose.app.data.local.UserSession
import ir.familyrose.app.ui.AdhanActivity
import ir.familyrose.app.ui.MainActivity
import ir.familyrose.app.ui.NotifThemeOption
import ir.familyrose.app.util.AdhanTrack
import ir.familyrose.app.util.DailyPrayerTimes
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerSlot
import ir.familyrose.app.util.PrayerTimeCalculator
import ir.familyrose.app.util.ReligiousDuesUtil
import ir.familyrose.app.util.TripleDateInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.Calendar

object AdhanAudioPlayer {
    @Volatile
    private var player: MediaPlayer? = null
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()
    var onCompletionCallback: (() -> Unit)? = null

    fun playTrack(context: Context, trackId: String?, customUriStr: String?) {
        StudyAmbientManager.pauseForAdhan(context)
        val track = AdhanTrack.byId(trackId)
        val raw = track.rawRes
        if (raw != null) {
            playRaw(context, raw)
        } else {
            play(context, customUriStr)
        }
    }

    fun playRaw(context: Context, @RawRes resId: Int) {
        stop()
        runCatching {
            val afd = context.applicationContext.resources.openRawResourceFd(resId) ?: return
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                isLooping = false
                prepare()
                start()
                setOnCompletionListener {
                    runCatching { it.release() }
                    if (player === it) {
                        player = null
                        _isPlaying.value = false
                        val cb = onCompletionCallback
                        onCompletionCallback = null
                        cb?.invoke()
                    }
                }
            }
            player = mp
            _isPlaying.value = true
        }
    }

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
                    if (player === it) {
                        player = null
                        _isPlaying.value = false
                        val cb = onCompletionCallback
                        onCompletionCallback = null
                        cb?.invoke()
                    }
                }
            }
            player = mp
            _isPlaying.value = true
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
        _isPlaying.value = false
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
        session: UserSession,
        todayOccasionText: String?
    ): Notification {
        val todayLocal = PersianDateUtil.todayLocal()
        val triple = PersianDateUtil.tripleFor(todayLocal, session.hijriOffsetDays)
        val times = PrayerTimeCalculator.calculate(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes)
        val nowTime = LocalTime.now(PersianDateUtil.tehranZone)
        val (nextSlot, nextTime) = times.nextPrayer(nowTime)
        val progressPct = computePrayerProgress(times, nowTime)

        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            this, 0, openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val studyPending = PendingIntent.getActivity(
            this, 4011,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", 3)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val worshipPending = PendingIntent.getActivity(
            this, 4012,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("open_tab", 2)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val (cStart, cEnd, cAccent) = resolveNotifColors(session, nowTime, times)
        val bgCollapsed = createNotifGradientBitmap(720, 180, cStart, cEnd, cAccent)
        val bgExpanded = createNotifGradientBitmap(720, 360, cStart, cEnd, cAccent)
        val badgeBmp = createNotifDayBadgeBitmap(triple.jalali.day, triple.jalali.monthName, cAccent)

        val weatherShort = if (session.weatherTemp.isNotBlank()) "${session.weatherTemp} ${session.weatherCondition}" else session.cityNameFa
        val titleCollapsed = "${triple.jalali.formattedShort()} • ${triple.hijri.formattedShort()} • ${session.cityNameFa}"
        val weatherLine = if (session.weatherForecastLine.isNotBlank()) session.weatherForecastLine else "برای پیش‌بینی هوا اینترنت را وصل کنید"
        val nextPrayerLine = "اذان بعدی: ${nextSlot.labelFa} ${DailyPrayerTimes.formatFa(nextTime)}"
        val tasksLine = when {
            pendingTasks < 0 -> "تقویم و نظم فعال"
            pendingTasks == 0 -> "کارهای امروز کامل شد ✓"
            else -> "${PersianDateUtil.toFaDigits(pendingTasks)} کار مانده"
        }

        val collapsedViews = RemoteViews(packageName, R.layout.notif_persistent_collapsed).apply {
            setImageViewBitmap(R.id.notif_bg_image, bgCollapsed)
            setImageViewBitmap(R.id.notif_day_badge, badgeBmp)
            setTextViewText(R.id.notif_title, titleCollapsed)
            setTextViewText(R.id.notif_weather_pill, weatherShort)
            setTextViewText(R.id.notif_subtitle, "$nextPrayerLine • $weatherLine")
            setProgressBar(R.id.notif_prayer_progress, 100, progressPct, false)
        }

        val expandedViews = RemoteViews(packageName, R.layout.notif_persistent_expanded).apply {
            setImageViewBitmap(R.id.notif_bg_image, bgExpanded)
            setImageViewBitmap(R.id.notif_day_badge, badgeBmp)
            setTextViewText(R.id.notif_title, "${triple.jalali.weekdayName} ${triple.jalali.formattedFull()}")
            setTextViewText(R.id.notif_dates_sub, "قمری: ${triple.hijri.formattedFull()} | میلادی: ${triple.gregorian.formattedFull()}")
            setTextViewText(R.id.notif_weather_pill, if (session.weatherTemp.isNotBlank()) "${session.cityNameFa} ${session.weatherTemp}" else session.cityNameFa)
            setTextViewText(R.id.notif_forecast_line, "هوا تا فردا شب: $weatherLine")
            setTextViewText(R.id.notif_next_prayer, nextPrayerLine)
            val suffix = if (unsyncedCount > 0) " (${PersianDateUtil.toFaDigits(unsyncedCount)} صف)" else ""
            setTextViewText(R.id.notif_tasks_summary, "$tasksLine$suffix")
            setProgressBar(R.id.notif_prayer_progress, 100, progressPct, false)

            if (!todayOccasionText.isNullOrBlank()) {
                setViewVisibility(R.id.notif_occasion_line, View.VISIBLE)
                setTextViewText(R.id.notif_occasion_line, "✨ مناسبت: $todayOccasionText")
            } else {
                setViewVisibility(R.id.notif_occasion_line, View.GONE)
            }
            setOnClickPendingIntent(R.id.notif_btn_study, studyPending)
            setOnClickPendingIntent(R.id.notif_btn_worship, worshipPending)
        }

        return NotificationCompat.Builder(this, CHANNEL_PERSISTENT)
            .setSmallIcon(createDayBadgeIcon(triple.jalali.day))
            .setContentTitle(titleCollapsed)
            .setContentText(weatherLine)
            .setCustomContentView(collapsedViews)
            .setCustomBigContentView(expandedViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setColor(cStart)
            .setColorized(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(contentPending)
            .build()
    }

    private fun resolveNotifColors(
        session: UserSession,
        now: LocalTime,
        times: DailyPrayerTimes
    ): Triple<Int, Int, Int> {
        val option = NotifThemeOption.byId(session.notifTheme)
        if (option != NotifThemeOption.DYNAMIC) {
            return Triple(
                Color.parseColor(option.startHex),
                Color.parseColor(option.endHex),
                Color.parseColor(option.accentHex)
            )
        }
        return when {
            now.isBefore(times.sunrise) -> Triple(Color.parseColor("#131D3B"), Color.parseColor("#47204A"), Color.parseColor("#38BDF8"))
            now.isBefore(times.asr) -> Triple(Color.parseColor("#0E2A38"), Color.parseColor("#134E4A"), Color.parseColor("#34D399"))
            now.isBefore(times.isha) -> Triple(Color.parseColor("#2A1633"), Color.parseColor("#6B2142"), Color.parseColor("#F472B6"))
            else -> Triple(Color.parseColor("#0D1326"), Color.parseColor("#271A3D"), Color.parseColor("#E295A4"))
        }
    }

    private fun computePrayerProgress(times: DailyPrayerTimes, now: LocalTime): Int {
        val ordered = listOf(times.fajr, times.sunrise, times.dhuhr, times.asr, times.maghrib, times.isha)
        val prev = ordered.lastOrNull { !it.isAfter(now) } ?: times.isha
        val next = ordered.firstOrNull { it.isAfter(now) } ?: times.fajr
        val total = if (next.isAfter(prev)) ChronoUnit.MINUTES.between(prev, next) else (24 * 60 - ChronoUnit.MINUTES.between(next, prev))
        val elapsed = if (!now.isBefore(prev)) ChronoUnit.MINUTES.between(prev, now) else (24 * 60 - ChronoUnit.MINUTES.between(now, prev))
        if (total <= 0) return 50
        return ((elapsed.toDouble() / total.toDouble()) * 100.0).toInt().coerceIn(5, 98)
    }

    private fun createNotifGradientBitmap(w: Int, h: Int, startColor: Int, endColor: Int, accentColor: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), startColor, endColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRoundRect(rect, 28f, 28f, bgPaint)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(90, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        canvas.drawRoundRect(RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f), 28f, 28f, borderPaint)
        return bmp
    }

    private fun createNotifDayBadgeBitmap(day: Int, monthName: String, accentColor: Int): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(55, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        }
        canvas.drawRoundRect(RectF(4f, 4f, size - 4f, size - 4f), 26f, 26f, bgPaint)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f
            color = accentColor
        }
        canvas.drawRoundRect(RectF(4f, 4f, size - 4f, size - 4f), 26f, 26f, strokePaint)

        val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 54f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(PersianDateUtil.toFaDigits(day), size / 2f, 66f, dayPaint)

        val monthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentColor
            textAlign = Paint.Align.CENTER
            textSize = if (monthName.length >= 8) 18f else if (monthName.length >= 6) 20f else 23f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(monthName, size / 2f, 102f, monthPaint)
        return bmp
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
                        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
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
                scheduleReligiousDueAlarm(context)
            }
        }

        fun scheduleSnoozeAdhan(context: Context, slot: PrayerSlot, minutes: Int) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val triggerMs = System.currentTimeMillis() + minutes * 60_000L
            val pi = PendingIntent.getBroadcast(
                context,
                4699,
                Intent(context, PrayerAlarmReceiver::class.java)
                    .putExtra("prayer_slot", slot.key)
                    .putExtra("force_play", true),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactOrInexact(alarm, triggerMs, pi)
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
            scheduleReligiousDueAlarm(context)
        }

        fun scheduleReligiousDueAlarm(context: Context) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val now = LocalDateTime.now(PersianDateUtil.tehranZone)
            var target = now.toLocalDate().atTime(9, 15)
            if (!target.isAfter(now)) target = target.plusDays(1)
            val triggerMs = target.atZone(PersianDateUtil.tehranZone).toInstant().toEpochMilli()
            val pi = PendingIntent.getBroadcast(
                context, 4098,
                Intent(context, ReligiousDueAlarmReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactOrInexact(alarm, triggerMs, pi)
        }

        fun scheduleFollowUpSnooze(context: Context, slot: PrayerSlot, dateIso: String, minutes: Int) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val triggerMs = System.currentTimeMillis() + minutes * 60_000L
            val pi = PendingIntent.getBroadcast(
                context,
                4290 + slot.ordinal,
                Intent(context, PrayerFollowUpReceiver::class.java)
                    .putExtra("prayer_slot", slot.key)
                    .putExtra("prayer_date", dateIso),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactOrInexact(alarm, triggerMs, pi)
        }

        fun scheduleDailyPrayerAlarms(context: Context, session: UserSession) {
            val alarm = context.getSystemService(AlarmManager::class.java) ?: return
            val now = LocalDateTime.now(PersianDateUtil.tehranZone)
            val today = now.toLocalDate()
            val tomorrow = today.plusDays(1)
            val todayTimes = PrayerTimeCalculator.calculate(today, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes)
            val tomorrowTimes = PrayerTimeCalculator.calculate(tomorrow, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes)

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
                    .setColorized(true)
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
            AdhanPlaybackService.stop(context)
            return
        }
        val slotKey = intent?.getStringExtra("prayer_slot") ?: PrayerSlot.DHUHR.key
        val forcePlay = intent?.getBooleanExtra("force_play", false) ?: false
        val slot = PrayerSlot.entries.firstOrNull { it.key == slotKey } ?: PrayerSlot.DHUHR
        val app = context.applicationContext as FamilyRoseApp
        val session = app.sessionPrefs.current()

        if (session.isAdhanEnabledFor(slot) || forcePlay) {
            AdhanPlaybackService.start(context, slot.key, forcePlay = forcePlay)
        }
        CalendarStatusService.scheduleDailyPrayerAlarms(context, session)
    }

    companion object {
        const val ACTION_STOP_ADHAN = "ir.familyrose.app.STOP_ADHAN"
    }
}

class ReligiousDueAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        CalendarStatusService.ensureChannels(context)
        val app = context.applicationContext as FamilyRoseApp
        val s = app.sessionPrefs.current()
        val today = PersianDateUtil.todayLocal()
        val nm = context.getSystemService(NotificationManager::class.java)
        val openPi = PendingIntent.getActivity(
            context, 4800,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        var idx = 0
        fun maybeNotify(title: String, calendarType: String, month: Int, day: Int) {
            val left = ReligiousDuesUtil.daysUntilNext(today, calendarType, month, day, s.hijriOffsetDays)
            val msg = ReligiousDuesUtil.reminderLabelFor(left) ?: return
            val notif = NotificationCompat.Builder(context, CalendarStatusService.CHANNEL_OCCASIONS)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("یادآور مالی معنوی: $title")
                .setContentText(msg)
                .setColor(Color.parseColor("#F59E0B"))
                .setColorized(true)
                .setAutoCancel(true)
                .setContentIntent(openPi)
                .build()
            nm.notify(4810 + idx, notif)
            idx++
        }

        if (s.khomsEnabled) maybeNotify("سال خمسی", "jalali", s.khomsMonth, s.khomsDay)
        if (s.zakatFitrEnabled) maybeNotify("زکات فطره (عید فطر)", "hijri", 10, 1)
        ReligiousDuesUtil.parseList(s.religiousDuesJson).forEach { due ->
            maybeNotify(due.title, due.calendarType, due.month, due.day)
        }
        CalendarStatusService.scheduleReligiousDueAlarm(context)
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
                        context, notifId * 10 + 1,
                        Intent(context, PrayerActionReceiver::class.java)
                            .putExtra("prayer_slot", slot.key)
                            .putExtra("prayer_date", dateIso)
                            .putExtra("status", "completed")
                            .putExtra("notif_id", notifId),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val qadaPi = PendingIntent.getBroadcast(
                        context, notifId * 10 + 2,
                        Intent(context, PrayerActionReceiver::class.java)
                            .putExtra("prayer_slot", slot.key)
                            .putExtra("prayer_date", dateIso)
                            .putExtra("status", "qada")
                            .putExtra("notif_id", notifId),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val snoozePi = PendingIntent.getBroadcast(
                        context, notifId * 10 + 3,
                        Intent(context, PrayerActionReceiver::class.java)
                            .putExtra("prayer_slot", slot.key)
                            .putExtra("prayer_date", dateIso)
                            .putExtra("status", "snooze")
                            .putExtra("notif_id", notifId),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    val openPi = PendingIntent.getActivity(
                        context, notifId,
                        Intent(context, MainActivity::class.java).putExtra("open_tab", 2),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )

                    val (cStart, cEnd, cAccent, title, body) = warmFollowUpTheme(slot)
                    val bgBmp = renderRoundedGradient(720, 260, cStart, cEnd, cAccent)
                    val stickerBmp = renderPrayerSticker(slot, cAccent)

                    val customView = RemoteViews(context.packageName, R.layout.notif_prayer_followup).apply {
                        setImageViewBitmap(R.id.followup_bg, bgBmp)
                        setImageViewBitmap(R.id.followup_sticker, stickerBmp)
                        setTextViewText(R.id.followup_title, title)
                        setTextViewText(R.id.followup_body, body)
                        setOnClickPendingIntent(R.id.followup_btn_done, adaPi)
                        setOnClickPendingIntent(R.id.followup_btn_qada, qadaPi)
                        setOnClickPendingIntent(R.id.followup_btn_snooze, snoozePi)
                    }

                    val notif = NotificationCompat.Builder(context, CalendarStatusService.CHANNEL_PRAYER_CHECK)
                        .setSmallIcon(android.R.drawable.ic_popup_reminder)
                        .setContentTitle(title)
                        .setContentText(body)
                        .setCustomContentView(customView)
                        .setCustomBigContentView(customView)
                        .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                        .setColor(cStart)
                        .setColorized(true)
                        .setAutoCancel(true)
                        .setContentIntent(openPi)
                        .build()

                    context.getSystemService(NotificationManager::class.java).notify(notifId, notif)
                }
            }
            pending.finish()
        }
    }

    private data class WarmFollowUp(val start: Int, val end: Int, val accent: Int, val title: String, val body: String)

    private fun warmFollowUpTheme(slot: PrayerSlot): WarmFollowUp = when (slot) {
        PrayerSlot.FAJR -> WarmFollowUp(
            Color.parseColor("#142342"), Color.parseColor("#2B3D6B"), Color.parseColor("#38BDF8"),
            "صبح بخیر رفیق! 🌤️ نماز صبحت رو خوندی؟",
            "یه تیک بزن تا اولین دونهٔ طلایی امروز بره توی کوزهٔ نمازت ✨"
        )
        PrayerSlot.DHUHR -> WarmFollowUp(
            Color.parseColor("#10303B"), Color.parseColor("#1D4E4F"), Color.parseColor("#FBBF24"),
            "یه مکث قشنگ وسط روز ☀️ نماز ظهرت خونده شد؟",
            "چند دقیقه استراحت معنوی و بعد با انرژی بیشتر ادامه بده 💛"
        )
        PrayerSlot.ASR -> WarmFollowUp(
            Color.parseColor("#3D2412"), Color.parseColor("#5C3317"), Color.parseColor("#FB923C"),
            "عصرت بخیر! 🧡 نماز عصرت رو خوندی؟",
            "دلگرمی امروزت همین لحظه‌های آرومیه — تیکش رو بزن"
        )
        PrayerSlot.MAGHRIB -> WarmFollowUp(
            Color.parseColor("#331336"), Color.parseColor("#6B2142"), Color.parseColor("#F472B6"),
            "غروبِ قشنگ رسیده 🌅 نماز مغربت رو خوندی؟",
            "نفس عمیق بکش و خستگی روز رو بذار زمین؛ ما همراهتیم 🌹"
        )
        PrayerSlot.ISHA -> WarmFollowUp(
            Color.parseColor("#121738"), Color.parseColor("#2E1D4F"), Color.parseColor("#A78BFA"),
            "شبت آروم 🌙 نماز عشاء رو خوندی؟",
            "بذار دلت امشب با آرامش و یه دونهٔ نورانی دیگه بخوابه ⭐"
        )
    }

    private fun renderRoundedGradient(w: Int, h: Int, start: Int, end: Int, accent: Int): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val rect = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), start, end, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(rect, 28f, 28f, p)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = Color.argb(120, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        c.drawRoundRect(RectF(2f, 2f, w - 2f, h - 2f), 28f, 28f, stroke)
        return bmp
    }

    private fun renderPrayerSticker(slot: PrayerSlot, accent: Int): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, Color.red(accent), Color.green(accent), Color.blue(accent))
        }
        c.drawCircle(size / 2f, size / 2f, 58f, bg)
        val emoji = when (slot) {
            PrayerSlot.FAJR -> "🌤"
            PrayerSlot.DHUHR -> "☀"
            PrayerSlot.ASR -> "🧡"
            PrayerSlot.MAGHRIB -> "🌅"
            PrayerSlot.ISHA -> "🌙"
        }
        val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            textSize = 54f
        }
        val y = (size / 2f) - ((tp.descent() + tp.ascent()) / 2f)
        c.drawText(emoji, size / 2f, y, tp)
        return bmp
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
                if (status == "snooze") {
                    CalendarStatusService.scheduleFollowUpSnooze(context, slot, dateIso, 15)
                } else {
                    app.repository.setPrayerStatus(dateIso, slot, status)
                }
                context.getSystemService(NotificationManager::class.java).cancel(notifId)
            }
            pending.finish()
        }
    }
}
