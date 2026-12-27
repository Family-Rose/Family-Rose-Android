package ir.familyrose.app.studio.engine

import android.app.WallpaperColors
import android.graphics.Color
import android.os.Build
import ir.familyrose.app.studio.model.StudioSceneConfig
import ir.familyrose.app.util.DailyPrayerTimes
import java.time.LocalTime
import kotlin.math.roundToInt

data class ResolvedScenePalette(
    val bgTop: Int,
    val bgBottom: Int,
    val primary: Int,
    val secondary: Int,
    val tertiary: Int,
    val skyLabelFa: String
)

object ScenePaletteEngine {

    fun safeParseColor(hex: String?, fallback: Int): Int {
        if (hex.isNullOrBlank()) return fallback
        return runCatching { Color.parseColor(hex.trim()) }.getOrDefault(fallback)
    }

    fun blendColors(a: Int, b: Int, t: Float): Int {
        val f = t.coerceIn(0f, 1f)
        val ar = Color.red(a); val ag = Color.green(a); val ab = Color.blue(a)
        val br = Color.red(b); val bg = Color.green(b); val bb = Color.blue(b)
        return Color.rgb(
            (ar + (br - ar) * f).roundToInt(),
            (ag + (bg - ag) * f).roundToInt(),
            (ab + (bb - ab) * f).roundToInt()
        )
    }

    fun withAlpha(color: Int, alpha01: Float): Int =
        Color.argb((alpha01.coerceIn(0f, 1f) * 255f).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))

    /**
     * Resolves final colors for both preview and live wallpaper.
     * When [StudioSceneConfig.syncWithPrayerSky] is true, subtly shifts the sky horizon
     * gradient across Fajr -> Sunrise -> Dhuhr -> Asr -> Maghrib -> Isha.
     */
    fun resolve(config: StudioSceneConfig, now: LocalTime, times: DailyPrayerTimes?): ResolvedScenePalette {
        val userPrimary = safeParseColor(config.seedHex, Color.parseColor("#E295A4"))
        val userSecondary = safeParseColor(config.secondaryHex, Color.parseColor("#38BDF8"))
        val userBgTop = safeParseColor(config.bgTopHex, Color.parseColor("#090D1B"))
        val userBgBottom = safeParseColor(config.bgBottomHex, Color.parseColor("#2A1432"))

        if (!config.syncWithPrayerSky || times == null) {
            return ResolvedScenePalette(
                bgTop = userBgTop,
                bgBottom = userBgBottom,
                primary = userPrimary,
                secondary = userSecondary,
                tertiary = blendColors(userPrimary, userSecondary, 0.5f),
                skyLabelFa = "تم ثابت استودیو"
            )
        }

        val (skyTop, skyBottom, skyAccent, label) = when {
            now.isBefore(times.fajr) -> Quad(
                Color.parseColor("#060A18"),
                Color.parseColor("#18163A"),
                Color.parseColor("#A78BFA"),
                "سحر و شب"
            )
            now.isBefore(times.sunrise) -> Quad(
                Color.parseColor("#101A3B"),
                Color.parseColor("#542A54"),
                Color.parseColor("#38BDF8"),
                "افق صبح"
            )
            now.isBefore(times.dhuhr) -> Quad(
                Color.parseColor("#0D2C4A"),
                Color.parseColor("#155E63"),
                Color.parseColor("#FDE68A"),
                "روشنایی بامداد"
            )
            now.isBefore(times.asr) -> Quad(
                Color.parseColor("#0A253C"),
                Color.parseColor("#124E5B"),
                Color.parseColor("#34D399"),
                "آسمان ظهر"
            )
            now.isBefore(times.maghrib) -> Quad(
                Color.parseColor("#1E1A32"),
                Color.parseColor("#6B3221"),
                Color.parseColor("#FB923C"),
                "نور طلایی عصر"
            )
            now.isBefore(times.isha) -> Quad(
                Color.parseColor("#140D26"),
                Color.parseColor("#6B2142"),
                Color.parseColor("#F472B6"),
                "شفق مغرب"
            )
            else -> Quad(
                Color.parseColor("#070B19"),
                Color.parseColor("#241538"),
                Color.parseColor("#C084FC"),
                "آسمان عشاء"
            )
        }

        return ResolvedScenePalette(
            bgTop = blendColors(userBgTop, skyTop, 0.72f),
            bgBottom = blendColors(userBgBottom, skyBottom, 0.76f),
            primary = blendColors(userPrimary, skyAccent, 0.55f),
            secondary = blendColors(userSecondary, skyAccent, 0.35f),
            tertiary = blendColors(userPrimary, skyTop, 0.30f),
            skyLabelFa = label
        )
    }

    /**
     * Broadcasts primary/secondary/tertiary colors to Android Material You (Monet)
     * so Quick Settings, System UI, supported apps, and stock Lock Screen clock match the studio theme.
     */
    fun toWallpaperColors(palette: ResolvedScenePalette): WallpaperColors? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return null
        val p = Color.valueOf(palette.primary)
        val s = Color.valueOf(palette.secondary)
        val t = Color.valueOf(palette.tertiary)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            WallpaperColors(p, s, t, WallpaperColors.HINT_SUPPORTS_DARK_THEME)
        } else {
            WallpaperColors(p, s, t)
        }
    }

    /** Picks the closest matching notification theme preset for seamless bar harmony. */
    fun closestNotifThemeId(config: StudioSceneConfig): String = when {
        config.syncWithPrayerSky -> "dynamic"
        config.seedHex.equals("#34D399", true) || config.seedHex.equals("#14B8A6", true) -> "emerald"
        config.seedHex.equals("#38BDF8", true) -> "royal_navy"
        config.seedHex.equals("#F59E0B", true) || config.seedHex.equals("#FBBF24", true) || config.seedHex.equals("#F97316", true) -> "golden"
        else -> "midnight_rose"
    }

    private data class Quad(val a: Int, val b: Int, val c: Int, val label: String)
}
