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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.data.local.SessionPrefs
import ir.familyrose.app.data.local.UserSession
import ir.familyrose.app.data.remote.WeatherApi
import ir.familyrose.app.service.AdhanAudioPlayer
import ir.familyrose.app.service.CalendarStatusService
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
    onSignIn: suspend (String, String) -> Result<Unit>,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var cityQuery by remember { mutableStateOf("") }
    var onlineCities by remember { mutableStateOf<List<CityInfo>>(emptyList()) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var authMsg by remember { mutableStateOf<String?>(null) }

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
        containerColor = AppColors.Card,
        title = { Text("تنظیمات اپ، شهر و اذان", fontWeight = FontWeight.Bold, color = AppColors.Text) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // City Selector
                Text("شهر برای اوقات شرعی و آب‌وهوا: ${session.cityNameFa}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppColors.Rose)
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    filteredCities.take(3).forEach { city ->
                        FilterChip(
                            selected = session.cityNameFa == city.nameFa,
                            onClick = { onSelectCity(city) },
                            label = { Text(city.nameFa, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                if (filteredCities.size > 3) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredCities.drop(3).take(3).forEach { city ->
                            FilterChip(
                                selected = session.cityNameFa == city.nameFa,
                                onClick = { onSelectCity(city) },
                                label = { Text(city.nameFa, fontSize = 11.sp) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                HorizontalDivider(color = AppColors.Border)

                // Adhan & Prayer Notifications
                Text("مدیریت اذان و یادآور نماز", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppColors.Text)
                SettingSwitch("پخش اذان سر وقت شرعی", session.adhanMasterEnabled) {
                    sessionPrefs.setAdhanMaster(it)
                    CalendarStatusService.scheduleDailyPrayerAlarms(context, sessionPrefs.current())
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "انتخاب صدای اذان")
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                            }
                            ringtonePicker.launch(intent)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("انتخاب صدای اذان", fontSize = 11.sp) }
                    OutlinedButton(
                        onClick = { AdhanAudioPlayer.play(context, session.adhanRingtoneUri) },
                        modifier = Modifier.weight(1f)
                    ) { Text("تست پخش", fontSize = 11.sp) }
                }

                SettingSwitch("سؤال «نمازت خوندی؟» ۳۰ دقیقه بعد از اذان", session.prayerFollowUp30mEnabled) {
                    sessionPrefs.setPrayerFollowUp30m(it)
                    CalendarStatusService.scheduleDailyPrayerAlarms(context, sessionPrefs.current())
                }

                HorizontalDivider(color = AppColors.Border)

                // Calendar & Persistent Bar
                Text("تقویم و نوار اعلان", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppColors.Text)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("اختلاف هلال قمری", fontSize = 12.sp, color = AppColors.Text)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = {
                            sessionPrefs.setHijriOffset(session.hijriOffsetDays - 1)
                            CalendarStatusService.refreshIfEnabled(context)
                        }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("-") }
                        Text("${PersianDateUtil.toFaDigits(session.hijriOffsetDays)} روز", fontSize = 12.sp, color = AppColors.Rose)
                        OutlinedButton(onClick = {
                            sessionPrefs.setHijriOffset(session.hijriOffsetDays + 1)
                            CalendarStatusService.refreshIfEnabled(context)
                        }, contentPadding = PaddingValues(0.dp), modifier = Modifier.size(30.dp)) { Text("+") }
                    }
                }
                SettingSwitch("نوار اعلان همیشه‌بیدار (تقویم + هوا)", session.persistentNotificationEnabled) {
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
                    ) { Text("آزادسازی بهینه‌سازی باتری", fontSize = 11.sp, color = AppColors.Rose) }
                }

                HorizontalDivider(color = AppColors.Border)

                // Supabase Account
                Text("حساب کاربری Family Rose", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = AppColors.Text)
                if (!session.isLoggedIn) {
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("ایمیل") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it },
                        label = { Text("رمز عبور") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    authMsg?.let { Text(it, fontSize = 11.sp, color = AppColors.Amber) }
                    Button(
                        onClick = {
                            scope.launch {
                                val r = onSignIn(email, password)
                                authMsg = r.fold(
                                    onSuccess = { "متصل شد و همگام‌سازی انجام شد" },
                                    onFailure = { "خطا: ${it.message}" }
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AppColors.Rose),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("ورود و همگام‌سازی", color = AppColors.Bg, fontWeight = FontWeight.Bold) }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(AppColors.Soft)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(session.displayName ?: session.email ?: "متصل", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppColors.Text)
                            Text(if (session.gender == "female") "حساب خانم" else "حساب آقا", fontSize = 11.sp, color = AppColors.Muted)
                        }
                        OutlinedButton(onClick = onSignOut) { Text("خروج", fontSize = 11.sp, color = AppColors.Red) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("بستن", color = AppColors.Rose, fontWeight = FontWeight.Bold) }
        }
    )
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = AppColors.Text, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
