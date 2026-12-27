package ir.familyrose.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.service.AdhanAudioPlayer
import ir.familyrose.app.service.AdhanPlaybackService
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.studio.ui.StudioDialog
import ir.familyrose.app.util.PersianDateUtil
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private var requestedTab by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestedTab = intent?.getIntExtra("open_tab", 0)?.coerceIn(0, 3) ?: 0
        val app = application as FamilyRoseApp

        if (app.sessionPrefs.current().persistentNotificationEnabled && hasNotifPermission(this)) {
            CalendarStatusService.start(this)
        }

        setContent {
            val session by app.sessionPrefs.sessionFlow.collectAsState()
            ProvideRoseTheme(session) {
                val palette = LocalRosePalette.current
                MaterialTheme(
                    typography = FamilyRoseTypography,
                    colorScheme = if (palette.isDark) {
                        darkColorScheme(
                            background = palette.bg,
                            surface = palette.card,
                            primary = palette.accent,
                            onBackground = palette.text,
                            onSurface = palette.text
                        )
                    } else {
                        lightColorScheme(
                            background = palette.bg,
                            surface = palette.card,
                            primary = palette.accent,
                            onBackground = palette.text,
                            onSurface = palette.text
                        )
                    }
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        FamilyRoseRootScreen(app = app, requestedTab = requestedTab)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        val tab = intent.getIntExtra("open_tab", -1)
        if (tab in 0..3) {
            requestedTab = tab
        }
    }
}

private fun hasNotifPermission(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
    } else true
}

@Composable
private fun FamilyRoseRootScreen(app: FamilyRoseApp, requestedTab: Int) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = app.repository
    val palette = LocalRosePalette.current
    val todayIso = remember { PersianDateUtil.todayIso() }
    val hazeState = remember { HazeState() }

    val session by app.sessionPrefs.sessionFlow.collectAsState()
    val tasks by repo.observeTasks().collectAsState(initial = emptyList())
    val prayerLogs by repo.observePrayers(todayIso).collectAsState(initial = emptyList())
    val dayMode by repo.observeDayMode(todayIso).collectAsState(initial = null)
    val qadaBank by repo.observeQadaBank().collectAsState(initial = emptyList())
    val fasting by repo.observeFasting(todayIso).collectAsState(initial = null)
    val chellehs by repo.observeChellehs().collectAsState(initial = emptyList())
    val chellehItems by repo.observeChellehItems().collectAsState(initial = emptyList())
    val chellehLogs by repo.observeChellehLogs(todayIso).collectAsState(initial = emptyList())
    val allChellehLogs by repo.observeAllChellehLogs().collectAsState(initial = emptyList())
    val discRows by repo.observeDisciplineRows().collectAsState(initial = emptyList())
    val discLogs by repo.observeDisciplineLogs().collectAsState(initial = emptyList())
    val personalEvents by repo.observePersonalEvents().collectAsState(initial = emptyList())
    val pendingSync by repo.observePendingSyncCount().collectAsState(initial = 0)
    val totalLoggedPrayers by repo.observeTotalLoggedPrayers().collectAsState(initial = 0)
    val onTimeLoggedPrayers by repo.observeOnTimePrayers().collectAsState(initial = 0)
    val weekAgoIso = remember(todayIso) { PersianDateUtil.todayLocal().minusDays(6).toString() }
    val recentPrayerLogs by repo.observePrayersSince(weekAgoIso).collectAsState(initial = emptyList())
    val adhanPlaying by AdhanAudioPlayer.isPlaying.collectAsState()

    var isOnline by remember { mutableStateOf(checkOnline(context)) }
    var showSettings by remember { mutableStateOf(false) }
    var showThemeStudio by remember { mutableStateOf(false) }
    var show3DStudio by remember { mutableStateOf(false) }
    var showAccount by remember { mutableStateOf(false) }
    var showReligiousDues by remember { mutableStateOf(false) }
    var activeGreeting by remember { mutableStateOf<GreetingCardData?>(null) }

    val todayTriple = remember(todayIso, session.hijriOffsetDays) {
        PersianDateUtil.tripleFor(PersianDateUtil.todayLocal(), session.hijriOffsetDays)
    }

    LaunchedEffect(personalEvents, session.occasionGreetingPopupEnabled, todayIso) {
        if (session.occasionGreetingPopupEnabled && session.lastGreetingShownDate != todayIso) {
            val g = resolveTodayGreeting(todayTriple, personalEvents)
            if (g != null) {
                activeGreeting = g
                app.sessionPrefs.setLastGreetingShownDate(todayIso)
            }
        }
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            app.sessionPrefs.setPersistentNotification(true)
            CalendarStatusService.start(context)
        }
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !hasNotifPermission(context) &&
            session.persistentNotificationEnabled
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    DisposableEffect(context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
                scope.launch {
                    repo.refreshWeatherIfNeeded(force = false)
                    repo.syncNow()
                }
            }
            override fun onLost(network: Network) { isOnline = false }
        }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(cb) } }
    }

    LaunchedEffect(session.hasFamily, isOnline) {
        if (isOnline) {
            repo.refreshWeatherIfNeeded(force = false)
            if (session.hasFamily) repo.syncNow()
        }
    }

    val pagerState = rememberPagerState(initialPage = requestedTab.coerceIn(0, 3), pageCount = { 4 })

    LaunchedEffect(requestedTab) {
        if (requestedTab in 0..3 && pagerState.currentPage != requestedTab) {
            pagerState.animateScrollToPage(requestedTab)
        }
    }

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Source layer: Liquid Background + Pager Content
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .hazeSource(state = hazeState)
            ) {
                LiquidBackground(palette = palette, activeSlide = pagerState.currentPage)

                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(top = 64.dp)
                ) { page ->
                    when (page) {
                        0 -> CalendarSlide(
                            session = session,
                            personalEvents = personalEvents,
                            onRefreshWeather = { scope.launch { repo.refreshWeatherIfNeeded(force = true) } },
                            onAddPersonalEvent = { title, cat, calType, m, d, y, color, rec, notify ->
                                scope.launch { repo.addPersonalEvent(title, cat, calType, m, d, y, color, rec, notify) }
                            },
                            onDeletePersonalEvent = { id -> scope.launch { repo.deletePersonalEvent(id) } },
                            onOpenReligiousDues = { showReligiousDues = true },
                            onPreviewGreeting = {
                                activeGreeting = resolveTodayGreeting(todayTriple, personalEvents) ?: previewGreeting("yalda")
                            }
                        )
                        1 -> DisciplineMatrixSlide(
                            rows = discRows,
                            logs = discLogs,
                            period = session.matrixPeriod,
                            onChangePeriod = { p -> app.sessionPrefs.setMatrixPeriod(p) },
                            onAddRow = { t -> scope.launch { repo.addDisciplineRow(t) } },
                            onDeleteRow = { id -> scope.launch { repo.deleteDisciplineRow(id) } },
                            onToggleCell = { rid, dayIdx -> scope.launch { repo.toggleDisciplineCell(rid, dayIdx) } }
                        )
                        2 -> DailyWorshipSlide(
                            session = session,
                            totalLoggedPrayers = totalLoggedPrayers,
                            onTimeLoggedPrayers = onTimeLoggedPrayers,
                            recentPrayerLogs = recentPrayerLogs,
                            onUpdateLifetimeBaseline = { app.sessionPrefs.setLifetimePrayersBaseline(it) },
                            onUpdateQadaInitial = { app.sessionPrefs.setQadaInitialTotal(it) },
                            tasks = tasks,
                            prayerLogs = prayerLogs,
                            dayMode = dayMode,
                            qadaBank = qadaBank,
                            fasting = fasting,
                            chellehs = chellehs,
                            chellehItems = chellehItems,
                            chellehLogs = chellehLogs,
                            allChellehLogs = allChellehLogs,
                            onAddTask = { t -> scope.launch { repo.addTaskOfflineFirst(t) } },
                            onToggleTask = { t -> scope.launch { repo.toggleTaskDoneToday(t) } },
                            onSetPrayerStatus = { slot, status -> scope.launch { repo.setPrayerStatus(todayIso, slot, status) } },
                            onSetDayMode = { m -> scope.launch { repo.setDayMode(todayIso, m) } },
                            onAdjustQada = { slot, delta -> scope.launch { repo.adjustQada(slot, delta) } },
                            onFullQadaDay = { scope.launch { repo.completeFullQadaDay() } },
                            onSetFasting = { f -> scope.launch { repo.setFasting(todayIso, f) } },
                            onAddChelleh = { title, cType, lines -> scope.launch { repo.addChelleh(title, cType, lines, todayIso) } },
                            onDeleteChelleh = { cid -> scope.launch { repo.deleteChelleh(cid) } },
                            onToggleChellehItem = { cid, iid -> scope.launch { repo.toggleChellehItem(cid, iid, todayIso) } }
                        )
                        3 -> StudyFocusSlide(
                            session = session,
                            sessionPrefs = app.sessionPrefs
                        )
                    }
                }
            }

            // Floating Liquid Glass Top Chrome Bar
            GlissePill(
                isChrome = true,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showAccount = true }
                            .padding(end = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(palette.accent.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Person, contentDescription = "حساب", tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                        Column {
                            Text("Family Rose", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = palette.text)
                            Text(
                                when {
                                    session.hasFamily -> session.displayName ?: session.email ?: "خانواده متصل"
                                    session.isLoggedIn -> "متصل (بدون خانواده)"
                                    else -> "حالت آفلاین • ورود به حساب"
                                },
                                fontSize = 10.sp,
                                color = palette.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (pendingSync > 0) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.amber.copy(alpha = 0.2f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text("${PersianDateUtil.toFaDigits(pendingSync)} صف", fontSize = 10.sp, color = palette.amber)
                            }
                        }
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (isOnline) palette.green else palette.amber,
                            modifier = Modifier.size(17.dp)
                        )
                        IconButton(onClick = { show3DStudio = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = "استودیو سه‌بعدی", tint = palette.accent, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { showThemeStudio = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Palette, contentDescription = "تم", tint = palette.secondary, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            scope.launch {
                                repo.refreshWeatherIfNeeded(force = true)
                                repo.syncNow()
                            }
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "همگام‌سازی", tint = palette.text, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = { showSettings = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات", tint = palette.accent, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }

            // Global Stop-Adhan Banner (visible on ANY slide while Adhan plays!)
            if (adhanPlaying) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 74.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF991B1B))
                        .clickable { AdhanPlaybackService.stop(context) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔊 اذان در حال پخش است...", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text("خاموش کردن", color = Color(0xFFFDE68A), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                }
            }

            // Floating Liquid Glass Bottom Dock (4 Slides)
            GlissePill(
                isChrome = true,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val tabs = listOf(
                        Triple(0, "تقویم و هوا", Icons.Rounded.CalendarMonth),
                        Triple(1, "جدول ۴۰", Icons.Rounded.GridOn),
                        Triple(2, "عبادت", Icons.Rounded.CheckCircle),
                        Triple(3, "مطالعه و صدا", Icons.Rounded.Headphones)
                    )
                    tabs.forEach { (idx, label, icon) ->
                        val active = pagerState.currentPage == idx
                        val activeColor = if (idx == 3) Color(0xFF2DD4BF) else palette.accent
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (active) activeColor.copy(alpha = 0.22f) else Color.Transparent)
                                .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                                .padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                icon,
                                contentDescription = label,
                                tint = if (active) activeColor else palette.muted,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                label,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                color = if (active) activeColor else palette.muted,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            session = session,
            sessionPrefs = app.sessionPrefs,
            weatherApi = repo.weatherApi,
            onSelectCity = { city -> scope.launch { repo.selectCity(city) } },
            onOpenThemeStudio = { showThemeStudio = true },
            onOpen3DStudio = { show3DStudio = true },
            onOpenAccount = { showAccount = true },
            onDismiss = { showSettings = false }
        )
    }

    if (showThemeStudio) {
        ThemeStudioDialog(
            session = session,
            sessionPrefs = app.sessionPrefs,
            onOpen3DStudio = { showThemeStudio = false; show3DStudio = true },
            onDismiss = { showThemeStudio = false }
        )
    }

    if (show3DStudio) {
        StudioDialog(
            session = session,
            sessionPrefs = app.sessionPrefs,
            onDismiss = { show3DStudio = false }
        )
    }

    if (showAccount) {
        AccountAndFamilyDialog(
            session = session,
            repo = repo,
            onDismiss = { showAccount = false }
        )
    }

    if (showReligiousDues) {
        ReligiousDuesDialog(
            session = session,
            sessionPrefs = app.sessionPrefs,
            onDismiss = { showReligiousDues = false }
        )
    }

    activeGreeting?.let { g ->
        OccasionGreetingDialog(
            data = g,
            onDismiss = { activeGreeting = null }
        )
    }
}

private fun checkOnline(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
