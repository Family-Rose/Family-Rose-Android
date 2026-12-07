package ir.familyrose.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.data.local.TaskEntity
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.util.PersianDateUtil
import kotlinx.coroutines.launch

private val CharcoalBg = Color(0xFF121316)
private val CharcoalCard = Color(0xFF181A1F)
private val BorderSubtle = Color(0xFF2B2E36)
private val DustyRose = Color(0xFFD88C9A)
private val TextPrimary = Color(0xFFF3F4F6)
private val TextMuted = Color(0xFF9CA3AF)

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
                    background = CharcoalBg,
                    surface = CharcoalCard,
                    primary = DustyRose,
                    onBackground = TextPrimary,
                    onSurface = TextPrimary
                )
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    FamilyRoseScreen(app = app)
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
private fun FamilyRoseScreen(app: FamilyRoseApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = app.repository

    val session by app.sessionPrefs.sessionFlow.collectAsState()
    val tasks by repo.observeTasks().collectAsState(initial = emptyList())
    val pendingSync by repo.observePendingSyncCount().collectAsState(initial = 0)

    var isOnline by remember { mutableStateOf(checkOnline(context)) }
    var newTaskTitle by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var syncing by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            app.sessionPrefs.setPersistentNotification(true)
            CalendarStatusService.start(context)
        } else {
            app.sessionPrefs.setPersistentNotification(false)
            statusMsg = "مجوز اعلان داده نشد."
        }
    }

    DisposableEffect(context) {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        val cb = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
                scope.launch { repo.syncNow() }
            }
            override fun onLost(network: Network) {
                isOnline = false
            }
        }
        runCatching { cm?.registerDefaultNetworkCallback(cb) }
        onDispose { runCatching { cm?.unregisterNetworkCallback(cb) } }
    }

    LaunchedEffect(session.isLoggedIn) {
        if (session.isLoggedIn && isOnline) {
            repo.syncNow()
        }
    }

    val jalali = PersianDateUtil.todayJalali()
    val todayIso = jalali.isoDate

    Scaffold(containerColor = CharcoalBg) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("Family Rose", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(jalali.formattedFull(), fontSize = 13.sp, color = DustyRose)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = if (isOnline) Color(0xFF4ADE80) else Color(0xFFFBBF24)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isOnline) "آنلاین" else "آفلاین",
                            fontSize = 12.sp,
                            color = TextMuted
                        )
                        IconButton(onClick = {
                            scope.launch {
                                syncing = true
                                val ok = repo.syncNow()
                                syncing = false
                                statusMsg = if (ok) "همگام‌سازی انجام شد" else "عدم دسترسی به اینترنت یا سرور"
                            }
                        }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "همگام‌سازی", tint = DustyRose)
                        }
                    }
                }
            }

            if (pendingSync > 0 || syncing || statusMsg != null) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(CharcoalCard)
                            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
                            .padding(12.dp)
                    ) {
                        if (pendingSync > 0) {
                            Text(
                                "${PersianDateUtil.toFaDigits(pendingSync)} تغییر در صف آفلاین منتظر اتصال است",
                                fontSize = 12.sp,
                                color = Color(0xFFFBBF24)
                            )
                        }
                        if (syncing) {
                            Text("در حال همگام‌سازی با Supabase...", fontSize = 12.sp, color = DustyRose)
                        }
                        statusMsg?.let { Text(it, fontSize = 12.sp, color = TextMuted) }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CharcoalCard)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = DustyRose)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("نمایش دائمی در نوار اعلان", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                Text("تاریخ شمسی و تعداد کارهای امروز (سبک باد صبا)", fontSize = 11.sp, color = TextMuted)
                            }
                        }
                        Switch(
                            checked = session.persistentNotificationEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPermission(context)) {
                                        notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        app.sessionPrefs.setPersistentNotification(true)
                                        CalendarStatusService.start(context)
                                    }
                                } else {
                                    app.sessionPrefs.setPersistentNotification(false)
                                    CalendarStatusService.stop(context)
                                }
                            }
                        )
                    }
                    val pm = context.getSystemService(PowerManager::class.java)
                    val ignoringBattery = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
                    if (!ignoringBattery) {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("آزادسازی بهینه‌سازی باتری برای بیداری همیشگی", fontSize = 12.sp, color = DustyRose)
                        }
                    }
                }
            }

            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(CharcoalCard)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!session.isLoggedIn) {
                        Text("اتصال حساب Family Rose", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        OutlinedTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = { Text("ایمیل") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = DustyRose)
                        )
                        OutlinedTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = { Text("رمز عبور") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = DustyRose)
                        )
                        Button(
                            onClick = {
                                scope.launch {
                                    syncing = true
                                    val res = repo.signIn(email, password)
                                    syncing = false
                                    statusMsg = res.fold(
                                        onSuccess = { "اتصال با موفقیت انجام شد" },
                                        onFailure = { "خطا در ورود: ${it.message}" }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = DustyRose),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("ورود و همگام‌سازی", color = Color(0xFF121316), fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(session.displayName ?: session.email ?: "کاربر متصل", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                Text("همگام با حساب سایت", fontSize = 11.sp, color = TextMuted)
                            }
                            OutlinedButton(onClick = { scope.launch { repo.signOut() } }) {
                                Text("خروج", fontSize = 12.sp, color = DustyRose)
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newTaskTitle,
                        onValueChange = { newTaskTitle = it },
                        placeholder = { Text("افزودن کار یا برنامه (حتی آفلاین)...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = DustyRose)
                    )
                    Button(
                        onClick = {
                            val title = newTaskTitle
                            newTaskTitle = ""
                            scope.launch { repo.addTaskOfflineFirst(title) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DustyRose)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "افزودن", tint = Color(0xFF121316))
                    }
                }
            }

            items(tasks, key = { it.id }) { task ->
                TaskRowItem(
                    task = task,
                    isDoneToday = task.completedOnDate == todayIso,
                    onToggle = { scope.launch { repo.toggleTaskDoneToday(task) } }
                )
            }
        }
    }
}

@Composable
private fun TaskRowItem(task: TaskEntity, isDoneToday: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CharcoalCard)
            .border(1.dp, if (task.isDirty) Color(0xFFFBBF24) else BorderSubtle, RoundedCornerShape(14.dp))
            .clickable { onToggle() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (isDoneToday) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = if (isDoneToday) Color(0xFF4ADE80) else TextMuted
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(task.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            if (task.isDirty) {
                Text("در صف همگام‌سازی", fontSize = 10.sp, color = Color(0xFFFBBF24))
            }
        }
    }
}

private fun checkOnline(context: Context): Boolean {
    val cm = context.getSystemService(ConnectivityManager::class.java) ?: return false
    val net = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(net) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
