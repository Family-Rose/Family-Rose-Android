package ir.familyrose.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.data.local.SessionPrefs
import ir.familyrose.app.data.local.UserSession
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.ReligiousDueItem
import ir.familyrose.app.util.ReligiousDuesUtil
import java.util.UUID

@Composable
fun ReligiousDuesDialog(
    session: UserSession,
    sessionPrefs: SessionPrefs,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRosePalette.current
    val today = remember { PersianDateUtil.todayLocal() }
    val customList = remember(session.religiousDuesJson) {
        ReligiousDuesUtil.parseList(session.religiousDuesJson)
    }

    var newTitle by remember { mutableStateOf("") }
    var newCalType by remember { mutableStateOf("jalali") }
    var newMonth by remember { mutableIntStateOf(PersianDateUtil.todayJalali().month) }
    var newDay by remember { mutableIntStateOf(PersianDateUtil.todayJalali().day) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF141824) else Color(0xFFF9FAFD),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = Color(0xFFFBBF24))
                Text("سال خمسی، زکات و واجبات مالی", fontWeight = FontWeight.ExtraBold, color = palette.text, fontSize = 15.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "یادآورها ۳۰ روز قبل، ۷ روز قبل و روز سررسید با اعلان نمایش داده می‌شوند.",
                    fontSize = 11.sp,
                    color = palette.muted
                )

                // Khoms Year Card
                GlisseCard(paddingDp = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("سال مالی خمس", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                            val left = ReligiousDuesUtil.daysUntilNext(today, "jalali", session.khomsMonth, session.khomsDay)
                            Text(
                                "${PersianDateUtil.toFaDigits(session.khomsDay)} ${PersianDateUtil.jalaliMonths[(session.khomsMonth - 1).coerceIn(0, 11)]} • ${PersianDateUtil.toFaDigits(left)} روز مانده",
                                fontSize = 11.sp,
                                color = Color(0xFFFBBF24)
                            )
                        }
                        Switch(
                            checked = session.khomsEnabled,
                            onCheckedChange = {
                                sessionPrefs.setKhomsConfig(it, session.khomsMonth, session.khomsDay)
                                CalendarStatusService.scheduleReligiousDueAlarm(context)
                            }
                        )
                    }
                    if (session.khomsEnabled) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("ماه:", fontSize = 11.sp, color = palette.muted)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { sessionPrefs.setKhomsConfig(true, if (session.khomsMonth <= 1) 12 else session.khomsMonth - 1, session.khomsDay) }) { Text("-") }
                                Text(PersianDateUtil.jalaliMonths[(session.khomsMonth - 1).coerceIn(0, 11)], fontSize = 12.sp, color = palette.text)
                                TextButton(onClick = { sessionPrefs.setKhomsConfig(true, if (session.khomsMonth >= 12) 1 else session.khomsMonth + 1, session.khomsDay) }) { Text("+") }
                            }
                            Text("روز:", fontSize = 11.sp, color = palette.muted)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton(onClick = { sessionPrefs.setKhomsConfig(true, session.khomsMonth, (session.khomsDay - 1).coerceAtLeast(1)) }) { Text("-") }
                                Text(PersianDateUtil.toFaDigits(session.khomsDay), fontSize = 12.sp, color = palette.text)
                                TextButton(onClick = { sessionPrefs.setKhomsConfig(true, session.khomsMonth, (session.khomsDay + 1).coerceAtMost(30)) }) { Text("+") }
                            }
                        }
                    }
                }

                // Zakat al-Fitr (1 Shawwal)
                GlisseCard(paddingDp = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("زکات فطره (۱ شوال / عید فطر)", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                            val left = ReligiousDuesUtil.daysUntilNext(today, "hijri", 10, 1, session.hijriOffsetDays)
                            Text("خودکار هماهنگ با تقویم قمری • ${PersianDateUtil.toFaDigits(left)} روز مانده", fontSize = 11.sp, color = palette.green)
                        }
                        Switch(
                            checked = session.zakatFitrEnabled,
                            onCheckedChange = {
                                sessionPrefs.setZakatFitrEnabled(it)
                                CalendarStatusService.scheduleReligiousDueAlarm(context)
                            }
                        )
                    }
                }

                // Custom Religious Dues (Nazr, Rad-e Mazalem, Kaffarah, Sadaqah)
                Text("سایر واجبات و نذورات شخصی", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                customList.forEach { due ->
                    val left = ReligiousDuesUtil.daysUntilNext(today, due.calendarType, due.month, due.day, session.hijriOffsetDays)
                    val mName = if (due.calendarType == "hijri") PersianDateUtil.hijriMonths[(due.month - 1).coerceIn(0, 11)]
                    else PersianDateUtil.jalaliMonths[(due.month - 1).coerceIn(0, 11)]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.soft)
                            .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(due.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
                            Text("${PersianDateUtil.toFaDigits(due.day)} $mName • ${PersianDateUtil.toFaDigits(left)} روز مانده", fontSize = 10.sp, color = palette.accent)
                        }
                        IconButton(onClick = {
                            val next = customList.filterNot { it.id == due.id }
                            sessionPrefs.setReligiousDuesJson(ReligiousDuesUtil.encodeList(next))
                        }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = palette.red, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                GlisseCard(paddingDp = 10.dp) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        label = { Text("عنوان (نذر، زکات مال، رد مظالم، کفاره...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("jalali" to "شمسی", "hijri" to "قمری").forEach { (id, lbl) ->
                            FilterChip(
                                selected = newCalType == id,
                                onClick = { newCalType = id },
                                label = { Text(lbl, fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { newMonth = if (newMonth <= 1) 12 else newMonth - 1 }) { Text("-") }
                            Text(
                                if (newCalType == "hijri") PersianDateUtil.hijriMonths[newMonth - 1]
                                else PersianDateUtil.jalaliMonths[newMonth - 1],
                                fontSize = 11.sp, color = palette.text
                            )
                            TextButton(onClick = { newMonth = if (newMonth >= 12) 1 else newMonth + 1 }) { Text("+") }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { newDay = (newDay - 1).coerceAtLeast(1) }) { Text("-") }
                            Text(PersianDateUtil.toFaDigits(newDay), fontSize = 11.sp, color = palette.text)
                            TextButton(onClick = { newDay = (newDay + 1).coerceAtMost(30) }) { Text("+") }
                        }
                    }
                    Button(
                        enabled = newTitle.isNotBlank(),
                        onClick = {
                            val item = ReligiousDueItem(
                                id = UUID.randomUUID().toString(),
                                title = newTitle.trim(),
                                calendarType = newCalType,
                                month = newMonth,
                                day = newDay
                            )
                            sessionPrefs.setReligiousDuesJson(ReligiousDuesUtil.encodeList(customList + item))
                            CalendarStatusService.scheduleReligiousDueAlarm(context)
                            newTitle = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBBF24)),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("افزودن یادآور موعد", color = Color(0xFF1F1604), fontWeight = FontWeight.Bold) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن", color = palette.accent, fontWeight = FontWeight.Bold) }
        }
    )
}
