package ir.familyrose.app.studio.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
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
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.familyrose.app.data.local.SessionPrefs
import ir.familyrose.app.data.local.UserSession
import ir.familyrose.app.launcher.RoseLauncherActivity
import ir.familyrose.app.launcher.ui.openHomeSettings
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.studio.engine.FamilyRoseWallpaperService
import ir.familyrose.app.studio.engine.ScenePaletteEngine
import ir.familyrose.app.studio.engine.SceneRenderState
import ir.familyrose.app.studio.engine.SceneRenderer
import ir.familyrose.app.studio.model.StudioConfigCodec
import ir.familyrose.app.studio.model.StudioPresets
import ir.familyrose.app.studio.model.StudioSceneConfig
import ir.familyrose.app.ui.LocalRosePalette
import ir.familyrose.app.ui.parseHexColor
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.widget.FamilyRoseWidget
import kotlinx.coroutines.launch

@Composable
fun StudioDialog(
    session: UserSession,
    sessionPrefs: SessionPrefs,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalRosePalette.current

    var config by remember(session.studioSceneJson) {
        mutableStateOf(StudioConfigCodec.decode(session.studioSceneJson))
    }
    var previewMode by remember { mutableIntStateOf(0) } // 0=Home, 1=Lock, 2=App
    var editorTab by remember { mutableIntStateOf(0) }   // 0=Scene, 1=Clock, 2=Sync/Share
    var statusBanner by remember { mutableStateOf<String?>(null) }
    var importText by remember { mutableStateOf("") }
    var showImportField by remember { mutableStateOf(false) }

    fun persist(next: StudioSceneConfig, autoSyncIfEnabled: Boolean = false) {
        val updated = next.copy(updatedAtMs = System.currentTimeMillis())
        config = updated
        sessionPrefs.setStudioSceneJson(StudioConfigCodec.encode(updated))
        if (autoSyncIfEnabled && updated.studioEnabled && updated.syncAppTheme) {
            applyConfigToApp(context, sessionPrefs, updated)
            scope.launch { FamilyRoseWidget.refreshAll(context) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (palette.isDark) Color(0xFF0A0D16) else Color(0xFFF3F6FC))
                .systemBarsPadding()
        ) {
            // Top Chrome Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = parseHexColor(config.seedHex))
                    Column {
                        Text("استودیو سه‌بعدی UI و والپیپر", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = palette.text)
                        Text("قابل بازگشت • بدون نیاز به روت", fontSize = 10.sp, color = palette.muted)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = {
                        val reverted = StudioSceneConfig(studioEnabled = false)
                        sessionPrefs.setStudioSceneJson(StudioConfigCodec.encode(reverted))
                        sessionPrefs.revertStudioToDefaultTheme()
                        CalendarStatusService.refreshIfEnabled(context)
                        scope.launch { FamilyRoseWidget.refreshAll(context) }
                        config = reverted
                        statusBanner = "به تم عادی قبلی بازگشت داده شد"
                    }) {
                        Text("بازگشت", fontSize = 11.sp, color = palette.amber)
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(palette.soft)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = palette.text, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // Master Opt-In Toggle Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.card)
                    .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("فعال‌سازی استودیو سه‌بعدی", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
                    Text(
                        if (config.studioEnabled) "هماهنگ با پیش‌نمایش و والپیپر زنده" else "خاموش (تم عادی اپ حفظ می‌شود)",
                        fontSize = 10.sp,
                        color = if (config.studioEnabled) Color(0xFF4ADE80) else palette.muted
                    )
                }
                Switch(
                    checked = config.studioEnabled,
                    onCheckedChange = { on ->
                        persist(config.copy(studioEnabled = on), autoSyncIfEnabled = on)
                        statusBanner = if (on) "استودیو سه‌بعدی فعال شد" else "استودیو خاموش شد"
                    }
                )
            }

            statusBanner?.let { msg ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF14B8A6).copy(alpha = 0.2f))
                        .border(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(msg, fontSize = 11.sp, color = palette.text, fontWeight = FontWeight.Bold)
                }
            }

            // Live Interactive Phone Mockup Preview
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(palette.soft)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(0 to "صفحه اصلی", 1 to "صفحه قفل", 2 to "داخل اپ").forEach { (id, lbl) ->
                        val active = previewMode == id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) parseHexColor(config.seedHex) else Color.Transparent)
                                .clickable { previewMode = id }
                                .padding(horizontal = 14.dp, vertical = 5.dp)
                        ) {
                            Text(
                                lbl,
                                fontSize = 11.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) Color(0xFF090D1B) else palette.text
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .width(196.dp)
                        .height(342.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .border(2.5.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(30.dp))
                ) {
                    StudioLiveCanvasPreview(
                        config = config,
                        session = session,
                        isLockScreen = previewMode == 1,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Overlay realistic mockup affordances per preview tab
                    when (previewMode) {
                        0 -> {
                            // Subtle Home Screen glass app icon dock
                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 14.dp, vertical = 14.dp)
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                repeat(4) { i ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(
                                                if (i == 0) parseHexColor(config.seedHex).copy(alpha = 0.85f)
                                                else Color.White.copy(alpha = 0.24f)
                                            )
                                    )
                                }
                            }
                        }
                        1 -> {
                            // Stock Lock Screen clock ghost when clockMode == "smart" (shows zero overlap!)
                            if (config.clockMode == "smart") {
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(top = 56.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        "ساعت سیستم (خودکار هم‌رنگ)",
                                        fontSize = 8.sp,
                                        color = Color.White.copy(alpha = 0.72f)
                                    )
                                    Text(
                                        "۱۶:۴۷",
                                        fontSize = 34.sp,
                                        fontWeight = FontWeight.Light,
                                        color = parseHexColor(config.seedHex).copy(alpha = 0.9f)
                                    )
                                }
                            }
                            Text(
                                "کشیدن با انگشت برای تست پارالاکس ۳D",
                                fontSize = 8.sp,
                                color = Color.White.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 14.dp)
                            )
                        }
                        2 -> {
                            // Simulated App UI floating card synced to studio seed color
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color.Black.copy(alpha = 0.35f))
                                        .border(0.8.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Family Rose", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(parseHexColor(config.seedHex))
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.Black.copy(alpha = 0.42f))
                                        .border(1.dp, parseHexColor(config.seedHex).copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text("هماهنگ با تم انتخابی", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = parseHexColor(config.seedHex))
                                    Text("تمام دکمه‌ها، نوار اعلان و ویجت‌ها از همین رنگ مبنا تولید می‌شوند.", fontSize = 9.sp, color = Color.White.copy(alpha = 0.85f))
                                }
                            }
                        }
                    }

                    // Dynamic island / camera notch detail
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 8.dp)
                            .width(46.dp)
                            .height(10.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(Color.Black.copy(alpha = 0.8f))
                    )
                }
            }

            // Preset Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StudioPresets.all.forEach { preset ->
                    val selected = config.presetId == preset.presetId
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) parseHexColor(preset.seedHex).copy(alpha = 0.24f) else palette.card)
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) parseHexColor(preset.seedHex) else palette.border,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable {
                                persist(
                                    preset.copy(
                                        studioEnabled = true,
                                        clockMode = config.clockMode,
                                        clockStyle = preset.clockStyle
                                    ),
                                    autoSyncIfEnabled = true
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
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
                        Text(preset.nameFa, fontSize = 11.sp, color = palette.text, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }

            // Editor Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.soft)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(0 to "صحنه و ۳D", 1 to "ساعت و تاریخ", 2 to "همگام‌سازی").forEach { (idx, lbl) ->
                    val active = editorTab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (active) palette.card else Color.Transparent)
                            .border(1.dp, if (active) palette.border else Color.Transparent, RoundedCornerShape(9.dp))
                            .clickable { editorTab = idx }
                            .padding(vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(lbl, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, color = palette.text)
                    }
                }
            }

            // Scrollable Controls Area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (editorTab) {
                    0 -> SceneControls(config = config, onChange = { persist(it, autoSyncIfEnabled = true) })
                    1 -> ClockControls(config = config, onChange = { persist(it, autoSyncIfEnabled = false) })
                    2 -> SyncAndShareControls(
                        config = config,
                        onChange = { persist(it, autoSyncIfEnabled = true) },
                        onApplyWallpaper = {
                            persist(config.copy(studioEnabled = true), autoSyncIfEnabled = true)
                            FamilyRoseWallpaperService.openWallpaperChooser(context)
                        },
                        onSyncAppNow = {
                            val next = config.copy(studioEnabled = true, syncAppTheme = true)
                            persist(next, autoSyncIfEnabled = true)
                            applyConfigToApp(context, sessionPrefs, next)
                            scope.launch { FamilyRoseWidget.refreshAll(context) }
                            statusBanner = "رنگ اپ، نوار اعلان و ویجت‌ها با استودیو همگام شد ✨"
                        },
                        onCopyTheme = {
                            val code = StudioConfigCodec.exportShareText(config)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("family_rose_theme", code))
                            statusBanner = "کد تم کپی شد؛ می‌توانید برای خانواده بفرستید"
                        },
                        onShareTheme = {
                            val code = StudioConfigCodec.exportShareText(config)
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, code)
                            }
                            runCatching { context.startActivity(Intent.createChooser(share, "اشتراک تم Family Rose")) }
                        },
                        showImportField = showImportField,
                        onToggleImport = { showImportField = !showImportField },
                        importText = importText,
                        onImportTextChange = { importText = it },
                        onConfirmImport = {
                            StudioConfigCodec.importShareText(importText).fold(
                                onSuccess = { imported ->
                                    persist(imported.copy(studioEnabled = true), autoSyncIfEnabled = true)
                                    importText = ""
                                    showImportField = false
                                    statusBanner = "تم «${imported.nameFa}» وارد و اعمال شد!"
                                },
                                onFailure = {
                                    statusBanner = "کد تم نامعتبر است: ${it.message}"
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SceneControls(config: StudioSceneConfig, onChange: (StudioSceneConfig) -> Unit) {
    val palette = LocalRosePalette.current
    Text("سبک صحنهٔ سه‌بعدی", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        StudioPresets.sceneStyles.forEach { (id, lbl) ->
            FilterChip(
                selected = config.sceneStyle == id,
                onClick = { onChange(config.copy(sceneStyle = id, presetId = "custom")) },
                label = { Text(lbl, fontSize = 10.sp, maxLines = 1) },
                modifier = Modifier.weight(1f)
            )
        }
    }

    Text("رنگ مبنا (Seed Color)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        StudioPresets.seedSwatches.forEach { hex ->
            val selected = config.seedHex.equals(hex, true)
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(hex))
                    .border(
                        width = if (selected) 2.5.dp else 0.dp,
                        color = Color.White,
                        shape = CircleShape
                    )
                    .clickable { onChange(config.copy(seedHex = hex, presetId = "custom")) }
            )
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("همگام‌سازی رنگ آسمان با اوقات شرعی", fontSize = 12.sp, color = palette.text)
            Text("تغییر نرم نور بین صبح، ظهر، عصر، مغرب و عشاء", fontSize = 10.sp, color = palette.muted)
        }
        Switch(
            checked = config.syncWithPrayerSky,
            onCheckedChange = { onChange(config.copy(syncWithPrayerSky = it)) }
        )
    }

    StudioSliderRow("عمق پارالاکس و زاویهٔ ۳D", config.depthIntensity, 0f..1f) {
        onChange(config.copy(depthIntensity = it))
    }
    StudioSliderRow("سرعت حرکت (۰٪ = کم‌مصرف‌ترین)", config.animSpeed, 0f..1f) {
        onChange(config.copy(animSpeed = it))
    }
}

@Composable
private fun ClockControls(config: StudioSceneConfig, onChange: (StudioSceneConfig) -> Unit) {
    val palette = LocalRosePalette.current
    Text("رفتار ساعت در صفحه قفل و صفحه اصلی", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        StudioPresets.clockModes.forEach { (id, lbl) ->
            val active = config.clockMode == id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (active) parseHexColor(config.seedHex).copy(alpha = 0.2f) else palette.soft)
                    .border(1.dp, if (active) parseHexColor(config.seedHex) else palette.border, RoundedCornerShape(10.dp))
                    .clickable { onChange(config.copy(clockMode = id)) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = active, onClick = { onChange(config.copy(clockMode = id)) })
                Text(lbl, fontSize = 11.sp, color = palette.text)
            }
        }
    }

    Text("طرح ساعت داخل والپیپر", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
    StudioPresets.clockStyles.chunked(2).forEach { pair ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            pair.forEach { (id, lbl) ->
                FilterChip(
                    selected = config.clockStyle == id,
                    onClick = { onChange(config.copy(clockStyle = id)) },
                    label = { Text(lbl, fontSize = 11.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    StudioSliderRow("اندازهٔ ساعت", config.clockScale, 0.7f..1.35f) {
        onChange(config.copy(clockScale = it))
    }
    StudioSliderRow("ارتفاع عمودی ساعت", config.clockVerticalBias, 0.16f..0.72f) {
        onChange(config.copy(clockVerticalBias = it))
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("اعداد فارسی", fontSize = 12.sp, color = palette.text)
        Switch(checked = config.showPersianDigits, onCheckedChange = { onChange(config.copy(showPersianDigits = it)) })
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("قالب ۲۴ ساعته", fontSize = 12.sp, color = palette.text)
        Switch(checked = config.use24Hour, onCheckedChange = { onChange(config.copy(use24Hour = it)) })
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("نمایش تاریخ شمسی و قمری زیر ساعت", fontSize = 12.sp, color = palette.text)
        Switch(checked = config.showDatesBelowClock, onCheckedChange = { onChange(config.copy(showDatesBelowClock = it)) })
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("نمایش وقت اذان بعدی", fontSize = 12.sp, color = palette.text)
        Switch(checked = config.showNextPrayerChip, onCheckedChange = { onChange(config.copy(showNextPrayerChip = it)) })
    }

    Text(
        "نکته برای صفحه قفل: در حالت «هوشمند»، ساعت والپیپر فقط روی صفحه اصلی می‌آید تا با ساعت سیستم تداخل نداشته باشد. در سامسونگ (Good Lock / LockStar) اگر ساعت قفل را کوچک/پنهان کنید، می‌توانید حالت «تمام‌ساعت» را بزنید.",
        fontSize = 10.sp,
        color = palette.muted,
        textAlign = TextAlign.Start
    )
}

@Composable
private fun SyncAndShareControls(
    config: StudioSceneConfig,
    onChange: (StudioSceneConfig) -> Unit,
    onApplyWallpaper: () -> Unit,
    onSyncAppNow: () -> Unit,
    onCopyTheme: () -> Unit,
    onShareTheme: () -> Unit,
    showImportField: Boolean,
    onToggleImport: () -> Unit,
    importText: String,
    onImportTextChange: (String) -> Unit,
    onConfirmImport: () -> Unit
) {
    val palette = LocalRosePalette.current
    val accent = parseHexColor(config.seedHex)

    Button(
        onClick = onApplyWallpaper,
        colors = ButtonDefaults.buttonColors(containerColor = accent),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = Color(0xFF090D1B), modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("تنظیم به‌عنوان والپیپر زنده (خانه و قفل)", color = Color(0xFF090D1B), fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
    }

    OutlinedButton(
        onClick = onSyncAppNow,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().height(44.dp)
    ) {
        Icon(Icons.Rounded.Sync, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text("همگام‌سازی رنگ کل اپ، اعلان و ویجت", color = palette.text, fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }

    val ctx = LocalContext.current
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                runCatching { ctx.startActivity(Intent(ctx, RoseLauncherActivity::class.java)) }
            },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.Layers, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("پیش‌نمایش لانچر ۳D", fontSize = 11.sp, color = palette.text)
        }
        OutlinedButton(
            onClick = { openHomeSettings(ctx) },
            modifier = Modifier.weight(1f)
        ) {
            Icon(Icons.Rounded.Home, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("تنظیم Home App", fontSize = 11.sp, color = accent)
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("همگام‌سازی رنگ سیستم (Material You)", fontSize = 12.sp, color = palette.text)
            Text("ارسال رنگ والپیپر به ساعت قفل و منوهای اندروید ۱۲+", fontSize = 10.sp, color = palette.muted)
        }
        Switch(checked = config.syncSystemColors, onCheckedChange = { onChange(config.copy(syncSystemColors = it)) })
    }

    HorizontalDivider(color = palette.border)

    Text("اشتراک‌گذاری و ذخیرهٔ تم خانواده (.frtheme)", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.text)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(onClick = onCopyTheme, modifier = Modifier.weight(1f)) {
            Text("کپی کد تم", fontSize = 11.sp, color = palette.text)
        }
        OutlinedButton(onClick = onShareTheme, modifier = Modifier.weight(1f)) {
            Text("اشتراک‌گذاری", fontSize = 11.sp, color = palette.text)
        }
        OutlinedButton(onClick = onToggleImport, modifier = Modifier.weight(1f)) {
            Text("وارد کردن", fontSize = 11.sp, color = accent)
        }
    }

    if (showImportField) {
        OutlinedTextField(
            value = importText,
            onValueChange = onImportTextChange,
            label = { Text("کد FRTHEME:... را اینجا قرار دهید") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = onConfirmImport,
            enabled = importText.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = accent),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("اعمال تم واردشده", color = Color(0xFF090D1B), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StudioSliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    val palette = LocalRosePalette.current
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontSize = 12.sp, color = palette.text)
            val pct = (((value - range.start) / (range.endInclusive - range.start)) * 100f).toInt()
            Text("${PersianDateUtil.toFaDigits(pct)}٪", fontSize = 11.sp, color = palette.accent)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

private fun applyConfigToApp(context: Context, sessionPrefs: SessionPrefs, config: StudioSceneConfig) {
    sessionPrefs.setCustomAccentHex(config.seedHex)
    sessionPrefs.setGlassIntensity(config.depthIntensity.coerceIn(0.35f, 1.0f))
    sessionPrefs.setAnimateBackground(config.animSpeed > 0.05f)
    sessionPrefs.setNotifTheme(ScenePaletteEngine.closestNotifThemeId(config))
    CalendarStatusService.refreshIfEnabled(context)
}

@Composable
private fun StudioLiveCanvasPreview(
    config: StudioSceneConfig,
    session: UserSession,
    isLockScreen: Boolean,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier,
        factory = {
            StudioPreviewSurface(context).apply {
                updateParams(config, session, isLockScreen)
            }
        },
        update = { view ->
            view.updateParams(config, session, isLockScreen)
        }
    )
}

private class StudioPreviewSurface(context: Context) : View(context) {
    private val renderer = SceneRenderer(context)
    private var config = StudioSceneConfig()
    private var session = UserSession()
    private var isLockScreen = false
    private val startMs = SystemClock.elapsedRealtime()
    private var touchTiltX = 0f
    private var touchTiltY = 0f
    private var rippleX = -1f
    private var rippleY = -1f
    private var rippleStartMs = 0L

    fun updateParams(cfg: StudioSceneConfig, s: UserSession, locked: Boolean) {
        config = cfg
        session = s
        isLockScreen = locked
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                rippleX = event.x
                rippleY = event.y
                rippleStartMs = SystemClock.elapsedRealtime()
                touchTiltX = ((event.x / width.coerceAtLeast(1)) - 0.5f) * 2f
                touchTiltY = ((event.y / height.coerceAtLeast(1)) - 0.5f) * 2f
                parent?.requestDisallowInterceptTouchEvent(true)
                invalidate()
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                touchTiltX = ((event.x / width.coerceAtLeast(1)) - 0.5f) * 2f
                touchTiltY = ((event.y / height.coerceAtLeast(1)) - 0.5f) * 2f
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                touchTiltX *= 0.35f
                touchTiltY *= 0.35f
                invalidate()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    override fun onDraw(canvas: Canvas) {
        val elapsed = (SystemClock.elapsedRealtime() - startMs) / 1000f
        val rippleElapsed = (SystemClock.elapsedRealtime() - rippleStartMs) / 900f
        renderer.draw(
            canvas = canvas,
            width = width.toFloat(),
            height = height.toFloat(),
            state = SceneRenderState(
                config = config,
                timeSec = elapsed,
                tiltX = touchTiltX,
                tiltY = touchTiltY,
                pageOffsetX = 0.5f,
                isLockScreen = isLockScreen,
                cityLat = session.cityLat,
                cityLon = session.cityLon,
                cityNameFa = session.cityNameFa,
                hijriOffsetDays = session.hijriOffsetDays,
                adhanOffsetMinutes = session.adhanTimeOffsetMinutes,
                rippleX = rippleX,
                rippleY = rippleY,
                rippleProgress = if (rippleStartMs > 0L) rippleElapsed.coerceIn(0f, 1f) else 1f
            )
        )
        if (config.animSpeed > 0.05f || rippleElapsed < 1f) {
            postInvalidateDelayed(33L)
        }
    }
}
