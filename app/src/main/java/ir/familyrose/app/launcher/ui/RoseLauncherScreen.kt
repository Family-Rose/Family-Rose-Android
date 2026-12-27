package ir.familyrose.app.launcher.ui

import android.graphics.Canvas
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import ir.familyrose.app.data.local.UserSession
import ir.familyrose.app.launcher.model.InstalledAppItem
import ir.familyrose.app.launcher.model.LauncherConfig
import ir.familyrose.app.launcher.model.LauncherLayoutMode
import ir.familyrose.app.studio.engine.ScenePaletteEngine
import ir.familyrose.app.studio.engine.SceneRenderState
import ir.familyrose.app.studio.engine.SceneRenderer
import ir.familyrose.app.studio.model.StudioPresets
import ir.familyrose.app.studio.model.StudioSceneConfig
import ir.familyrose.app.ui.parseHexColor
import ir.familyrose.app.util.DailyPrayerTimes
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerTimeCalculator
import kotlinx.coroutines.delay
import java.time.LocalTime

@Composable
fun RoseLauncherScreen(
    config: LauncherConfig,
    session: UserSession,
    apps: List<InstalledAppItem>,
    dockApps: List<InstalledAppItem>,
    tiltX: Float,
    tiltY: Float,
    timeSec: Float,
    drawerOpen: Boolean,
    settingsOpen: Boolean,
    selfPackage: String,
    onSetDrawerOpen: (Boolean) -> Unit,
    onSetSettingsOpen: (Boolean) -> Unit,
    onLaunchApp: (InstalledAppItem) -> Unit,
    onTogglePin: (InstalledAppItem) -> Unit,
    onAppInfo: (InstalledAppItem) -> Unit,
    onUninstall: (InstalledAppItem) -> Unit,
    onUpdateConfig: ((LauncherConfig) -> LauncherConfig) -> Unit,
    onResetConfig: () -> Unit,
    onOpenFamilyRoseApp: () -> Unit,
    onOpen3DStudio: () -> Unit
) {
    val preset = remember(config.themePresetId) { StudioPresets.byId(config.themePresetId) }
    val bgSceneConfig = remember(preset, config.parallaxIntensity, config.animateBackground) {
        preset.copy(
            studioEnabled = true,
            clockMode = "none", // Hero layer renders crisp interactive Compose clock
            depthIntensity = config.parallaxIntensity,
            animSpeed = if (config.animateBackground) preset.animSpeed.coerceAtLeast(0.32f) else 0f
        )
    }

    val accentColor = remember(preset.seedHex) { parseHexColor(preset.seedHex) }
    val secondaryColor = remember(preset.secondaryHex) { parseHexColor(preset.secondaryHex) }

    // Live clock ticking on minute boundaries
    var nowTime by remember { mutableStateOf(LocalTime.now(PersianDateUtil.tehranZone)) }
    LaunchedEffect(Unit) {
        while (true) {
            nowTime = LocalTime.now(PersianDateUtil.tehranZone)
            val delayMs = ((60 - nowTime.second).coerceAtLeast(1)) * 1000L
            delay(delayMs)
        }
    }

    val todayLocal = remember(nowTime.hour) { PersianDateUtil.todayLocal() }
    val triple = remember(todayLocal, session.hijriOffsetDays) {
        PersianDateUtil.tripleFor(todayLocal, session.hijriOffsetDays)
    }
    val prayerTimes = remember(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes) {
        PrayerTimeCalculator.calculate(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes)
    }
    val (nextSlot, nextTime) = remember(nowTime, prayerTimes) { prayerTimes.nextPrayer(nowTime) }
    val parallax = config.parallaxIntensity.coerceIn(0f, 1f)

    Box(modifier = Modifier.fillMaxSize()) {
        // LAYER 0: Live 3D Parallax Depth Background (AGSL / Horizon / Starfield Geometry)
        LauncherBackdropCanvas(
            sceneConfig = bgSceneConfig,
            session = session,
            tiltX = tiltX,
            tiltY = tiltY,
            timeSec = timeSec,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle readability vignette
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.22f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.42f)
                        )
                    )
                )
        )

        // LAYER 1 + LAYER 2: Hero Clock/Cards + Custom Scrollable Layered App Layout + Quick Dock
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            // Top Minimal Utility Chrome
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .clickable { onOpenFamilyRoseApp() }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(accentColor))
                    Text("Family Rose", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(
                        onClick = { onOpen3DStudio() },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = "استودیو", tint = accentColor, modifier = Modifier.size(17.dp))
                    }
                    IconButton(
                        onClick = { onSetSettingsOpen(true) },
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "تنظیمات لانچر", tint = Color.White, modifier = Modifier.size(17.dp))
                    }
                }
            }

            // LAYER 1: Floating 3D Parallax Hero Clock & Glass Prayer/Weather Card
            if (config.showClockHero) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = if (config.layoutModeEnum() == LauncherLayoutMode.MINIMAL_RAIL) 14.dp else 4.dp)
                        .graphicsLayer {
                            translationX = tiltX * 18f * parallax
                            translationY = tiltY * 12f * parallax
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val timeRaw = "%02d:%02d".format(nowTime.hour, nowTime.minute)
                    val timeStr = if (config.showPersianDigits) PersianDateUtil.toFaDigits(timeRaw) else timeRaw
                    Text(
                        text = timeStr,
                        fontSize = if (config.layoutModeEnum() == LauncherLayoutMode.MINIMAL_RAIL) 58.sp else 46.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White,
                        letterSpacing = 2.sp
                    )
                    Text(
                        text = "${triple.jalali.weekdayName} ${triple.jalali.formattedShort()}  •  ${triple.hijri.formattedShort()}",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.86f),
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (config.showPrayerWidget) {
                val weatherPart = if (session.weatherTemp.isNotBlank()) "${session.cityNameFa} ${session.weatherTemp} ${session.weatherCondition}" else session.cityNameFa
                Row(
                    modifier = Modifier
                        .padding(horizontal = 18.dp, vertical = 6.dp)
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationX = tiltX * 24f * parallax
                            translationY = tiltY * 14f * parallax
                        }
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF101627).copy(alpha = 0.56f + config.depthBlurIntensity * 0.16f))
                        .border(
                            0.9.dp,
                            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.35f), accentColor.copy(alpha = 0.28f))),
                            RoundedCornerShape(18.dp)
                        )
                        .clickable { onOpenFamilyRoseApp() }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Mosque, null, tint = accentColor, modifier = Modifier.size(16.dp))
                        Text(
                            "اذان بعدی: ${nextSlot.labelFa} ${DailyPrayerTimes.formatFa(nextTime)}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        weatherPart,
                        fontSize = 10.sp,
                        color = secondaryColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // LAYER 2: Custom Multi-Layered Scrollable App Layout (3 selectable styles)
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (apps.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("در حال بارگذاری برنامه‌های گوشی...", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp)
                    }
                } else {
                    when (config.layoutModeEnum()) {
                        LauncherLayoutMode.STACKED_CARDS -> StackedCardsLayout(
                            apps = apps,
                            config = config,
                            accentColor = accentColor,
                            secondaryColor = secondaryColor,
                            tiltX = tiltX,
                            tiltY = tiltY,
                            selfPackage = selfPackage,
                            onLaunch = onLaunchApp,
                            onTogglePin = onTogglePin,
                            onAppInfo = onAppInfo,
                            onUninstall = onUninstall,
                            modifier = Modifier.fillMaxSize()
                        )
                        LauncherLayoutMode.MINIMAL_RAIL -> Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            Spacer(Modifier.weight(0.45f))
                            MinimalRailLayout(
                                apps = apps,
                                config = config,
                                accentColor = accentColor,
                                tiltX = tiltX,
                                tiltY = tiltY,
                                selfPackage = selfPackage,
                                onLaunch = onLaunchApp,
                                onTogglePin = onTogglePin,
                                onAppInfo = onAppInfo,
                                onUninstall = onUninstall,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            )
                        }
                        LauncherLayoutMode.ORBITAL_CANVAS -> OrbitalCanvasLayout(
                            apps = apps,
                            config = config,
                            accentColor = accentColor,
                            secondaryColor = secondaryColor,
                            timeSec = timeSec,
                            tiltX = tiltX,
                            tiltY = tiltY,
                            selfPackage = selfPackage,
                            onLaunch = onLaunchApp,
                            onTogglePin = onTogglePin,
                            onAppInfo = onAppInfo,
                            onUninstall = onUninstall,
                            onOpenSearch = { onSetDrawerOpen(true) },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Bottom Floating Search Pill + Quick Scrollable Dock
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0E1424).copy(alpha = 0.68f))
                        .border(0.9.dp, Color.White.copy(alpha = 0.24f), RoundedCornerShape(20.dp))
                        .clickable { onSetDrawerOpen(true) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Search, contentDescription = "جست‌وجو", tint = accentColor, modifier = Modifier.size(18.dp))
                        Text("جست‌وجو در همه برنامه‌ها...", fontSize = 12.sp, color = Color.White.copy(alpha = 0.72f))
                    }
                    Text("${PersianDateUtil.toFaDigits(apps.size)} اپ", fontSize = 10.sp, color = accentColor)
                }

                if (config.showDock && dockApps.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(26.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(0xFF141B30).copy(alpha = 0.72f),
                                        Color(0xFF0A0F1D).copy(alpha = 0.80f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Brush.linearGradient(listOf(Color.White.copy(alpha = 0.36f), accentColor.copy(alpha = 0.22f))),
                                RoundedCornerShape(26.dp)
                            )
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        dockApps.forEach { item ->
                            GlassAppTile(
                                item = item,
                                accentColor = accentColor,
                                iconSize = 44.dp,
                                showLabel = false,
                                isSelfPackage = item.packageName == selfPackage,
                                onLaunch = onLaunchApp,
                                onTogglePin = onTogglePin,
                                onAppInfo = onAppInfo,
                                onUninstall = onUninstall
                            )
                        }
                        IconButton(
                            onClick = { onSetDrawerOpen(true) },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(accentColor.copy(alpha = 0.22f))
                                .border(0.9.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                        ) {
                            Icon(Icons.Rounded.Apps, contentDescription = "همه برنامه‌ها", tint = Color.White, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }

        // Slide-up Spring Layered App Drawer
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInVertically(
                initialOffsetY = { it / 2 },
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it / 2 }) + fadeOut()
        ) {
            LauncherAppDrawer(
                apps = apps,
                accentColor = accentColor,
                secondaryColor = secondaryColor,
                selfPackage = selfPackage,
                onLaunch = onLaunchApp,
                onTogglePin = onTogglePin,
                onAppInfo = onAppInfo,
                onUninstall = onUninstall,
                onClose = { onSetDrawerOpen(false) }
            )
        }

        // Compact Settings Sheet
        if (settingsOpen) {
            LauncherSettingsSheet(
                config = config,
                accentColor = accentColor,
                onUpdate = onUpdateConfig,
                onOpen3DStudio = onOpen3DStudio,
                onOpenFamilyRoseApp = onOpenFamilyRoseApp,
                onReset = onResetConfig,
                onDismiss = { onSetSettingsOpen(false) }
            )
        }
    }
}

@Composable
private fun LauncherBackdropCanvas(
    sceneConfig: StudioSceneConfig,
    session: UserSession,
    tiltX: Float,
    tiltY: Float,
    timeSec: Float,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    AndroidView(
        modifier = modifier,
        factory = { LauncherBgView(context) },
        update = { view -> view.updateState(sceneConfig, session, tiltX, tiltY, timeSec) }
    )
}

private class LauncherBgView(context: android.content.Context) : View(context) {
    private val renderer = SceneRenderer(context)
    private var sceneConfig = StudioSceneConfig(clockMode = "none")
    private var session = UserSession()
    private var tiltX = 0f
    private var tiltY = 0f
    private var timeSec = 0f

    fun updateState(cfg: StudioSceneConfig, s: UserSession, tx: Float, ty: Float, t: Float) {
        sceneConfig = cfg
        session = s
        tiltX = tx
        tiltY = ty
        timeSec = t
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        renderer.draw(
            canvas = canvas,
            width = width.toFloat(),
            height = height.toFloat(),
            state = SceneRenderState(
                config = sceneConfig,
                timeSec = timeSec,
                tiltX = tiltX,
                tiltY = tiltY,
                pageOffsetX = 0.5f,
                isLockScreen = false,
                cityLat = session.cityLat,
                cityLon = session.cityLon,
                cityNameFa = session.cityNameFa,
                hijriOffsetDays = session.hijriOffsetDays,
                adhanOffsetMinutes = session.adhanTimeOffsetMinutes
            )
        )
    }
}
