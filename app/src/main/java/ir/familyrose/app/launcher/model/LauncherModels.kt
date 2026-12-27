package ir.familyrose.app.launcher.model

import android.content.ComponentName
import android.graphics.drawable.Drawable
import kotlinx.serialization.Serializable

@Serializable
enum class LauncherLayoutMode(val id: String, val labelFa: String, val descFa: String) {
    STACKED_CARDS("stacked_cards", "کارت‌های لایه‌ای", "قفسه‌های شیشه‌ای شناور با عمق، مقیاس و چرخش نرم"),
    MINIMAL_RAIL("minimal_rail", "مینیمال + ریل اپ‌ها", "فضای آرام و ساعت درشت همراه با ریل اسکرولی سریع"),
    ORBITAL_CANVAS("orbital_canvas", "بوم مداری آزاد", "حلقه‌های سه‌بعدی تعاملی و چرخش با زاویه گوشی");

    companion object {
        fun byId(id: String?): LauncherLayoutMode =
            entries.firstOrNull { it.id == id } ?: STACKED_CARDS
    }
}

@Serializable
enum class LauncherScrollAxis(val id: String, val labelFa: String) {
    VERTICAL("vertical", "عمودی"),
    HORIZONTAL("horizontal", "افقی");

    companion object {
        fun byId(id: String?): LauncherScrollAxis =
            entries.firstOrNull { it.id == id } ?: VERTICAL
    }
}

@Serializable
data class LauncherConfig(
    val layoutMode: String = LauncherLayoutMode.STACKED_CARDS.id,
    val scrollAxis: String = LauncherScrollAxis.VERTICAL.id,
    val parallaxIntensity: Float = 0.72f, // 0f..1f
    val depthBlurIntensity: Float = 0.68f, // 0f..1f
    val animateBackground: Boolean = true,
    val showDock: Boolean = true,
    val showClockHero: Boolean = true,
    val showPrayerWidget: Boolean = true,
    val showPersianDigits: Boolean = true,
    val themePresetId: String = "midnight_rose",
    val pinnedComponents: List<String> = emptyList()
) {
    fun layoutModeEnum(): LauncherLayoutMode = LauncherLayoutMode.byId(layoutMode)
    fun scrollAxisEnum(): LauncherScrollAxis = LauncherScrollAxis.byId(scrollAxis)
}

enum class AppCategoryBucket(val labelFa: String, val sortOrder: Int) {
    PINNED("برگزیده‌ها", 0),
    FAMILY_ROSE("خانواده رز", 1),
    SOCIAL("ارتباط و پیام", 2),
    MEDIA("رسانه و تصویر", 3),
    PRODUCTIVITY("کار و ابزار", 4),
    GAMES("بازی و سرگرمی", 5),
    OTHER("سایر برنامه‌ها", 6)
}

data class InstalledAppItem(
    val componentKey: String,
    val componentName: ComponentName,
    val packageName: String,
    val label: String,
    val icon: Drawable?,
    val category: AppCategoryBucket,
    val isPinned: Boolean = false
)
