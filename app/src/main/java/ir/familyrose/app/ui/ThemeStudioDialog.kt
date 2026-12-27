package ir.familyrose.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.data.local.SessionPrefs
import ir.familyrose.app.data.local.UserSession
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.util.PersianDateUtil

@Composable
fun ThemeStudioDialog(
    session: UserSession,
    sessionPrefs: SessionPrefs,
    onOpen3DStudio: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val palette = LocalRosePalette.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) Color(0xFF141824) else Color(0xFFF9FAFD),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Palette, contentDescription = null, tint = palette.accent)
                Text("استودیوی تم شیشه‌ای و نوار اعلان", fontWeight = FontWeight.ExtraBold, color = palette.text, fontSize = 15.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 530.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Shortcut to full interactive 3D UI & Wallpaper Studio
                Button(
                    onClick = onOpen3DStudio,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF090D1B), modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("باز کردن استودیو سه‌بعدی والپیپر و ساعت", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF090D1B))
                }

                // Theme Presets
                Text("تم اصلی اپ", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemePresetOption.entries.forEach { preset ->
                        val active = session.themePreset == preset.id
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) palette.accent.copy(alpha = 0.22f) else palette.soft)
                                .border(1.dp, if (active) palette.accent else palette.border, RoundedCornerShape(14.dp))
                                .clickable { sessionPrefs.setThemePreset(preset.id) }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(parseHexColor(preset.previewHex))
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(preset.labelFa, fontSize = 10.sp, color = palette.text, maxLines = 1)
                        }
                    }
                }

                // Dark/Light + Animate BG
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("حالت تاریک (شب)", fontSize = 12.sp, color = palette.text)
                    Switch(checked = session.isDarkMode, onCheckedChange = { sessionPrefs.setDarkMode(it) })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("پس‌زمینهٔ سیال متحرک", fontSize = 12.sp, color = palette.text)
                    Switch(checked = session.animateBackground, onCheckedChange = { sessionPrefs.setAnimateBackground(it) })
                }

                // Glass Intensity Slider
                Column {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("شدت شفافیت و شکست نور شیشه", fontSize = 12.sp, color = palette.text)
                        Text("${PersianDateUtil.toFaDigits((session.glassIntensity * 100).toInt())}٪", fontSize = 11.sp, color = palette.accent)
                    }
                    Slider(
                        value = session.glassIntensity,
                        onValueChange = { sessionPrefs.setGlassIntensity(it) },
                        valueRange = 0.2f..1.0f,
                        colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent)
                    )
                }

                // Corner Style
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("squircle" to "گوشهٔ نرم آیفونی", "rounded" to "گوشهٔ استاندارد").forEach { (id, lbl) ->
                        val active = session.cornerStyle == id
                        FilterChip(
                            selected = active,
                            onClick = { sessionPrefs.setCornerStyle(id) },
                            label = { Text(lbl, fontSize = 11.sp) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Custom Accent Swatches
                Text("رنگ تاکیدی دلخواه", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = palette.text)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.soft)
                            .border(1.dp, if (session.customAccentHex.isBlank()) palette.accent else palette.border, RoundedCornerShape(8.dp))
                            .clickable { sessionPrefs.setCustomAccentHex("") }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text("پیش‌فرض", fontSize = 10.sp, color = palette.text)
                    }
                    EventColorSwatches.take(6).forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(parseHexColor(hex))
                                .border(
                                    width = if (session.customAccentHex.equals(hex, true)) 2.dp else 0.dp,
                                    color = Color.White,
                                    shape = CircleShape
                                )
                                .clickable { sessionPrefs.setCustomAccentHex(hex) }
                        )
                    }
                }

                HorizontalDivider(color = palette.border)

                // Persistent Notification Color Theme + Live Preview
                Text("طرح رنگی نوار اعلان دائمی", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = palette.text)
                val activeNotif = NotifThemeOption.byId(session.notifTheme)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(parseHexColor(activeNotif.startHex), parseHexColor(activeNotif.endHex))
                            )
                        )
                        .border(1.dp, parseHexColor(activeNotif.accentHex).copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .padding(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("پیش‌نمایش نوار اعلان • ${session.cityNameFa}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            Text("اذان بعدی: مغرب • هوا تا فردا شب صاف", fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f))
                            LinearProgressIndicator(
                                progress = { 0.62f },
                                color = parseHexColor(activeNotif.accentHex),
                                trackColor = Color.White.copy(alpha = 0.2f),
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(parseHexColor(activeNotif.accentHex).copy(alpha = 0.25f))
                                .border(1.dp, parseHexColor(activeNotif.accentHex), RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("۱۸", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 15.sp)
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NotifThemeOption.entries.chunked(2).forEach { pair ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            pair.forEach { nt ->
                                val selected = session.notifTheme == nt.id
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) palette.accent.copy(alpha = 0.22f) else palette.soft)
                                        .border(1.dp, if (selected) palette.accent else palette.border, RoundedCornerShape(10.dp))
                                        .clickable {
                                            sessionPrefs.setNotifTheme(nt.id)
                                            CalendarStatusService.refreshIfEnabled(context)
                                        }
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(parseHexColor(nt.startHex), parseHexColor(nt.accentHex))))
                                    )
                                    Text(nt.labelFa, fontSize = 11.sp, color = palette.text, maxLines = 1)
                                }
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("تایید", color = palette.accent, fontWeight = FontWeight.Bold) }
        }
    )
}
