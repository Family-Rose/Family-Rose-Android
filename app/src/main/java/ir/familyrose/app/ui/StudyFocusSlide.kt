package ir.familyrose.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.data.local.SessionPrefs
import ir.familyrose.app.data.local.UserSession
import ir.familyrose.app.service.StudyAmbientManager
import ir.familyrose.app.util.AmbientCategory
import ir.familyrose.app.util.AmbientSoundDef
import ir.familyrose.app.util.AudioCatalog
import ir.familyrose.app.util.PersianDateUtil
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SavedAmbientPlaylist(
    val id: String,
    val name: String,
    val levels: Map<String, Float>
)

private val mixJson = Json { ignoreUnknownKeys = true }

@Composable
fun StudyFocusSlide(
    session: UserSession,
    sessionPrefs: SessionPrefs
) {
    val context = LocalContext.current
    val palette = LocalRosePalette.current
    val levels by StudyAmbientManager.levels.collectAsState()
    val timer by StudyAmbientManager.timer.collectAsState()

    LaunchedEffect(session.studyWorkMinutes, session.studyBreakMinutes) {
        StudyAmbientManager.syncDurationsFromPrefs(context)
    }

    var subTab by remember { mutableIntStateOf(0) } // 0=Sounds, 1=Playlists
    var selectedCategory by remember { mutableStateOf(AmbientCategory.ALL) }
    var showSaveMixDialog by remember { mutableStateOf(false) }
    var newMixName by remember { mutableStateOf("") }

    val savedPlaylists = remember(session.savedMixesJson) {
        runCatching { mixJson.decodeFromString<List<SavedAmbientPlaylist>>(session.savedMixesJson) }
            .getOrDefault(emptyList())
    }

    val filteredSounds = remember(selectedCategory) {
        if (selectedCategory == AmbientCategory.ALL) AudioCatalog.ambientSounds
        else AudioCatalog.ambientSounds.filter { it.category == selectedCategory }
    }

    val todayIso = remember { PersianDateUtil.todayIso() }
    val todayMinutes = if (session.studyTodayDate == todayIso) session.studyTodayMinutes else 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp)
    ) {
        // Focus / Pomodoro Timer Card
        item {
            GlisseCard(isChrome = true, paddingDp = 14.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            if (timer.isBreak) "زمان استراحت" else "حالت مطالعه و تمرکز",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.text
                        )
                        Text(
                            "مطالعه امروز: ${PersianDateUtil.toFaDigits(todayMinutes)} دقیقه",
                            fontSize = 11.sp,
                            color = Color(0xFF2DD4BF)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            Triple("۱۵/۵", 15, 5),
                            Triple("۲۵/۵", 25, 5),
                            Triple("۵۰/۱۰", 50, 10)
                        ).forEach { (lbl, w, b) ->
                            val active = timer.workMinutes == w && timer.breakMinutes == b
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) Color(0xFF14B8A6).copy(alpha = 0.25f) else palette.soft)
                                    .border(
                                        1.dp,
                                        if (active) Color(0xFF14B8A6) else palette.border,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { StudyAmbientManager.setDurations(context, w, b) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(lbl, fontSize = 10.sp, color = palette.text, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val progress = if (timer.totalSec > 0) timer.remainingSec.toFloat() / timer.totalSec.toFloat() else 1f
                    Box(modifier = Modifier.size(92.dp), contentAlignment = Alignment.Center) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = palette.border,
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = if (timer.isBreak) palette.amber else Color(0xFF14B8A6),
                                startAngle = -90f,
                                sweepAngle = 360f * progress,
                                useCenter = false,
                                style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        val m = timer.remainingSec / 60
                        val s = timer.remainingSec % 60
                        Text(
                            PersianDateUtil.toFaDigits("%02d:%02d".format(m, s)),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.text
                        )
                    }

                    Spacer(Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    if (timer.isRunning) StudyAmbientManager.pauseTimer(context)
                                    else StudyAmbientManager.startTimer(context)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF14B8A6)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    if (timer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color(0xFF042F2E),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    if (timer.isRunning) "مکث" else "شروع",
                                    color = Color(0xFF042F2E),
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                            OutlinedButton(
                                onClick = { StudyAmbientManager.resetTimer(context, switchBreak = null) },
                                contentPadding = PaddingValues(horizontal = 10.dp)
                            ) {
                                Icon(Icons.Rounded.Replay, contentDescription = "ریست", tint = palette.text, modifier = Modifier.size(18.dp))
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = !timer.isBreak,
                                onClick = { StudyAmbientManager.resetTimer(context, switchBreak = false) },
                                label = { Text("تمرکز", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                            FilterChip(
                                selected = timer.isBreak,
                                onClick = { StudyAmbientManager.resetTimer(context, switchBreak = true) },
                                label = { Text("استراحت", fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Sounds / Playlists Tabs + Active Controls
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.soft)
                        .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0 to "صداهای محیطی", 1 to "پلی‌لیست‌ها").forEach { (idx, lbl) ->
                        val active = subTab == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0xFF14B8A6) else Color.Transparent)
                                .clickable { subTab = idx }
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                lbl,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (active) Color(0xFF042F2E) else palette.text
                            )
                        }
                    }
                }

                if (levels.isNotEmpty()) {
                    Spacer(Modifier.width(8.dp))
                    IconButton(
                        onClick = { showSaveMixDialog = true },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF14B8A6).copy(alpha = 0.2f))
                    ) {
                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = "ذخیره میکس", tint = Color(0xFF2DD4BF), modifier = Modifier.size(18.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(
                        onClick = { StudyAmbientManager.stopAllSounds(context) },
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.red.copy(alpha = 0.2f))
                    ) {
                        Icon(Icons.Rounded.VolumeOff, contentDescription = "توقف صداها", tint = palette.red, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        if (subTab == 0) {
            // Category Filter Chips (Moodist style with counts)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("فیلتر صداها", fontSize = 11.sp, color = palette.muted, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AmbientCategory.entries.forEach { cat ->
                            val count = if (cat == AmbientCategory.ALL) AudioCatalog.ambientSounds.size
                            else AudioCatalog.ambientSounds.count { it.category == cat }
                            val selected = selectedCategory == cat
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) Color(0xFF14B8A6).copy(alpha = 0.22f) else palette.card)
                                    .border(
                                        1.dp,
                                        if (selected) Color(0xFF14B8A6) else palette.border,
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable { selectedCategory = cat }
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(cat.labelFa, fontSize = 11.sp, color = palette.text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (selected) Color(0xFF14B8A6) else palette.soft)
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        PersianDateUtil.toFaDigits(count),
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (selected) Color(0xFF042F2E) else palette.muted
                                    )
                                }
                            }
                        }
                    }

                    // Quick Mixes Row (Moodist style)
                    Text("میکس‌های سریع", fontSize = 11.sp, color = palette.muted, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AudioCatalog.quickMixes.forEach { mix ->
                            val active = mix.levels.keys.all { (levels[it] ?: 0f) > 0.05f } && levels.size == mix.levels.size
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) Color(0xFF14B8A6).copy(alpha = 0.25f) else palette.card)
                                    .border(1.dp, if (active) Color(0xFF14B8A6) else palette.border, RoundedCornerShape(14.dp))
                                    .clickable {
                                        if (active) StudyAmbientManager.stopAllSounds(context)
                                        else StudyAmbientManager.applyMix(context, mix.levels)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(mix.titleFa, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = palette.text)
                                Text(
                                    PersianDateUtil.toFaDigits(mix.levels.size),
                                    fontSize = 10.sp,
                                    color = Color(0xFF2DD4BF)
                                )
                            }
                        }
                    }
                }
            }

            // 2-Column Sound Mixer Grid
            val rows = filteredSounds.chunked(2)
            items(rows.size) { rowIndex ->
                val pair = rows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { sound ->
                        val vol = levels[sound.id] ?: 0f
                        AmbientSoundCard(
                            sound = sound,
                            volume = vol,
                            onToggle = {
                                val next = if (vol > 0.02f) 0f else 0.48f
                                StudyAmbientManager.setSoundVolume(context, sound.id, next)
                            },
                            onVolumeChange = { v ->
                                StudyAmbientManager.setSoundVolume(context, sound.id, v)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        } else {
            // Playlists Tab
            item {
                GlisseCard(paddingDp = 12.dp) {
                    Text("میکس‌های آماده", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                    Spacer(Modifier.height(8.dp))
                    AudioCatalog.quickMixes.forEach { mix ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(palette.soft)
                                .clickable { StudyAmbientManager.applyMix(context, mix.levels) }
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mix.titleFa, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.text)
                                Text(mix.subtitleFa, fontSize = 10.sp, color = palette.muted)
                            }
                            Icon(Icons.Rounded.PlayCircle, contentDescription = "پخش", tint = Color(0xFF2DD4BF))
                        }
                    }
                }
            }

            item {
                GlisseCard(paddingDp = 12.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("پلی‌لیست‌های شخصی شما", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                        if (levels.isNotEmpty()) {
                            TextButton(onClick = { showSaveMixDialog = true }) {
                                Text("+ ذخیره میکس فعلی", fontSize = 11.sp, color = Color(0xFF2DD4BF))
                            }
                        }
                    }
                    if (savedPlaylists.isEmpty()) {
                        Text(
                            "از تب «صداها» چند صدا را با هم ترکیب کنید و دکمه ذخیره را بزنید.",
                            fontSize = 11.sp,
                            color = palette.muted
                        )
                    } else {
                        savedPlaylists.forEach { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.soft)
                                    .clickable { StudyAmbientManager.applyMix(context, pl.levels) }
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pl.name, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.text)
                                    Text(
                                        "${PersianDateUtil.toFaDigits(pl.levels.size)} صدا",
                                        fontSize = 10.sp,
                                        color = Color(0xFF2DD4BF)
                                    )
                                }
                                Row {
                                    IconButton(onClick = { StudyAmbientManager.applyMix(context, pl.levels) }) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "پخش", tint = Color(0xFF2DD4BF))
                                    }
                                    IconButton(onClick = {
                                        val updated = savedPlaylists.filterNot { it.id == pl.id }
                                        sessionPrefs.setSavedMixesJson(mixJson.encodeToString(updated))
                                    }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = palette.red)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSaveMixDialog) {
        AlertDialog(
            onDismissRequest = { showSaveMixDialog = false },
            containerColor = if (palette.isDark) Color(0xFF141824) else Color(0xFFF9FAFD),
            title = { Text("ذخیرهٔ میکس صدای فعلی", fontWeight = FontWeight.Bold, color = palette.text) },
            text = {
                OutlinedTextField(
                    value = newMixName,
                    onValueChange = { newMixName = it },
                    label = { Text("نام پلی‌لیست (مثلاً مطالعه شب)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newMixName.isNotBlank() && levels.isNotEmpty()) {
                            val item = SavedAmbientPlaylist(
                                id = System.currentTimeMillis().toString(),
                                name = newMixName.trim(),
                                levels = levels
                            )
                            sessionPrefs.setSavedMixesJson(mixJson.encodeToString(savedPlaylists + item))
                            newMixName = ""
                            showSaveMixDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF14B8A6))
                ) { Text("ذخیره", color = Color(0xFF042F2E), fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showSaveMixDialog = false }) { Text("لغو") }
            }
        )
    }
}

@Composable
private fun AmbientSoundCard(
    sound: AmbientSoundDef,
    volume: Float,
    onToggle: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalRosePalette.current
    val active = volume > 0.02f
    val activeTeal = Color(0xFF2DD4BF)
    val shape = RoundedCornerShape(palette.cornerBaseDp.dp)

    Column(
        modifier = modifier
            .clip(shape)
            .background(if (active) activeTeal.copy(alpha = 0.14f) else palette.card)
            .border(
                width = if (active) 1.3.dp else 0.9.dp,
                color = if (active) activeTeal else palette.border,
                shape = shape
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = soundIconFor(sound.iconKey),
            contentDescription = sound.titleFa,
            tint = if (active) activeTeal else palette.text.copy(alpha = 0.78f),
            modifier = Modifier.size(26.dp)
        )
        Text(
            sound.titleFa,
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            color = palette.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Slider(
            value = volume,
            onValueChange = onVolumeChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = if (active) activeTeal else palette.muted,
                activeTrackColor = activeTeal,
                inactiveTrackColor = palette.border
            ),
            modifier = Modifier.height(26.dp)
        )
    }
}

private fun soundIconFor(key: String): ImageVector = when (key) {
    "rain", "rain_window" -> Icons.Rounded.WaterDrop
    "thunder" -> Icons.Rounded.Thunderstorm
    "waves", "river", "waterfall" -> Icons.Rounded.Waves
    "birds" -> Icons.Rounded.FlutterDash
    "forest" -> Icons.Rounded.Park
    "wind" -> Icons.Rounded.Air
    "campfire" -> Icons.Rounded.LocalFireDepartment
    "clock" -> Icons.Rounded.Schedule
    "keyboard" -> Icons.Rounded.Keyboard
    "night", "crickets" -> Icons.Rounded.NightsStay
    "cafe" -> Icons.Rounded.LocalCafe
    "library" -> Icons.Rounded.MenuBook
    "road" -> Icons.Rounded.DirectionsCar
    "train" -> Icons.Rounded.Train
    "noise_brown", "noise_pink" -> Icons.Rounded.GraphicEq
    "alpha" -> Icons.Rounded.Psychology
    "bowl" -> Icons.Rounded.SelfImprovement
    else -> Icons.Rounded.MusicNote
}
