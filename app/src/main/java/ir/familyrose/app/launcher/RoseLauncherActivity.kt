package ir.familyrose.app.launcher

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.LauncherApps
import android.os.Bundle
import android.os.PowerManager
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.lifecycleScope
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.launcher.data.InstalledAppsRepository
import ir.familyrose.app.launcher.data.LauncherPrefs
import ir.familyrose.app.launcher.model.InstalledAppItem
import ir.familyrose.app.launcher.ui.RoseLauncherScreen
import ir.familyrose.app.launcher.ui.clearIconBitmapCache
import ir.familyrose.app.studio.engine.ParallaxSensorHub
import ir.familyrose.app.studio.ui.StudioDialog
import ir.familyrose.app.ui.FamilyRoseTypography
import ir.familyrose.app.ui.MainActivity
import ir.familyrose.app.ui.ProvideRoseTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen 3D Multi-Layered Custom Launcher (Home App).
 * - Standard CATEGORY_HOME + CATEGORY_DEFAULT, zero root required.
 * - Stops gyroscope + animation loop immediately when paused or screen turns off.
 * - Preserves Family Rose MainActivity separately so users can switch back anytime.
 */
class RoseLauncherActivity : ComponentActivity() {
    private lateinit var launcherPrefs: LauncherPrefs
    private lateinit var appsRepo: InstalledAppsRepository
    private lateinit var sensorHub: ParallaxSensorHub
    private var packageCallback: LauncherApps.Callback? = null

    private var allApps by mutableStateOf<List<InstalledAppItem>>(emptyList())
    private var drawerOpen by mutableStateOf(false)
    private var settingsOpen by mutableStateOf(false)
    private var studioOpen by mutableStateOf(false)
    private var isForegroundActive by mutableStateOf(false)
    private var screenInteractive by mutableStateOf(true)

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                    sensorHub.stop()
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenInteractive = true
                    if (isForegroundActive && launcherPrefs.current().parallaxIntensity > 0.02f) {
                        sensorHub.start()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as FamilyRoseApp
        launcherPrefs = LauncherPrefs(this)
        appsRepo = InstalledAppsRepository(this)
        sensorHub = ParallaxSensorHub(this)

        val pm = getSystemService(PowerManager::class.java)
        screenInteractive = pm?.isInteractive ?: true

        androidx.core.content.ContextCompat.registerReceiver(
            this,
            screenReceiver,
            IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            },
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED
        )

        packageCallback = appsRepo.registerPackageCallback {
            clearIconBitmapCache()
            reloadApps()
        }

        // Pressing Back on a Home App closes overlays first instead of exiting the launcher
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    studioOpen -> studioOpen = false
                    settingsOpen -> settingsOpen = false
                    drawerOpen -> drawerOpen = false
                }
            }
        })

        reloadApps()

        setContent {
            val session by app.sessionPrefs.sessionFlow.collectAsState()
            val config by launcherPrefs.configFlow.collectAsState()

            LaunchedEffect(config.pinnedComponents) {
                reloadApps()
            }

            // Battery-conscious frame loop (ONLY runs when foreground + screen ON)
            var tiltX by remember { mutableFloatStateOf(0f) }
            var tiltY by remember { mutableFloatStateOf(0f) }
            var timeSec by remember { mutableFloatStateOf(0f) }
            val startMs = remember { SystemClock.elapsedRealtime() }

            LaunchedEffect(isForegroundActive, screenInteractive, config.animateBackground, config.parallaxIntensity) {
                if (!isForegroundActive || !screenInteractive) {
                    sensorHub.stop()
                    return@LaunchedEffect
                }
                if (config.parallaxIntensity > 0.02f) sensorHub.start() else sensorHub.stop()

                val needsContinuousLoop = config.animateBackground || config.parallaxIntensity > 0.02f
                while (needsContinuousLoop && isForegroundActive && screenInteractive) {
                    tiltX = sensorHub.tiltX
                    tiltY = sensorHub.tiltY
                    timeSec = (SystemClock.elapsedRealtime() - startMs) / 1000f
                    delay(33L) // ~30 fps smooth, battery-friendly
                }
            }

            val dockApps = remember(allApps, config.pinnedComponents) {
                val pinned = config.pinnedComponents.mapNotNull { key ->
                    allApps.firstOrNull { it.componentKey == key }
                }
                if (pinned.isNotEmpty()) pinned else appsRepo.smartDefaultDock(allApps)
            }

            ProvideRoseTheme(session) {
                MaterialTheme(
                    typography = FamilyRoseTypography,
                    colorScheme = darkColorScheme()
                ) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        RoseLauncherScreen(
                            config = config,
                            session = session,
                            apps = allApps,
                            dockApps = dockApps,
                            tiltX = tiltX,
                            tiltY = tiltY,
                            timeSec = timeSec,
                            drawerOpen = drawerOpen,
                            settingsOpen = settingsOpen,
                            selfPackage = packageName,
                            onSetDrawerOpen = { drawerOpen = it },
                            onSetSettingsOpen = { settingsOpen = it },
                            onLaunchApp = { appsRepo.launch(it) },
                            onTogglePin = { launcherPrefs.togglePinned(it.componentKey) },
                            onAppInfo = { appsRepo.openAppInfo(it) },
                            onUninstall = { appsRepo.requestUninstall(it) },
                            onUpdateConfig = { transform -> launcherPrefs.update(transform) },
                            onResetConfig = { launcherPrefs.resetDefaults() },
                            onOpenFamilyRoseApp = {
                                startActivity(Intent(this@RoseLauncherActivity, MainActivity::class.java))
                            },
                            onOpen3DStudio = { studioOpen = true }
                        )

                        if (studioOpen) {
                            StudioDialog(
                                session = session,
                                sessionPrefs = app.sessionPrefs,
                                onDismiss = { studioOpen = false }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Pressing Home again while already on launcher closes overlays cleanly
        drawerOpen = false
        settingsOpen = false
        studioOpen = false
    }

    override fun onResume() {
        super.onResume()
        isForegroundActive = true
        val pm = getSystemService(PowerManager::class.java)
        screenInteractive = pm?.isInteractive ?: true
        if (screenInteractive && launcherPrefs.current().parallaxIntensity > 0.02f) {
            sensorHub.start()
        }
        reloadApps()
    }

    override fun onPause() {
        isForegroundActive = false
        sensorHub.stop()
        super.onPause()
    }

    override fun onDestroy() {
        sensorHub.stop()
        runCatching { unregisterReceiver(screenReceiver) }
        appsRepo.unregisterPackageCallback(packageCallback)
        super.onDestroy()
    }

    private fun reloadApps() {
        lifecycleScope.launch {
            val pinned = launcherPrefs.current().pinnedComponents.toSet()
            allApps = appsRepo.loadApps(pinned)
        }
    }
}
