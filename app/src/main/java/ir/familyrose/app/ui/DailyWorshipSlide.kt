package ir.familyrose.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.data.local.*
import ir.familyrose.app.util.DailyPrayerTimes
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerSlot
import ir.familyrose.app.util.PrayerTimeCalculator

@Composable
fun DailyWorshipSlide(
    session: UserSession,
    totalLoggedPrayers: Int = 0,
    onTimeLoggedPrayers: Int = 0,
    recentPrayerLogs: List<PrayerLogEntity> = emptyList(),
    onUpdateLifetimeBaseline: (Int) -> Unit = {},
    onUpdateQadaInitial: (Int) -> Unit = {},
    tasks: List<TaskEntity>,
    prayerLogs: List<PrayerLogEntity>,
    dayMode: WorshipDayModeEntity?,
    qadaBank: List<QadaBankEntity>,
    fasting: FastingLogEntity?,
    chellehs: List<ChellehEntity>,
    chellehItems: List<ChellehItemEntity>,
    chellehLogs: List<ChellehLogEntity>,
    allChellehLogs: List<ChellehLogEntity> = chellehLogs,
    onAddTask: (String) -> Unit,
    onToggleTask: (TaskEntity) -> Unit,
    onSetPrayerStatus: (PrayerSlot, String) -> Unit,
    onSetDayMode: (String) -> Unit,
    onAdjustQada: (PrayerSlot, Int) -> Unit,
    onFullQadaDay: () -> Unit,
    onSetFasting: (String) -> Unit,
    onAddChelleh: (String, String, List<String>) -> Unit,
    onDeleteChelleh: (String) -> Unit = {},
    onToggleChellehItem: (String, String) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) } // 0=Prayers & Tasks, 1=Chellehs, 2=Qada & Fasting, 3=Tasbih
    val todayLocal = remember { PersianDateUtil.todayLocal() }
    val todayIso = remember(todayLocal) { PersianDateUtil.todayIso() }
    val prayerTimes = remember(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes) {
        PrayerTimeCalculator.calculate(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 86.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Internal Sub-Slides Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(AppColors.Card)
                .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val subTabs = listOf("نماز و کارها", "چله‌ها", "قضا و روزه", "تسبیح")
            subTabs.forEachIndexed { idx, label ->
                val active = subTab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) AppColors.Rose else Color.Transparent)
                        .clickable { subTab = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        fontSize = 11.sp,
                        maxLines = 1,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) AppColors.Bg else AppColors.Text
                    )
                }
            }
        }

        when (subTab) {
            0 -> PrayersAndTasksSubSlide(
                session = session,
                totalLoggedPrayers = totalLoggedPrayers,
                onTimeLoggedPrayers = onTimeLoggedPrayers,
                recentPrayerLogs = recentPrayerLogs,
                onUpdateLifetimeBaseline = onUpdateLifetimeBaseline,
                todayIso = todayIso,
                prayerTimes = prayerTimes,
                prayerLogs = prayerLogs,
                dayMode = dayMode?.dayMode ?: "normal",
                tasks = tasks,
                onSetDayMode = onSetDayMode,
                onSetPrayerStatus = onSetPrayerStatus,
                onAddTask = onAddTask,
                onToggleTask = onToggleTask
            )
            1 -> ChellehsSubSlide(
                todayIso = todayIso,
                chellehs = chellehs,
                items = chellehItems,
                logs = chellehLogs,
                allLogs = allChellehLogs,
                onAddChelleh = onAddChelleh,
                onDeleteChelleh = onDeleteChelleh,
                onToggleItem = onToggleChellehItem
            )
            2 -> QadaAndFastingSubSlide(
                qadaBank = qadaBank,
                qadaInitialTotal = session.qadaInitialTotal,
                onUpdateQadaInitial = onUpdateQadaInitial,
                fastingType = fasting?.fastType ?: "none",
                onAdjustQada = onAdjustQada,
                onFullQadaDay = onFullQadaDay,
                onSetFasting = onSetFasting
            )
            3 -> TasbihWebView(
                themeMode = if (session.isDarkMode) "glass" else "light",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PrayersAndTasksSubSlide(
    session: UserSession,
    totalLoggedPrayers: Int,
    onTimeLoggedPrayers: Int,
    recentPrayerLogs: List<PrayerLogEntity>,
    onUpdateLifetimeBaseline: (Int) -> Unit,
    todayIso: String,
    prayerTimes: DailyPrayerTimes,
    prayerLogs: List<PrayerLogEntity>,
    dayMode: String,
    tasks: List<TaskEntity>,
    onSetDayMode: (String) -> Unit,
    onSetPrayerStatus: (PrayerSlot, String) -> Unit,
    onAddTask: (String) -> Unit,
    onToggleTask: (TaskEntity) -> Unit
) {
    var newTaskTitle by remember { mutableStateOf("") }
    val modes = buildList {
        add("normal" to "عادی")
        add("travel" to "سفر (شکسته)")
        if (session.gender == "female") add("excused" to "معذورم")
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            PrayerConstellationCard(
                todayLogs = prayerLogs,
                recentLogs = recentPrayerLogs,
                onQuickTapSlot = { slot ->
                    val current = prayerLogs.firstOrNull { it.prayerName == slot.key }?.status
                    val next = if (current == "on_time") "completed" else "on_time"
                    onSetPrayerStatus(slot, next)
                }
            )
        }
        item {
            LifetimePrayerJarCard(
                totalLogged = totalLoggedPrayers,
                onTimeLogged = onTimeLoggedPrayers,
                baselineCount = session.lifetimePrayersBaseline,
                onUpdateBaseline = onUpdateLifetimeBaseline
            )
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                modes.forEach { (id, lbl) ->
                    val active = dayMode == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) AppColors.Rose.copy(alpha = 0.22f) else AppColors.Card)
                            .border(1.dp, if (active) AppColors.Rose else AppColors.Border, RoundedCornerShape(12.dp))
                            .clickable { onSetDayMode(id) }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (active) AppColors.Rose else AppColors.Text)
                    }
                }
            }
        }

        items(PrayerSlot.entries) { slot ->
            val log = prayerLogs.firstOrNull { it.prayerName == slot.key }
            val status = log?.status
            val timeStr = DailyPrayerTimes.formatFa(prayerTimes.timeFor(slot))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.Card)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("نماز ${slot.labelFa}", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppColors.Text)
                    Text("اذان ${session.cityNameFa}: $timeStr", fontSize = 11.sp, color = AppColors.Muted)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusChip("ادا", status == "completed" || status == "on_time", AppColors.Green) {
                        onSetPrayerStatus(slot, "completed")
                    }
                    StatusChip("قضا", status == "qada", AppColors.Amber) {
                        onSetPrayerStatus(slot, "qada")
                    }
                    StatusChip("نخوانده", status == "missed", AppColors.Red) {
                        onSetPrayerStatus(slot, "missed")
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("کارهای روزمره", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newTaskTitle,
                    onValueChange = { newTaskTitle = it },
                    placeholder = { Text("کار روزمره جدید...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        onAddTask(newTaskTitle)
                        newTaskTitle = ""
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Rose)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "افزودن", tint = AppColors.Bg)
                }
            }
        }

        items(tasks, key = { it.id }) { task ->
            val done = task.completedOnDate == todayIso
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(AppColors.Card)
                    .border(1.dp, if (task.isDirty) AppColors.Amber else AppColors.Border, RoundedCornerShape(14.dp))
                    .clickable { onToggleTask(task) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = null,
                    tint = if (done) AppColors.Green else AppColors.Muted
                )
                Spacer(Modifier.width(10.dp))
                Text(task.title, color = AppColors.Text, fontSize = 14.sp, modifier = Modifier.weight(1f))
                if (task.isDirty) Text("آفلاین", fontSize = 10.sp, color = AppColors.Amber)
            }
        }
    }
}

@Composable
private fun StatusChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else AppColors.Soft)
            .border(1.dp, if (selected) accent else AppColors.Border, RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (selected) accent else AppColors.Muted)
    }
}

@Composable
private fun ChellehsSubSlide(
    todayIso: String,
    chellehs: List<ChellehEntity>,
    items: List<ChellehItemEntity>,
    logs: List<ChellehLogEntity>,
    allLogs: List<ChellehLogEntity>,
    onAddChelleh: (String, String, List<String>) -> Unit,
    onDeleteChelleh: (String) -> Unit,
    onToggleItem: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var cType by remember { mutableStateOf("do") }
    var linesText by remember { mutableStateOf("") }
    var feedbackMsg by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // message to isError
    var pendingDelete by remember { mutableStateOf<ChellehEntity?>(null) }
    val checkedItemIds = remember(logs) { logs.map { it.itemId }.toSet() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppColors.Card)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("برداشتن چلهٔ ۴۰ روزه جدید", fontWeight = FontWeight.Bold, color = AppColors.Text)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = cType == "do",
                        onClick = { cType = "do" },
                        label = { Text("انجام‌دادنی ✨") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = cType == "avoid",
                        onClick = { cType = "avoid" },
                        label = { Text("ترک‌کردنی 🛡️") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = {
                        title = it
                        if (feedbackMsg?.second == true) feedbackMsg = null
                    },
                    label = { Text("عنوان چله (مثلاً ترک غیبت یا نماز شب)") },
                    singleLine = true,
                    isError = feedbackMsg?.second == true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = linesText,
                    onValueChange = { linesText = it },
                    label = { Text("موارد روزانه — اختیاری (هر مورد در یک خط)") },
                    placeholder = { Text("اگر خالی بگذارید، خود عنوان چله ثبت می‌شود", fontSize = 11.sp) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                feedbackMsg?.let { (msg, isErr) ->
                    Text(
                        msg,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isErr) AppColors.Red else AppColors.Green
                    )
                }
                Button(
                    onClick = {
                        val cleanTitle = title.trim()
                        if (cleanTitle.isEmpty()) {
                            feedbackMsg = "لطفاً اول عنوان چله را بنویسید." to true
                        } else {
                            val parsed = linesText.lines().map { it.trim() }.filter { it.isNotEmpty() }
                            val finalItems = if (parsed.isEmpty()) listOf(cleanTitle) else parsed
                            onAddChelleh(cleanTitle, cType, finalItems)
                            feedbackMsg = "چلهٔ «$cleanTitle» با موفقیت شروع شد ✨" to false
                            title = ""
                            linesText = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Rose),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("شروع چله ۴۰ روزه", color = AppColors.Bg, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (chellehs.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppColors.Card)
                        .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
                        .padding(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "هنوز چله‌ای ثبت نکرده‌اید؛ از کادر بالا اولین چلهٔ ۴۰ روزهٔ خودتان را شروع کنید.",
                        fontSize = 12.sp,
                        color = AppColors.Muted
                    )
                }
            }
        }

        items(chellehs, key = { it.id }) { ch ->
            val chItems = items.filter { it.chellehId == ch.id }
            val dayNum = (PersianDateUtil.daysBetween(ch.startDate, todayIso) + 1).coerceIn(1, ch.durationDays)
            val completedDays = allLogs.filter { it.chellehId == ch.id }.map { it.logDate }.distinct().size
            val progress = (completedDays.toFloat() / ch.durationDays.coerceAtLeast(1)).coerceIn(0f, 1f)
            val accent = if (ch.chellehType == "avoid") AppColors.Rose else AppColors.Green

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppColors.Card)
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(ch.title, fontWeight = FontWeight.Bold, color = AppColors.Text)
                        Text(
                            "${if (ch.chellehType == "avoid") "ترک‌کردنی" else "انجام‌دادنی"} • روز ${PersianDateUtil.toFaDigits(dayNum)}/${PersianDateUtil.toFaDigits(ch.durationDays)} • ${PersianDateUtil.toFaDigits(completedDays)} روز موفق",
                            fontSize = 11.sp,
                            color = accent
                        )
                    }
                    IconButton(onClick = { pendingDelete = ch }, modifier = Modifier.size(30.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف چله", tint = AppColors.Muted, modifier = Modifier.size(18.dp))
                    }
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(99.dp)),
                    color = accent,
                    trackColor = AppColors.Soft
                )
                chItems.forEach { item ->
                    val checked = item.id in checkedItemIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (checked) accent.copy(alpha = 0.16f) else AppColors.Soft)
                            .border(1.dp, if (checked) accent else Color.Transparent, RoundedCornerShape(10.dp))
                            .clickable { onToggleItem(ch.id, item.id) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = null,
                            tint = if (checked) accent else AppColors.Muted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(item.title, fontSize = 13.sp, color = AppColors.Text)
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = AppColors.Card,
            title = { Text("حذف چله؟", color = AppColors.Text, fontWeight = FontWeight.Bold) },
            text = { Text("چلهٔ «${target.title}» و تمام تیک‌های آن حذف می‌شوند.", color = AppColors.Muted, fontSize = 12.sp) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteChelleh(target.id)
                    pendingDelete = null
                }) { Text("بله، حذف شود", color = AppColors.Red, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("انصراف", color = AppColors.Muted) }
            }
        )
    }
}

@Composable
private fun QadaAndFastingSubSlide(
    qadaBank: List<QadaBankEntity>,
    qadaInitialTotal: Int,
    onUpdateQadaInitial: (Int) -> Unit,
    fastingType: String,
    onAdjustQada: (PrayerSlot, Int) -> Unit,
    onFullQadaDay: () -> Unit,
    onSetFasting: (String) -> Unit
) {
    val totalQada = qadaBank.sumOf { it.remainingCount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        item {
            QadaEmptyingVesselCard(
                remainingTotal = totalQada,
                initialTotal = qadaInitialTotal,
                onUpdateInitial = onUpdateQadaInitial
            )
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppColors.Card)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("روزهٔ امروز", fontWeight = FontWeight.Bold, color = AppColors.Text)
                val fastOptions = listOf(
                    "none" to "ندارم",
                    "wajib" to "واجب",
                    "mustahab" to "مستحب",
                    "qada" to "قضا"
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    fastOptions.forEach { (id, lbl) ->
                        val active = fastingType == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) AppColors.Rose.copy(alpha = 0.22f) else AppColors.Soft)
                                .border(1.dp, if (active) AppColors.Rose else AppColors.Border, RoundedCornerShape(10.dp))
                                .clickable { onSetFasting(id) }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (active) AppColors.Rose else AppColors.Text)
                        }
                    }
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AppColors.Card)
                    .border(1.dp, AppColors.Border, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("بانک نمازهای قضا", fontWeight = FontWeight.Bold, color = AppColors.Text)
                    Text("جمع: ${PersianDateUtil.toFaDigits(totalQada)}", fontSize = 12.sp, color = AppColors.Rose)
                }

                Button(
                    onClick = onFullQadaDay,
                    enabled = totalQada > 0,
                    colors = ButtonDefaults.buttonColors(containerColor = AppColors.Rose),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("یک روز کامل قضا خواندم (-۵ رکعت‌دور)", color = AppColors.Bg, fontWeight = FontWeight.Bold)
                }

                PrayerSlot.entries.forEach { slot ->
                    val count = qadaBank.firstOrNull { it.prayerName == slot.key }?.remainingCount ?: 0
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.Soft)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("قضای ${slot.labelFa}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AppColors.Text)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onAdjustQada(slot, -1) },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(34.dp)
                            ) { Text("-") }
                            Text(
                                PersianDateUtil.toFaDigits(count),
                                fontWeight = FontWeight.Bold,
                                color = AppColors.Text,
                                modifier = Modifier.widthIn(min = 28.dp)
                            )
                            OutlinedButton(
                                onClick = { onAdjustQada(slot, 1) },
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(34.dp)
                            ) { Text("+") }
                        }
                    }
                }
            }
        }
    }
}
