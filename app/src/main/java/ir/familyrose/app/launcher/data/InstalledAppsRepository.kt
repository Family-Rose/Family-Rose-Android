package ir.familyrose.app.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Process
import android.os.UserHandle
import android.provider.Settings
import ir.familyrose.app.launcher.model.AppCategoryBucket
import ir.familyrose.app.launcher.model.InstalledAppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

/**
 * Loads launchable apps via [LauncherApps] (with [PackageManager] fallback)
 * and keeps icon/category metadata cleanly organized for the layered 3D launcher.
 * Uses `<queries>` in AndroidManifest rather than restricted QUERY_ALL_PACKAGES.
 */
class InstalledAppsRepository(private val context: Context) {
    private val appContext = context.applicationContext
    private val launcherApps = appContext.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
    private val pm: PackageManager = appContext.packageManager
    private val collator = Collator.getInstance(Locale("fa", "IR")).apply {
        strength = Collator.PRIMARY
    }

    suspend fun loadApps(pinnedKeys: Set<String>): List<InstalledAppItem> = withContext(Dispatchers.IO) {
        val collected = LinkedHashMap<String, InstalledAppItem>()

        // Preferred API: LauncherApps (respects work profiles & launchable activities)
        runCatching {
            val activities = launcherApps?.getActivityList(null, Process.myUserHandle()).orEmpty()
            for (info in activities) {
                val cn = info.componentName
                val key = cn.flattenToShortString()
                val label = info.label?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: info.applicationInfo.packageName
                val icon = runCatching { info.getBadgedIcon(0) }.getOrNull()
                    ?: runCatching { info.getIcon(0) }.getOrNull()
                val category = classify(info.applicationInfo, label, key in pinnedKeys)
                collected[key] = InstalledAppItem(
                    componentKey = key,
                    componentName = cn,
                    packageName = info.applicationInfo.packageName,
                    label = label,
                    icon = icon,
                    category = category,
                    isPinned = key in pinnedKeys
                )
            }
        }

        // Fallback / supplemental via PackageManager queryIntentActivities
        if (collected.isEmpty()) {
            runCatching {
                val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                val resolves = pm.queryIntentActivities(intent, 0)
                for (ri in resolves) {
                    val actInfo = ri.activityInfo ?: continue
                    val cn = ComponentName(actInfo.packageName, actInfo.name)
                    val key = cn.flattenToShortString()
                    if (collected.containsKey(key)) continue
                    val label = runCatching { ri.loadLabel(pm).toString().trim() }
                        .getOrNull().takeUnless { it.isNullOrEmpty() } ?: actInfo.packageName
                    val icon = runCatching { ri.loadIcon(pm) }.getOrNull()
                    val category = classify(actInfo.applicationInfo, label, key in pinnedKeys)
                    collected[key] = InstalledAppItem(
                        componentKey = key,
                        componentName = cn,
                        packageName = actInfo.packageName,
                        label = label,
                        icon = icon,
                        category = category,
                        isPinned = key in pinnedKeys
                    )
                }
            }
        }

        collected.values.sortedWith(
            compareBy<InstalledAppItem> { if (it.isPinned) 0 else 1 }
                .thenBy { it.category.sortOrder }
                .thenBy(collator) { it.label }
        )
    }

    fun registerPackageCallback(onChanged: () -> Unit): LauncherApps.Callback? {
        val la = launcherApps ?: return null
        val cb = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = onChanged()
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = onChanged()
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = onChanged()
            override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = onChanged()
            override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) = onChanged()
        }
        return runCatching {
            la.registerCallback(cb)
            cb
        }.getOrNull()
    }

    fun unregisterPackageCallback(callback: LauncherApps.Callback?) {
        if (callback == null) return
        runCatching { launcherApps?.unregisterCallback(callback) }
    }

    fun launch(item: InstalledAppItem): Boolean {
        val viaLauncherApps = runCatching {
            launcherApps?.startMainActivity(item.componentName, Process.myUserHandle(), null, null)
            true
        }.getOrDefault(false)
        if (viaLauncherApps) return true
        return runCatching {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
                component = item.componentName
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openAppInfo(item: InstalledAppItem) {
        runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${item.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }

    fun requestUninstall(item: InstalledAppItem) {
        if (item.packageName == appContext.packageName) return
        runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:${item.packageName}")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(intent)
        }
    }

    /** Picks smart default dock apps if user has not pinned any yet. */
    fun smartDefaultDock(apps: List<InstalledAppItem>): List<InstalledAppItem> {
        val priorityHints = listOf(
            appContext.packageName,
            "dialer", "phone", "contacts", "messaging", "mms", "telegram", "whatsapp",
            "camera", "chrome", "browser", "gallery", "photos", "settings"
        )
        val picked = mutableListOf<InstalledAppItem>()
        for (hint in priorityHints) {
            if (picked.size >= 5) break
            val match = apps.firstOrNull { app ->
                app !in picked && (
                    app.packageName.contains(hint, ignoreCase = true) ||
                        app.componentKey.contains(hint, ignoreCase = true)
                    )
            }
            if (match != null) picked.add(match)
        }
        if (picked.size < 5) {
            for (app in apps) {
                if (picked.size >= 5) break
                if (app !in picked) picked.add(app)
            }
        }
        return picked
    }

    private fun classify(appInfo: ApplicationInfo, label: String, isPinned: Boolean): AppCategoryBucket {
        if (isPinned) return AppCategoryBucket.PINNED
        val pkg = appInfo.packageName.lowercase(Locale.US)
        if (pkg == appContext.packageName) return AppCategoryBucket.FAMILY_ROSE
        return when (appInfo.category) {
            ApplicationInfo.CATEGORY_GAME -> AppCategoryBucket.GAMES
            ApplicationInfo.CATEGORY_SOCIAL -> AppCategoryBucket.SOCIAL
            ApplicationInfo.CATEGORY_AUDIO,
            ApplicationInfo.CATEGORY_VIDEO,
            ApplicationInfo.CATEGORY_IMAGE -> AppCategoryBucket.MEDIA
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> AppCategoryBucket.PRODUCTIVITY
            else -> when {
                pkg.contains("telegram") || pkg.contains("whatsapp") || pkg.contains("instagram") ||
                    pkg.contains("dialer") || pkg.contains("phone") || pkg.contains("mms") ||
                    pkg.contains("message") || pkg.contains("sms") || pkg.contains("eitaa") ||
                    pkg.contains("rubika") || pkg.contains("bale") -> AppCategoryBucket.SOCIAL
                pkg.contains("camera") || pkg.contains("gallery") || pkg.contains("photo") ||
                    pkg.contains("music") || pkg.contains("video") || pkg.contains("youtube") ||
                    pkg.contains("spotify") || pkg.contains("aparat") -> AppCategoryBucket.MEDIA
                pkg.contains("chrome") || pkg.contains("browser") || pkg.contains("calc") ||
                    pkg.contains("clock") || pkg.contains("calendar") || pkg.contains("notes") ||
                    pkg.contains("mail") || pkg.contains("gmail") || pkg.contains("maps") ||
                    pkg.contains("settings") || pkg.contains("file") || label.contains("تنظیمات") -> AppCategoryBucket.PRODUCTIVITY
                else -> AppCategoryBucket.OTHER
            }
        }
    }
}
