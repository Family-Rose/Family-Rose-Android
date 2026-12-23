package ir.familyrose.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ir.familyrose.app.R
import ir.familyrose.app.data.local.UserSession

val VazirmatnFontFamily = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold),
    Font(R.font.vazirmatn_extrabold, FontWeight.ExtraBold)
)

val FamilyRoseTypography = androidx.compose.material3.Typography(
    displaySmall = TextStyle(fontFamily = VazirmatnFontFamily, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontFamily = VazirmatnFontFamily, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = VazirmatnFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = VazirmatnFontFamily, fontWeight = FontWeight.Bold, fontSize = 15.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = VazirmatnFontFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = VazirmatnFontFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = VazirmatnFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = VazirmatnFontFamily, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = VazirmatnFontFamily, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 14.sp)
)

enum class ThemePresetOption(val id: String, val labelFa: String, val previewHex: String) {
    LIQUID_GLASS("liquid_glass", "شیشه‌ای مدرن", "#38BDF8"),
    DUSTY_ROSE("dusty_rose", "رز دودی", "#D88C9A"),
    DESERT_SAND("desert_sand", "شن صحرا", "#E6A85C"),
    LAVENDER("lavender", "اسطوخودوس", "#B794F4");

    companion object {
        fun byId(id: String?): ThemePresetOption = entries.firstOrNull { it.id == id } ?: LIQUID_GLASS
    }
}

enum class NotifThemeOption(
    val id: String,
    val labelFa: String,
    val startHex: String,
    val endHex: String,
    val accentHex: String
) {
    DYNAMIC("dynamic", "پویا با نماز و هوا", "#182338", "#3B1D36", "#E295A4"),
    MIDNIGHT_ROSE("midnight_rose", "شب رز", "#1E1420", "#4A2035", "#F472B6"),
    EMERALD("emerald", "زمردی اسلامی", "#0B241E", "#134E4A", "#34D399"),
    ROYAL_NAVY("royal_navy", "لاجوردی پرستاره", "#0D1B38", "#1E3A8A", "#60A5FA"),
    GOLDEN("golden", "طلایی گرم", "#24190C", "#5C3A14", "#FBBF24");

    companion object {
        fun byId(id: String?): NotifThemeOption = entries.firstOrNull { it.id == id } ?: DYNAMIC
    }
}

data class RosePalette(
    val bg: Color,
    val card: Color,
    val glassVeil: Color,
    val soft: Color,
    val border: Color,
    val accent: Color,
    val secondary: Color,
    val green: Color,
    val amber: Color,
    val red: Color,
    val sky: Color,
    val text: Color,
    val muted: Color,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color,
    val isDark: Boolean,
    val glassIntensity: Float,
    val cornerBaseDp: Int,
    val animateBackground: Boolean
)

private data class ThemeToneSpec(
    val bg: Color,
    val card: Color,
    val soft: Color,
    val border: Color,
    val accent: Color,
    val secondary: Color,
    val orb1: Color,
    val orb2: Color,
    val orb3: Color
)

fun buildRosePalette(session: UserSession): RosePalette {
    val preset = ThemePresetOption.byId(session.themePreset)
    val dark = session.isDarkMode
    val intensity = session.glassIntensity.coerceIn(0.2f, 1.0f)
    val customAccent = session.customAccentHex.takeIf { it.isNotBlank() }?.let { parseHexColor(it) }
    val cornerBase = if (session.cornerStyle == "squircle") 22 else 14

    val spec = when (preset) {
        ThemePresetOption.LIQUID_GLASS -> if (dark) {
            ThemeToneSpec(
                Color(0xFF0A0D16), Color(0xFF141928), Color(0xFF1C2336), Color(0xFF2B354D),
                Color(0xFFE295A4), Color(0xFF38BDF8),
                Color(0xFF2563EB), Color(0xFFDB2777), Color(0xFF06B6D4)
            )
        } else {
            ThemeToneSpec(
                Color(0xFFF2F5FC), Color(0xFFFFFFFF), Color(0xFFE7ECF7), Color(0xFFD0D8EA),
                Color(0xFFC24D6B), Color(0xFF0284C7),
                Color(0xFF93C5FD), Color(0xFFF9A8D4), Color(0xFF67E8F9)
            )
        }
        ThemePresetOption.DUSTY_ROSE -> if (dark) {
            ThemeToneSpec(
                Color(0xFF130E13), Color(0xFF1D151D), Color(0xFF291E28), Color(0xFF3D2C3A),
                Color(0xFFD88C9A), Color(0xFFF59E0B),
                Color(0xFFBE185D), Color(0xFF7C3AED), Color(0xFFD97706)
            )
        } else {
            ThemeToneSpec(
                Color(0xFFFDF5F7), Color(0xFFFFFFFF), Color(0xFFF6E7EB), Color(0xFFE4CAD2),
                Color(0xFFB44C69), Color(0xFFD97706),
                Color(0xFFFBCFE8), Color(0xFFDDD6FE), Color(0xFFFDE68A)
            )
        }
        ThemePresetOption.DESERT_SAND -> if (dark) {
            ThemeToneSpec(
                Color(0xFF13110C), Color(0xFF1E1A13), Color(0xFF2A241A), Color(0xFF3F3626),
                Color(0xFFE6A85C), Color(0xFF34D399),
                Color(0xFFD97706), Color(0xFF9A3412), Color(0xFF059669)
            )
        } else {
            ThemeToneSpec(
                Color(0xFFFAF6EE), Color(0xFFFFFFFF), Color(0xFFF1E9DA), Color(0xFFE0D2BC),
                Color(0xFFB46927), Color(0xFF059669),
                Color(0xFFFCD34D), Color(0xFFFDBA74), Color(0xFF6EE7B7)
            )
        }
        ThemePresetOption.LAVENDER -> if (dark) {
            ThemeToneSpec(
                Color(0xFF0F0E19), Color(0xFF181628), Color(0xFF232038), Color(0xFF342F52),
                Color(0xFFB794F4), Color(0xFFF472B6),
                Color(0xFF6D28D9), Color(0xFFDB2777), Color(0xFF3B82F6)
            )
        } else {
            ThemeToneSpec(
                Color(0xFFF5F3FF), Color(0xFFFFFFFF), Color(0xFFEDE9FE), Color(0xFFD8D0FA),
                Color(0xFF7C3AED), Color(0xFFDB2777),
                Color(0xFFC4B5FD), Color(0xFFF9A8D4), Color(0xFF93C5FD)
            )
        }
    }
    val bg = spec.bg
    val baseCard = spec.card
    val soft = spec.soft
    val border = spec.border
    val defaultAccent = spec.accent
    val secondary = spec.secondary
    val orb1 = spec.orb1
    val orb2 = spec.orb2
    val orb3 = spec.orb3

    val veilAlpha = if (dark) {
        (0.55f + (1f - intensity) * 0.35f).coerceIn(0.45f, 0.90f)
    } else {
        (0.68f + (1f - intensity) * 0.25f).coerceIn(0.60f, 0.94f)
    }

    return RosePalette(
        bg = bg,
        card = baseCard.copy(alpha = veilAlpha),
        glassVeil = baseCard.copy(alpha = (veilAlpha - 0.14f).coerceAtLeast(0.32f)),
        soft = soft.copy(alpha = if (dark) 0.72f else 0.85f),
        border = if (dark) Color.White.copy(alpha = 0.14f) else border,
        accent = customAccent ?: defaultAccent,
        secondary = secondary,
        green = if (dark) Color(0xFF4ADE80) else Color(0xFF15803D),
        amber = if (dark) Color(0xFFFBBF24) else Color(0xFFB45309),
        red = if (dark) Color(0xFFF87171) else Color(0xFFDC2626),
        sky = if (dark) Color(0xFF60A5FA) else Color(0xFF0284C7),
        text = if (dark) Color(0xFFF3F4F6) else Color(0xFF111827),
        muted = if (dark) Color(0xFFA1A8B8) else Color(0xFF6B7280),
        orb1 = orb1,
        orb2 = orb2,
        orb3 = orb3,
        isDark = dark,
        glassIntensity = intensity,
        cornerBaseDp = cornerBase,
        animateBackground = session.animateBackground
    )
}

object ActiveThemeHolder {
    var palette by mutableStateOf(buildRosePalette(UserSession()))
}

val LocalRosePalette = staticCompositionLocalOf { ActiveThemeHolder.palette }

object AppColors {
    val Bg: Color get() = ActiveThemeHolder.palette.bg
    val Card: Color get() = ActiveThemeHolder.palette.card
    val Soft: Color get() = ActiveThemeHolder.palette.soft
    val Border: Color get() = ActiveThemeHolder.palette.border
    val Rose: Color get() = ActiveThemeHolder.palette.accent
    val Green: Color get() = ActiveThemeHolder.palette.green
    val Amber: Color get() = ActiveThemeHolder.palette.amber
    val Red: Color get() = ActiveThemeHolder.palette.red
    val Sky: Color get() = ActiveThemeHolder.palette.sky
    val Text: Color get() = ActiveThemeHolder.palette.text
    val Muted: Color get() = ActiveThemeHolder.palette.muted
}

@Composable
fun ProvideRoseTheme(session: UserSession, content: @Composable () -> Unit) {
    val palette = buildRosePalette(session)
    ActiveThemeHolder.palette = palette
    CompositionLocalProvider(LocalRosePalette provides palette) {
        content()
    }
}

val EventColorSwatches = listOf(
    "#D88C9A", // Dusty Rose
    "#38BDF8", // Cyan Glass
    "#F59E0B", // Gold
    "#10B981", // Emerald
    "#3B82F6", // Blue
    "#A855F7", // Purple
    "#EC4899", // Pink
    "#EF4444", // Crimson
    "#14B8A6"  // Teal
)

fun parseHexColor(hex: String, fallback: Color = Color(0xFFD88C9A)): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(hex))
    }.getOrDefault(fallback)
}
