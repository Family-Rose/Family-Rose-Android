package ir.familyrose.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.util.PersianDateUtil
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as FamilyRoseApp

        if (app.sessionPrefs.current().persistentNotificationEnabled && hasNotifPermission(this)) {
            CalendarStatusService.start(this)
        }

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = AppColors.Bg,
                    surface = AppColors.Card,
                    primary = AppColors.Rose,
                    onBackground = AppColors.Text,
                    onSurface = AppColors.Text
                )
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FamilyRoseRootScreen(app = app)
                }
            }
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
private fun FamilyRoseRootScreen(app: FamilyRoseApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = app.repository
    val todayIso = remember { PersianDateUtil.todayIso() }

    val session by app.sessionPrefs.sessionFlow.collectAsState()
    val tasks by repo.observeTasks().collectAsState(initial = emptyList())
    val prayerLogs by repo.observePrayers(todayIso).collectAsState(initial = emptyList())
    val dayMode by repo.observeDayMode(todayIso).collectAsState(initial = null)
    val qadaBank by repo.observeQadaBank().collectAsState(initial = emptyList())
    val fasting by repo.observeFasting(todayIso).collectAsState(initial = null)
    val chellehs by repo.observeChellehs().collectAsState(initial = emptyList())
    val chellehItems by repo.observeChellehItems().collectAsState(initial = emptyList())
    val chellehLogs by repo.observeChellehLogs(todayIso).collectAsState(initial = emptyList())
    val discRows by repo.observeDisciplineRows().collectAsState(initial = emptyList())
    val discLogs by repo.observeDisciplineLogs().collectAsState(initial = emptyList())
    val personalEvents by repo.observePersonalEvents().collectAsState(initial = emptyList())
    val pendingSync by repo.observePendingSyncCount().collectAsState(initial = 0)

    var isOnline by remember { mutableStateOf(checkOnline(context)) }
    var showSettings by remember { mutableStateOf(false) }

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

    LaunchedEffect(session.isLoggedIn, isOnline) {
        if (isOnline) {
            repo.refreshWeatherIfNeeded(force = false)
            if (session.isLoggedIn) repo.syncNow()
        }
    }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 3 })

    Scaffold(
        containerColor = AppColors.Bg,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.Card)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Family Rose", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = AppColors.Text)
                    Text(
                        if (session.isLoggedIn) (session.displayName ?: "حساب متصل") else "حالت آفلاین محلی",
                        fontSize = 11.sp,
                        color = AppColors.Rose
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (pendingSync > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(AppColors.Amber.copy(alpha = 0.2f))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("${PersianDateUtil.toFaDigits(pendingSync)} در صف", fontSize = 10.sp, color = AppColors.Amber)
                        }
                    }
                    Icon(
                        imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (isOnline) AppColors.Green else AppColors.Amber,
                        modifier = Modifier.size(18.dp)
                    )
                    IconButton(onClick = {
                        scope.launch {
                            repo.refreshWeatherIfNeeded(force = true)
                            repo.syncNow()
                        }
                    }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "همگام‌سازی", tint = AppColors.Text, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = { showSettings = true }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Settings, contentDescription = "تنظیمات", tint = AppColors.Rose, modifier = Modifier.size(20.dp))
                    }
                }
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.Card)
                    .border(0.5.dp, AppColors.Border)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val tabs = listOf(
                    Triple(0, "تقویم و هوا", Icons.Rounded.CalendarMonth),
                    Triple(1, "جدول ۴۰ روزه", Icons.Rounded.GridOn),
                    Triple(2, "عبادت و روزمره", Icons.Rounded.CheckCircle)
                )
                tabs.forEach { (idx, label, icon) ->
                    val active = pagerState.currentPage == idx
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) AppColors.Rose.copy(alpha = 0.18f) else Color.Transparent)
                            .clickable { scope.launch { pagerState.animateScrollToPage(idx) } }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(icon, contentDescription = label, tint = if (active) AppColors.Rose else AppColors.Muted, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.height(2.dp))
                        Text(label, fontSize = 11.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal, color = if (active) AppColors.Rose else AppColors.Muted)
                    }
                }
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) { page ->
            when (page) {
                0 -> CalendarSlide(
                    session = session,
                    personalEvents = personalEvents,
                    onRefreshWeather = { scope.launch { repo.refreshWeatherIfNeeded(force = true) } },
                    onAddPersonalEvent = { title, cat, calType, m, d, y, color, rec, notify ->
                        scope.launch { repo.addPersonalEvent(title, cat, calType, m, d, y, color, rec, notify) }
                    },
                    onDeletePersonalEvent = { id -> scope.launch { repo.deletePersonalEvent(id) } }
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
                    tasks = tasks,
                    prayerLogs = prayerLogs,
                    dayMode = dayMode,
                    qadaBank = qadaBank,
                    fasting = fasting,
                    chellehs = chellehs,
                    chellehItems = chellehItems,
                    chellehLogs = chellehLogs,
                    onAddTask = { t -> scope.launch { repo.addTaskOfflineFirst(t) } },
                    onToggleTask = { t -> scope.launch { repo.toggleTaskDoneToday(t) } },
                    onSetPrayerStatus = { slot, status -> scope.launch { repo.setPrayerStatus(todayIso, slot, status) } },
                    onSetDayMode = { m -> scope.launch { repo.setDayMode(todayIso, m) } },
                    onAdjustQada = { slot, delta -> scope.launch { repo.adjustQada(slot, delta) } },
                    onFullQadaDay = { scope.launch { repo.completeFullQadaDay() } },
                    onSetFasting = { f -> scope.launch { repo.setFasting(todayIso, f) } },
                    onAddChelleh = { title, cType, lines -> scope.launch { repo.addChelleh(title, cType, lines, todayIso) } },
                    onToggleChellehItem = { cid, iid -> scope.launch { repo.toggleChellehItem(cid, iid, todayIso) } }
                )
            }
        }
    }

    if (showSettings) {
        SettingsDialog(
            session = session,
            sessionPrefs = app.sessionPrefs,
            weatherApi = repo.weatherApi,
            onSelectCity = { city -> scope.launch { repo.selectCity(city) } },
            onSignIn = { e, p -> repo.signIn(e, p) },
            onSignOut = { scope.launch { repo.signOut() } },
            onDismiss = { showSettings = false }
        )
    }
}

private fun checkOnline(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
