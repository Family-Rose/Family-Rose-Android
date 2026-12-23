package ir.familyrose.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.data.local.PrayerLogEntity
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerSlot
import java.time.format.DateTimeFormatter

/**
 * Compassionate, non-punishing 5-Star Prayer Constellation + 7-day star arc.
 * Instead of resetting a harsh streak counter to 0, each prayer lights up a star,
 * and past days remain calm dim stars that can always be revived with Qada.
 */
@Composable
fun PrayerConstellationCard(
    todayLogs: List<PrayerLogEntity>,
    recentLogs: List<PrayerLogEntity>,
    onQuickTapSlot: (PrayerSlot) -> Unit
) {
    val palette = LocalRosePalette.current
    val todayMap = remember(todayLogs) { todayLogs.associateBy { it.prayerName } }
    val litCount = PrayerSlot.entries.count { slot ->
        val st = todayMap[slot.key]?.status
        st == "on_time" || st == "completed" || st == "qada"
    }

    val last7Days = remember {
        val today = PersianDateUtil.todayLocal()
        (6 downTo 0).map { delta ->
            val d = today.minusDays(delta.toLong())
            val iso = d.format(DateTimeFormatter.ISO_LOCAL_DATE)
            val jalali = PersianDateUtil.fromLocalDate(d)
            Triple(iso, jalali.weekdayName.take(1), jalali.day)
        }
    }
    val logsByDay = remember(recentLogs) { recentLogs.groupBy { it.prayerDate } }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(palette.cornerBaseDp.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF0E162B),
                        Color(0xFF1A1B3A),
                        Color(0xFF281938)
                    )
                )
            )
            .border(1.dp, specularRimBrush(true, 0.78f), RoundedCornerShape(palette.cornerBaseDp.dp))
            .padding(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "صورت‌فلکی ۵ ستارهٔ امروز ✨",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp,
                        color = Color.White
                    )
                    Text(
                        when (litCount) {
                            5 -> "تمام ۵ ستارهٔ امروزت درخشان شد!"
                            0 -> "با اولین نماز امروز، آسمانت رو روشن کن"
                            else -> "${PersianDateUtil.toFaDigits(litCount)} از ۵ ستارهٔ امروز روشنه — با آرامش ادامه بده"
                        },
                        fontSize = 11.sp,
                        color = if (litCount == 5) Color(0xFFFDE68A) else Color.White.copy(alpha = 0.78f)
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFFBBF24).copy(alpha = 0.2f))
                        .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        "${PersianDateUtil.toFaDigits(litCount)} / ۵",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFFFDE68A)
                    )
                }
            }

            // Constellation Arc Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val slots = PrayerSlot.entries
                    val points = listOf(
                        Offset(w * 0.10f, h * 0.62f),
                        Offset(w * 0.30f, h * 0.30f),
                        Offset(w * 0.50f, h * 0.50f),
                        Offset(w * 0.70f, h * 0.26f),
                        Offset(w * 0.90f, h * 0.58f)
                    )
                    // Connect constellation lines
                    for (i in 0 until points.lastIndex) {
                        val aLit = todayMap[slots[i].key]?.status in listOf("on_time", "completed", "qada")
                        val bLit = todayMap[slots[i + 1].key]?.status in listOf("on_time", "completed", "qada")
                        drawLine(
                            color = if (aLit && bLit) Color(0xFFFDE68A).copy(alpha = 0.75f)
                            else Color.White.copy(alpha = 0.16f),
                            start = points[i],
                            end = points[i + 1],
                            strokeWidth = if (aLit && bLit) 2.5.dp.toPx() else 1.2.dp.toPx(),
                            cap = StrokeCap.Round
                        )
                    }
                    // Draw 5 stars
                    points.forEachIndexed { idx, p ->
                        val st = todayMap[slots[idx].key]?.status
                        val starColor = when (st) {
                            "on_time" -> Color(0xFFFBBF24)
                            "completed" -> Color(0xFF34D399)
                            "qada" -> Color(0xFF38BDF8)
                            else -> Color.White.copy(alpha = 0.28f)
                        }
                        if (st in listOf("on_time", "completed", "qada")) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(starColor.copy(alpha = 0.55f), Color.Transparent),
                                    center = p,
                                    radius = 18.dp.toPx()
                                ),
                                radius = 18.dp.toPx(),
                                center = p
                            )
                        }
                        drawCircle(color = starColor, radius = if (st != null && st != "missed") 6.5.dp.toPx() else 4.5.dp.toPx(), center = p)
                        if (st == "on_time") {
                            drawCircle(color = Color.White, radius = 2.5.dp.toPx(), center = p)
                        }
                    }
                }
            }

            // Quick tap pills matching the 5 stars
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PrayerSlot.entries.forEach { slot ->
                    val st = todayMap[slot.key]?.status
                    val pillColor = when (st) {
                        "on_time" -> Color(0xFFFBBF24)
                        "completed" -> Color(0xFF34D399)
                        "qada" -> Color(0xFF38BDF8)
                        else -> Color.White.copy(alpha = 0.5f)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (st != null && st != "missed") pillColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                            .border(0.8.dp, if (st != null && st != "missed") pillColor else Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp))
                            .clickable { onQuickTapSlot(slot) }
                            .padding(vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(slot.labelFa, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = pillColor)
                    }
                }
            }

            // 7-day gentle arc (count of lit stars per day, no shaming zero reset)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                last7Days.forEach { (iso, dayShort, jDay) ->
                    val count = logsByDay[iso]?.count {
                        it.status == "on_time" || it.status == "completed" || it.status == "qada"
                    } ?: 0
                    val dotColor = when {
                        count >= 5 -> Color(0xFFFBBF24)
                        count >= 3 -> Color(0xFF34D399)
                        count >= 1 -> Color(0xFF38BDF8)
                        else -> Color.White.copy(alpha = 0.18f)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(dotColor.copy(alpha = if (count > 0) 0.28f else 0.10f))
                                .border(1.dp, dotColor, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                PersianDateUtil.toFaDigits(count),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (count > 0) Color.White else Color.White.copy(alpha = 0.45f)
                            )
                        }
                        Text("$dayShort ${PersianDateUtil.toFaDigits(jDay)}", fontSize = 9.sp, color = Color.White.copy(alpha = 0.62f))
                    }
                }
            }
        }
    }
}
