package ir.familyrose.app.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import ir.familyrose.app.data.remote.WeatherApi
import ir.familyrose.app.service.AdhanAudioPlayer
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.util.AdhanTrack
import ir.familyrose.app.util.CityCatalog
import ir.familyrose.app.util.CityInfo
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerSlot
import kotlinx.coroutines.launch

@Composable
fun SettingsDialog(
    session: UserSession,
    sessionPrefs: SessionPrefs,
    weatherApi: WeatherApi,
    onSelectCity: (CityInfo) -> Unit,
    onOpenThemeStudio: () -> Unit,
    onOpen3DStudio: () -> Unit = {},
    onOpenAccount: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalRosePalette.current
    val isPlaying by AdhanAudioPlayer.isPlaying.collectAsState()
    var playingTrackId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(isPlaying) { if (!isPlaying) playingTrackId = null }

    var cityQuery by remember { mutableStateOf("") }
    var onlineCities by remember { mutableStateOf<List<CityInfo>>(emptyList()) }

    val ringtonePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            sessionPrefs.setAdhanRingtoneUri(uri?.toString())
            sessionPrefs.setAdhanTrackId(AdhanTrack.CUSTOM_DEVICE.id)
        }
    }

    val filteredCities = remember(cityQuery, onlineCities) {
        if (cityQuery.isBlank()) CityCatalog.cities
        else {
            val local = CityCatalog.cities.filter {
                it.nameFa.contains(cityQuery) || it.provinceFa.contains(cityQuery)
            }
            (local + onlineCities).distinctBy { it.nameFa }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF141824) else Color(0xFFF9FAFD),
        title = { Text("تنظیمات اپ، شهر و اذان", fontWeight = FontWeight.Bold, color = palette.text) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 530.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Quick shortcuts to Account & Theme Studio
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onDismiss(); onOpenAccount() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Person, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("حساب و خانواده", fontSize = 11.sp, color = palette.text)
                    }
                    OutlinedButton(
                        onClick = { onDismiss(); onOpenThemeStudio() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("تم و نوار اعلان", fontSize = 11.sp, color = palette.text)
                    }
                }
                Button(
                    onClick = { onDismiss(); onOpen3DStudio() },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF090D1B), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("استودیو سه‌بعدی UI و والپیپر زنده", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF090D1B))
                }

                HorizontalDivider(color = palette.border)

                // City Selector
                Text("شهر اوقات شرعی و هوا: ${session.cityNameFa}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.accent)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = cityQuery,
                        onValueChange = { cityQuery = it },
                        placeholder = { Text("جستجوی شهر...", fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = {
                        scope.launch { onlineCities = weatherApi.searchCity(cityQuery) }
                    }) {
                        Text("آنلاین", fontSize = 11.sp)
                    }
                }
                filteredCities.take(6).chunked(3).forEach { rowCities ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowCities.forEach { city ->
                            FilterChip(
                                selected = session.cityNameFa == city.nameFa,
                                onClick = { onSelectCity(city) },
                                label = { Text(city.nameFa, fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - rowCities.size) { Spacer(Modifier.weight(1f)) }
                    }
                }

                HorizontalDivider(color = palette.border)

                // Adhan & Prayer Notifications
                Text("مدیریت اذان و صفحهٔ وقت شرعی", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                SettingSwitch("پخش اذان سر وقت شرعی", session.adhanMasterEnabled) {
                    sessionPrefs.setAdhanMaster(it)
                    CalendarStatusService.scheduleDailyPrayerAlarms(context, sessionPrefs.current())
                }
                SettingSwitch("باز شدن صفحهٔ تمام‌صفحه هنگام اذان", session.adhanFullScreenEnabled) {
                    sessionPrefs.setAdhanFullScreen(it)
                }

                // Android 14+ Full-Screen Intent permission check + Xiaomi guidance
                val nm = context.getSystemService(android.app.NotificationManager::class.java)
                val needsFsiPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    nm?.canUseFullScreenIntent() == false
                if (needsFsiPerm) {
                    Button(
                        onClick = {
                            val i = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(i) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.amber),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("فعال‌سازی مجوز صفحهٔ تمام‌صفحه اذان", color = Color(0xFF1F1604), fontWeight = FontWeight.Bold, fontSize = 11.sp)
                    }
                }
                if (Build.MANUFACTURER.equals("xiaomi", ignoreCase = true) ||
                    Build.MANUFACTURER.equals("redmi", ignoreCase = true) ||
                    Build.MANUFACTURER.equals("poco", ignoreCase = true)
                ) {
                    Text(
                        "نکته برای شیائومی/پوکو: در اطلاعات اپ → مجوزهای دیگر، گزینه‌های «نمایش روی صفحهٔ قفل» و «پنجرهٔ بازشو در پس‌زمینه» را فعال کنید.",
                        fontSize = 10.sp,
                        color = palette.amber
                    )
                }

                // BadSaba-style Smart Screen-Aware Adhan Playback Mode
                Text("زمان پخش صدای اذان:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(
                        "screen_off_only" to "فقط وقتی صفحه خاموش/قفل است (مثل بادصبا)",
                        "always" to "همیشه اذان پخش کن",
                        "silent_notif" to "فقط اعلان بدون صدا"
                    ).forEach { (mode, lbl) ->
                        val active = session.adhanPlayMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) palette.accent.copy(alpha = 0.2f) else palette.soft)
                                .border(1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(10.dp))
                                .clickable { sessionPrefs.setAdhanPlayMode(mode) }
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = active, onClick = { sessionPrefs.setAdhanPlayMode(mode) })
                            Text(lbl, fontSize = 11.sp, color = palette.text)
                        }
                    }
                }

                // Manual minute offset for exact local mosque alignment
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("تنظیم دستی وقت اذان", fontSize = 12.sp, color = palette.text)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            sessionPrefs.setAdhanTimeOffset(session.adhanTimeOffsetMinutes - 1)
                            CalendarStatusService.scheduleDailyPrayerAlarms(context, sessionPrefs.current())
                            CalendarStatusService.refreshIfEnabled(context)
                        }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("-") }
                        Text("${PersianDateUtil.toFaDigits(session.adhanTimeOffsetMinutes)} دقیقه", fontSize = 12.sp, color = palette.accent)
                        OutlinedButton(onClick = {
                            sessionPrefs.setAdhanTimeOffset(session.adhanTimeOffsetMinutes + 1)
                            CalendarStatusService.scheduleDailyPrayerAlarms(context, sessionPrefs.current())
                            CalendarStatusService.refreshIfEnabled(context)
                        }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+") }
                    }
                }

                SettingSwitch("کارت تبریک تمام‌صفحه در مناسبت‌ها (یلدا، نوروز، تولد)", session.occasionGreetingPopupEnabled) {
                    sessionPrefs.setOccasionGreetingPopup(it)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PrayerSlot.entries.forEach { slot ->
                        val on = session.isAdhanEnabledFor(slot)
                        FilterChip(
                            selected = on,
                            onClick = {
                                sessionPrefs.setAdhanForSlot(slot, !on)
                                CalendarStatusService.scheduleDailyPrayerAlarms(context, sessionPrefs.current())
                            },
                            label = { Text(slot.labelFa, fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Bundled Adhans Selector
                Text("نوای اذان روزانه (بسته‌بندی آفلاین)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.accent)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AdhanTrack.entries.forEach { track ->
                        val selected = session.adhanTrackId == track.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) palette.accent.copy(alpha = 0.2f) else palette.soft)
                                .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(12.dp))
                                .clickable {
                                    if (track == AdhanTrack.CUSTOM_DEVICE) {
                                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "انتخاب صدای اذان")
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                        }
                                        ringtonePicker.launch(intent)
                                    } else {
                                        sessionPrefs.setAdhanTrackId(track.id)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(track.titleFa, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
                                Text(track.subtitleFa, fontSize = 10.sp, color = palette.muted)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(
                                    onClick = {
                                        if (isPlaying && playingTrackId == track.id) {
                                            AdhanAudioPlayer.stop()
                                            playingTrackId = null
                                        } else {
                                            playingTrackId = track.id
                                            AdhanAudioPlayer.playTrack(context, track.id, session.adhanRingtoneUri)
                                        }
                                    },
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Icon(
                                        if (isPlaying && playingTrackId == track.id) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        contentDescription = "پخش",
                                        tint = palette.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Separate Fajr Adhan quick selector
                Text("اذان مخصوص نماز صبح:", fontSize = 11.sp, color = palette.muted)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(AdhanTrack.AFASY_FAJR, AdhanTrack.IRAN, AdhanTrack.IMADI).forEach { track ->
                        FilterChip(
                            selected = session.fajrAdhanTrackId == track.id,
                            onClick = { sessionPrefs.setFajrAdhanTrackId(track.id) },
                            label = { Text(track.titleFa.removePrefix("اذان صبح ").removePrefix("اذان "), fontSize = 10.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Button(
                    onClick = {
                        val i = Intent(context, AdhanActivity::class.java).apply {
                            putExtra("prayer_slot", PrayerSlot.MAGHRIB.key)
                            putExtra("is_preview", true)
                        }
                        context.startActivity(i)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Mosque, contentDescription = null, tint = Color(0xFF111318), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("پیش‌نمایش صفحهٔ تمام‌صفحهٔ اذان", color = Color(0xFF111318), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }

                SettingSwitch("سؤال «نمازت خوندی؟» ۳۰ دقیقه بعد از اذان", session.prayerFollowUp30mEnabled) {
                    sessionPrefs.setPrayerFollowUp30m(it)
                    CalendarStatusService.scheduleDailyPrayerAlarms(context, sessionPrefs.current())
                }

                HorizontalDivider(color = palette.border)

                // Calendar & Persistent Bar
                Text("تقویم و نوار اعلان", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("اختلاف هلال قمری (مبنای مدنی ایران)", fontSize = 12.sp, color = palette.text)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            sessionPrefs.setHijriOffset(session.hijriOffsetDays - 1)
                            CalendarStatusService.refreshIfEnabled(context)
                        }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("-") }
                        Text("${PersianDateUtil.toFaDigits(session.hijriOffsetDays)} روز", fontSize = 12.sp, color = palette.accent)
                        OutlinedButton(onClick = {
                            sessionPrefs.setHijriOffset(session.hijriOffsetDays + 1)
                            CalendarStatusService.refreshIfEnabled(context)
                        }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+") }
                    }
                }
                SettingSwitch("نوار اعلان همیشه‌بیدار رنگی (تقویم + هوا)", session.persistentNotificationEnabled) {
                    sessionPrefs.setPersistentNotification(it)
                    if (it) CalendarStatusService.start(context) else CalendarStatusService.stop(context)
                }
                SettingSwitch("اعلان مناسبت‌های رسمی و شخصی", session.occasionNotificationEnabled) {
                    sessionPrefs.setOccasionNotification(it)
                }

                val pm = context.getSystemService(PowerManager::class.java)
                if (pm?.isIgnoringBatteryOptimizations(context.packageName) != true) {
                    OutlinedButton(
                        onClick = {
                            val i = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                data = Uri.parse("package:${context.packageName}")
                            }
                            runCatching { context.startActivity(i) }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("آزادسازی بهینه‌سازی باتری", fontSize = 11.sp, color = palette.accent) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                AdhanAudioPlayer.stop()
                onDismiss()
            }) { Text("بستن", color = palette.accent, fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val palette = LocalRosePalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = palette.text, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
