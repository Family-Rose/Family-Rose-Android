package ir.familyrose.app.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.R
import ir.familyrose.app.studio.model.StudioConfigCodec
import ir.familyrose.app.ui.MainActivity
import ir.familyrose.app.util.DailyPrayerTimes
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerSlot
import ir.familyrose.app.util.PrayerTimeCalculator
import java.time.LocalTime

private val PRAYER_SLOT_PARAM = ActionParameters.Key<String>("prayer_slot")

class FamilyRoseWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val app = context.applicationContext as FamilyRoseApp
        val session = app.sessionPrefs.current()
        val todayLocal = PersianDateUtil.todayLocal()
        val todayIso = PersianDateUtil.todayIso()
        val triple = PersianDateUtil.tripleFor(todayLocal, session.hijriOffsetDays)
        val times = PrayerTimeCalculator.calculate(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes)
        val (nextSlot, nextTime) = times.nextPrayer(LocalTime.now(PersianDateUtil.tehranZone))

        val statusMap = PrayerSlot.entries.associate { slot ->
            slot.key to app.db.prayerDao().getForDateAndPrayer(todayIso, slot.key)?.status
        }

        val weatherText = if (session.weatherTemp.isNotBlank()) "${session.cityNameFa} ${session.weatherTemp}" else session.cityNameFa
        val studioCfg = StudioConfigCodec.decode(session.studioSceneJson)
        val accentColor = if (studioCfg.studioEnabled && studioCfg.syncAppTheme) {
            runCatching { Color(android.graphics.Color.parseColor(studioCfg.seedHex)) }.getOrDefault(Color(0xFFE295A4))
        } else {
            Color(0xFFE295A4)
        }

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ImageProvider(R.drawable.widget_glass_bg))
                    .padding(12.dp)
                    .clickable(actionStartActivity<MainActivity>()),
                verticalAlignment = Alignment.Vertical.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "${triple.jalali.weekdayName} ${triple.jalali.formattedShort()}",
                            style = TextStyle(color = ColorProvider(Color.White), fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "${triple.hijri.formattedShort()} • $weatherText",
                            style = TextStyle(color = ColorProvider(accentColor), fontSize = 11.sp)
                        )
                    }
                    Box(
                        modifier = GlanceModifier
                            .background(Color(0x33FBBF24))
                            .cornerRadius(10.dp)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = "${nextSlot.labelFa} ${DailyPrayerTimes.formatFa(nextTime)}",
                            style = TextStyle(color = ColorProvider(Color(0xFFFDE68A)), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }

                Spacer(GlanceModifier.height(10.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Vertical.CenterVertically
                ) {
                    PrayerSlot.entries.forEachIndexed { idx, slot ->
                        val st = statusMap[slot.key]
                        val done = st == "on_time" || st == "completed" || st == "qada"
                        val pillBg = when (st) {
                            "on_time" -> Color(0x66FBBF24)
                            "completed" -> Color(0x6634D399)
                            "qada" -> Color(0x6638BDF8)
                            else -> Color(0x22FFFFFF)
                        }
                        val labelColor = if (done) Color.White else Color(0xCCFFFFFF)
                        if (idx > 0) Spacer(GlanceModifier.width(4.dp))
                        Box(
                            modifier = GlanceModifier
                                .defaultWeight()
                                .background(pillBg)
                                .cornerRadius(10.dp)
                                .clickable(
                                    actionRunCallback<TogglePrayerWidgetAction>(
                                        actionParametersOf(PRAYER_SLOT_PARAM to slot.key)
                                    )
                                )
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (done) "✓ ${slot.labelFa}" else slot.labelFa,
                                style = TextStyle(color = ColorProvider(labelColor), fontSize = 10.sp, fontWeight = if (done) FontWeight.Bold else FontWeight.Normal)
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching { FamilyRoseWidget().updateAll(context) }
        }
    }
}

class TogglePrayerWidgetAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val key = parameters[PRAYER_SLOT_PARAM] ?: return
        val slot = PrayerSlot.entries.firstOrNull { it.key == key } ?: return
        val app = context.applicationContext as FamilyRoseApp
        val today = PersianDateUtil.todayIso()
        val existing = app.db.prayerDao().getForDateAndPrayer(today, slot.key)
        val nextStatus = when (existing?.status) {
            "on_time", "completed" -> "missed"
            else -> "completed"
        }
        app.repository.setPrayerStatus(today, slot, nextStatus)
        FamilyRoseWidget.refreshAll(context)
    }
}

class FamilyRoseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FamilyRoseWidget()
}
