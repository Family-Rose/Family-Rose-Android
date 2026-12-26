package ir.familyrose.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.data.local.PersonalEventEntity
import ir.familyrose.app.data.local.UserSession
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.util.*
import java.time.LocalDate

@Composable
fun CalendarSlide(
    session: UserSession,
    personalEvents: List<PersonalEventEntity>,
    onRefreshWeather: () -> Unit,
    onAddPersonalEvent: (
        title: String,
        category: String,
        calendarType: String,
        month: Int,
        day: Int,
        year: Int?,
        colorHex: String,
        isRecurring: Boolean,
        notifyEnabled: Boolean
    ) -> Unit,
    onDeletePersonalEvent: (String) -> Unit,
    onOpenReligiousDues: () -> Unit = {},
    onPreviewGreeting: () -> Unit = {}
) {
    val todayLocal = remember { PersianDateUtil.todayLocal() }
    val todayTriple = remember(todayLocal, session.hijriOffsetDays) {
        PersianDateUtil.tripleFor(todayLocal, session.hijriOffsetDays)
    }

    var viewYear by remember { mutableIntStateOf(todayTriple.jalali.year) }
    var viewMonth by remember { mutableIntStateOf(todayTriple.jalali.month) }
    var selectedDate by remember { mutableStateOf(todayLocal) }
    var showAddEventDialog by remember { mutableStateOf(false) }

    val selectedTriple = remember(selectedDate, session.hijriOffsetDays) {
        PersianDateUtil.tripleFor(selectedDate, session.hijriOffsetDays)
    }
    val todayPrayers = remember(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes) {
        PrayerTimeCalculator.calculate(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes)
    }

    val monthLength = remember(viewYear, viewMonth) {
        PersianDateUtil.jalaliMonthLength(viewYear, viewMonth)
    }
    val firstDayLocal = remember(viewYear, viewMonth) {
        PersianDateUtil.jalaliToLocalDate(viewYear, viewMonth, 1)
    }
    val leadingBlanks = remember(firstDayLocal) {
        PersianDateUtil.dayOfWeekIndexSatFirst(firstDayLocal)
    }
    val monthTriples = remember(viewYear, viewMonth, session.hijriOffsetDays) {
        (1..monthLength).map { day ->
            val ld = PersianDateUtil.jalaliToLocalDate(viewYear, viewMonth, day)
            PersianDateUtil.tripleFor(ld, session.hijriOffsetDays)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp)
    ) {
        // Triple Date + Weather Summary Card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppColors.Card)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            todayTriple.jalali.formattedFull(),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AppColors.Rose
                        )
                        Text(
                            "قمری: ${todayTriple.hijri.formattedFull()}",
                            fontSize = 12.sp,
                            color = AppColors.Text
                        )
                        Text(
                            "میلادی: ${todayTriple.gregorian.formattedFull()}",
                            fontSize = 11.sp,
                            color = AppColors.Muted
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                if (session.weatherTemp.isNotBlank()) "${session.weatherTemp} ${session.weatherCondition}" else "هوا",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.Sky
                            )
                            IconButton(onClick = onRefreshWeather, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "به‌روزرسانی هوا", tint = AppColors.Sky, modifier = Modifier.size(18.dp))
                            }
                        }
                        Text(session.cityNameFa, fontSize = 11.sp, color = AppColors.Muted)
                    }
                }
                if (session.weatherForecastLine.isNotBlank()) {
                    Text(
                        "گزارش تا فردا شب: ${session.weatherForecastLine}",
                        fontSize = 11.sp,
                        color = AppColors.Text,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(AppColors.Soft)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                // Compact prayer times strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    PrayerSlot.entries.forEach { slot ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(AppColors.Soft)
                                .padding(vertical = 6.dp)
                        ) {
                            Text(slot.labelFa, fontSize = 10.sp, color = AppColors.Muted)
                            Text(
                                DailyPrayerTimes.formatFa(todayPrayers.timeFor(slot)),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = AppColors.Text
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenReligiousDues,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("💰 سال خمسی و زکات", fontSize = 11.sp, color = AppColors.Amber)
                    }
                    OutlinedButton(
                        onClick = onPreviewGreeting,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("✨ کارت تبریک امروز", fontSize = 11.sp, color = AppColors.Rose)
                    }
                }
            }
        }

        // Interactive Shamsi Month Calendar Grid
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppColors.Card)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(18.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (viewMonth == 1) {
                            viewMonth = 12; viewYear -= 1
                        } else viewMonth -= 1
                    }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "ماه قبل", tint = AppColors.Text)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            "${PersianDateUtil.jalaliMonths[viewMonth - 1]} ${PersianDateUtil.toFaDigits(viewYear)}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.Text
                        )
                        if (viewYear != todayTriple.jalali.year || viewMonth != todayTriple.jalali.month || selectedDate != todayLocal) {
                            Text(
                                "بازگشت به امروز",
                                fontSize = 11.sp,
                                color = AppColors.Rose,
                                modifier = Modifier.clickable {
                                    viewYear = todayTriple.jalali.year
                                    viewMonth = todayTriple.jalali.month
                                    selectedDate = todayLocal
                                }
                            )
                        }
                    }
                    IconButton(onClick = {
                        if (viewMonth == 12) {
                            viewMonth = 1; viewYear += 1
                        } else viewMonth += 1
                    }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "ماه بعد", tint = AppColors.Text)
                    }
                }

                // Weekday Header
                Row(modifier = Modifier.fillMaxWidth()) {
                    PersianDateUtil.weekdaysShort.forEachIndexed { idx, w ->
                        Text(
                            text = w,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (idx == 6) AppColors.Red else AppColors.Muted
                        )
                    }
                }

                // Grid Rows
                val totalCells = leadingBlanks + monthTriples.size
                val rows = (totalCells + 6) / 7
                for (r in 0 until rows) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (c in 0 until 7) {
                            val cellIdx = r * 7 + c
                            val dayIdx = cellIdx - leadingBlanks
                            if (dayIdx !in monthTriples.indices) {
                                Spacer(modifier = Modifier.weight(1f).height(52.dp))
                            } else {
                                val cell = monthTriples[dayIdx]
                                val isSelected = cell.localDate == selectedDate
                                val isToday = cell.localDate == todayLocal
                                val pEvents = CalendarStatusService.matchingPersonalEvents(cell, personalEvents)
                                val official = PersianDateUtil.occasionsFor(cell)
                                val isHoliday = official.any { it.isHoliday } || c == 6
                                val eventColor = pEvents.firstOrNull()?.let { parseHexColor(it.colorHex) }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> AppColors.Rose.copy(alpha = 0.22f)
                                                eventColor != null -> eventColor.copy(alpha = 0.14f)
                                                else -> AppColors.Soft
                                            }
                                        )
                                        .border(
                                            width = if (isSelected || isToday || eventColor != null) 1.5.dp else 0.5.dp,
                                            color = when {
                                                isSelected -> AppColors.Rose
                                                eventColor != null -> eventColor
                                                isToday -> AppColors.Sky
                                                else -> AppColors.Border
                                            },
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { selectedDate = cell.localDate }
                                        .padding(vertical = 3.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        PersianDateUtil.toFaDigits(cell.jalali.day),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isHoliday) AppColors.Red else AppColors.Text
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (pEvents.isNotEmpty()) {
                                            pEvents.take(3).forEach { ev ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(5.dp)
                                                        .clip(CircleShape)
                                                        .background(parseHexColor(ev.colorHex))
                                                )
                                            }
                                        }
                                        if (official.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(AppColors.Amber)
                                            )
                                        }
                                    }
                                    Text(
                                        "${PersianDateUtil.toFaDigits(cell.hijri.day)}/${cell.gregorian.day}",
                                        fontSize = 8.sp,
                                        color = AppColors.Muted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }

        // Selected Day Details + Occasions + Add Personal Event
        item {
            val official = PersianDateUtil.occasionsFor(selectedTriple)
            val personal = CalendarStatusService.matchingPersonalEvents(selectedTriple, personalEvents)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AppColors.Card)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(selectedTriple.jalali.formattedFull(), fontWeight = FontWeight.Bold, color = AppColors.Text)
                        Text(
                            "قمری: ${selectedTriple.hijri.formattedFull()}  |  میلادی: ${selectedTriple.gregorian.formattedFull()}",
                            fontSize = 11.sp,
                            color = AppColors.Muted
                        )
                    }
                    Button(
                        onClick = { showAddEventDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Rose),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, tint = AppColors.Bg, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("ثبت مناسبت", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppColors.Bg)
                    }
                }

                if (official.isEmpty() && personal.isEmpty()) {
                    Text("مناسبتی برای این روز ثبت نشده است.", fontSize = 12.sp, color = AppColors.Muted)
                }

                personal.forEach { ev ->
                    val evColor = parseHexColor(ev.colorHex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(evColor.copy(alpha = 0.14f))
                            .border(1.dp, evColor, RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(evColor))
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(ev.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
                                val calLabel = when (ev.calendarType) {
                                    "hijri" -> "مبنای قمری"
                                    "gregorian" -> "مبنای میلادی"
                                    else -> "مبنای شمسی"
                                }
                                val yearSpan = ev.eventYear?.let { baseY ->
                                    val curY = when (ev.calendarType) {
                                        "hijri" -> selectedTriple.hijri.year
                                        "gregorian" -> selectedTriple.gregorian.year
                                        else -> selectedTriple.jalali.year
                                    }
                                    val diff = curY - baseY
                                    if (diff > 0) " • ${PersianDateUtil.toFaDigits(diff)} سالگی" else ""
                                } ?: ""
                                Text("$calLabel$yearSpan", fontSize = 10.sp, color = AppColors.Muted)
                            }
                        }
                        IconButton(onClick = { onDeletePersonalEvent(ev.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = AppColors.Muted, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                official.forEach { occ ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.Soft)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (occ.isHoliday) AppColors.Red else AppColors.Amber)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            occ.title,
                            fontSize = 12.sp,
                            color = if (occ.isHoliday) AppColors.Red else AppColors.Text,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showAddEventDialog) {
        AddPersonalEventDialog(
            triple = selectedTriple,
            onDismiss = { showAddEventDialog = false },
            onConfirm = { title, cat, calType, month, day, year, colorHex, recurring, notify ->
                onAddPersonalEvent(title, cat, calType, month, day, year, colorHex, recurring, notify)
                showAddEventDialog = false
            }
        )
    }
}

@Composable
private fun AddPersonalEventDialog(
    triple: TripleDateInfo,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, Int, Int, Int?, String, Boolean, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("birthday") }
    var calendarType by remember { mutableStateOf("jalali") }
    var selectedColor by remember { mutableStateOf(EventColorSwatches.first()) }
    var isRecurring by remember { mutableStateOf(true) }
    var notifyEnabled by remember { mutableStateOf(true) }
    var baseYearText by remember { mutableStateOf("") }

    val categories = listOf(
        "birthday" to "تولد",
        "marriage" to "سالگرد ازدواج",
        "acquaintance" to "سالگرد آشنایی",
        "memorial" to "وفات",
        "custom" to "سایر"
    )
    val calendars = listOf("jalali" to "شمسی", "hijri" to "قمری", "gregorian" to "میلادی")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AppColors.Card,
        title = { Text("ثبت مناسبت شخصی", fontWeight = FontWeight.Bold, color = AppColors.Text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان (مثلاً تولد مادر)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("دسته‌بندی", fontSize = 11.sp, color = AppColors.Muted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.take(3).forEach { (id, lbl) ->
                        FilterChip(
                            selected = category == id,
                            onClick = { category = id },
                            label = { Text(lbl, fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.drop(3).forEach { (id, lbl) ->
                        FilterChip(
                            selected = category == id,
                            onClick = { category = id },
                            label = { Text(lbl, fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Text("مبنای تقویم یادآوری", fontSize = 11.sp, color = AppColors.Muted)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    calendars.forEach { (id, lbl) ->
                        FilterChip(
                            selected = calendarType == id,
                            onClick = { calendarType = id },
                            label = { Text(lbl, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = baseYearText,
                    onValueChange = { baseYearText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("سال مبدأ (اختیاری برای محاسبهٔ سن/سالگرد)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("رنگ روز و اعلان", fontSize = 11.sp, color = AppColors.Muted)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    EventColorSwatches.forEach { hex ->
                        val c = parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selectedColor == hex) 2.5.dp else 0.dp,
                                    color = Color.White,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تکرار سالانه", fontSize = 12.sp, color = AppColors.Text)
                    Switch(checked = isRecurring, onCheckedChange = { isRecurring = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("اعلان یادآور در روز مناسبت", fontSize = 12.sp, color = AppColors.Text)
                    Switch(checked = notifyEnabled, onCheckedChange = { notifyEnabled = it })
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank(),
                onClick = {
                    val (m, d, y) = when (calendarType) {
                        "hijri" -> Triple(triple.hijri.month, triple.hijri.day, triple.hijri.year)
                        "gregorian" -> Triple(triple.gregorian.month, triple.gregorian.day, triple.gregorian.year)
                        else -> Triple(triple.jalali.month, triple.jalali.day, triple.jalali.year)
                    }
                    val yr = baseYearText.toIntOrNull() ?: if (!isRecurring) y else null
                    onConfirm(title, category, calendarType, m, d, yr, selectedColor, isRecurring, notifyEnabled)
                },
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.Rose)
            ) {
                Text("ذخیره", color = AppColors.Bg, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("لغو", color = AppColors.Muted) }
        }
    )
}
