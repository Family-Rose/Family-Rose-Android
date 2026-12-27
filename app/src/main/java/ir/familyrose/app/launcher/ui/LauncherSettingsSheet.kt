package ir.familyrose.app.launcher.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.familyrose.app.launcher.model.LauncherConfig
import ir.familyrose.app.launcher.model.LauncherLayoutMode
import ir.familyrose.app.launcher.model.LauncherScrollAxis
import ir.familyrose.app.studio.model.StudioPresets
import ir.familyrose.app.ui.parseHexColor
import ir.familyrose.app.util.PersianDateUtil

@Composable
fun LauncherSettingsSheet(
    config: LauncherConfig,
    accentColor: Color,
    onUpdate: ((LauncherConfig) -> LauncherConfig) -> Unit,
    onOpen3DStudio: () -> Unit,
    onOpenFamilyRoseApp: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.84f)
                    .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF13192B), Color(0xFF0A0E1A))
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
                    )
                    .clickable(enabled = false) {}
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Tune, null, tint = accentColor)
                        Column {
                            Text("تنظیمات لانچر سه‌بعدی", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                            Text("تغییرات بلافاصله ذخیره می‌شوند", fontSize = 10.sp, color = Color.White.copy(alpha = 0.6f))
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = Color.White)
                    }
                }

                Spacer(Modifier.height(10.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 1. Layout Mode Selector (3 distinct styles)
                    Text("سبک چیدمان برنامه‌ها", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        LauncherLayoutMode.entries.forEach { mode ->
                            val selected = config.layoutModeEnum() == mode
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) accentColor.copy(alpha = 0.20f) else Color.White.copy(alpha = 0.06f))
                                    .border(
                                        width = if (selected) 1.4.dp else 0.8.dp,
                                        color = if (selected) accentColor else Color.White.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(16.dp)
                                    )
                                    .clickable { onUpdate { it.copy(layoutMode = mode.id) } }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                RadioButton(
                                    selected = selected,
                                    onClick = { onUpdate { it.copy(layoutMode = mode.id) } },
                                    colors = RadioButtonDefaults.colors(selectedColor = accentColor, unselectedColor = Color.White.copy(alpha = 0.55f))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mode.labelFa, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Text(mode.descFa, fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f))
                                }
                            }
                        }
                    }

                    // 2. Scroll Axis
                    Text("جهت اسکرول اصلی", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LauncherScrollAxis.entries.forEach { axis ->
                            val active = config.scrollAxisEnum() == axis
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (active) accentColor else Color.White.copy(alpha = 0.08f))
                                    .border(1.dp, if (active) accentColor else Color.White.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                                    .clickable { onUpdate { it.copy(scrollAxis = axis.id) } }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    axis.labelFa,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) Color(0xFF0A0E1A) else Color.White
                                )
                            }
                        }
                    }

                    // 3. Sliders (Parallax/Gyro + Depth/Blur)
                    LauncherSlider("شدت افکت پارالاکس و ژیروسکوپ", config.parallaxIntensity, accentColor) { v ->
                        onUpdate { it.copy(parallaxIntensity = v) }
                    }
                    LauncherSlider("عمق و شفافیت شیشه‌ای لایه‌ها", config.depthBlurIntensity, accentColor) { v ->
                        onUpdate { it.copy(depthBlurIntensity = v) }
                    }

                    // 4. Theme / Background Preset
                    Text("تم و پس‌زمینه سه‌بعدی", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accentColor)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StudioPresets.all.forEach { preset ->
                            val selected = config.themePresetId == preset.presetId
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) parseHexColor(preset.seedHex).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.06f))
                                    .border(
                                        width = if (selected) 1.4.dp else 0.8.dp,
                                        color = if (selected) parseHexColor(preset.seedHex) else Color.White.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable { onUpdate { it.copy(themePresetId = preset.presetId) } }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(parseHexColor(preset.seedHex), parseHexColor(preset.secondaryHex))
                                            )
                                        )
                                )
                                Text(preset.nameFa, fontSize = 11.sp, color = Color.White, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                            }
                        }
                    }

                    // 5. Display Toggles
                    LauncherSwitch("حرکت آرام پس‌زمینه (مصرف کم)", config.animateBackground, accentColor) { on ->
                        onUpdate { it.copy(animateBackground = on) }
                    }
                    LauncherSwitch("نمایش ساعت و تاریخ در بالا", config.showClockHero, accentColor) { on ->
                        onUpdate { it.copy(showClockHero = on) }
                    }
                    LauncherSwitch("کارت اوقات شرعی و هوا", config.showPrayerWidget, accentColor) { on ->
                        onUpdate { it.copy(showPrayerWidget = on) }
                    }
                    LauncherSwitch("داک سریع پایین", config.showDock, accentColor) { on ->
                        onUpdate { it.copy(showDock = on) }
                    }
                    LauncherSwitch("اعداد فارسی", config.showPersianDigits, accentColor) { on ->
                        onUpdate { it.copy(showPersianDigits = on) }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.14f))

                    // 6. System Home App & Shortcuts
                    Button(
                        onClick = { openHomeSettings(context) },
                        colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(46.dp)
                    ) {
                        Icon(Icons.Rounded.Home, null, tint = Color(0xFF0A0E1A), modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("انتخاب لانچر پیش‌فرض / بازگشت به لانچر قبلی", color = Color(0xFF0A0E1A), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onDismiss(); onOpen3DStudio() }, modifier = Modifier.weight(1f)) {
                            Text("استودیو والپیپر", fontSize = 11.sp, color = Color.White)
                        }
                        OutlinedButton(onClick = { onDismiss(); onOpenFamilyRoseApp() }, modifier = Modifier.weight(1f)) {
                            Text("اپ Family Rose", fontSize = 11.sp, color = accentColor)
                        }
                    }

                    TextButton(
                        onClick = onReset,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text("بازنشانی تنظیمات لانچر", color = Color(0xFFFBBF24), fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun LauncherSlider(label: String, value: Float, accent: Color, onChange: (Float) -> Unit) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp, color = Color.White)
            Text("${PersianDateUtil.toFaDigits((value * 100).toInt())}٪", fontSize = 11.sp, color = accent, fontWeight = FontWeight.Bold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = Color.White.copy(alpha = 0.22f)
            )
        )
    }
}

@Composable
private fun LauncherSwitch(label: String, checked: Boolean, accent: Color, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = Color.White, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF0A0E1A), checkedTrackColor = accent)
        )
    }
}

fun openHomeSettings(context: Context) {
    runCatching {
        context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.onFailure {
        runCatching {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
