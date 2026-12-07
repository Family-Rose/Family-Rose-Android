package ir.familyrose.app.util

import androidx.annotation.RawRes
import ir.familyrose.app.R

enum class AdhanTrack(
    val id: String,
    val titleFa: String,
    val subtitleFa: String,
    @RawRes val rawRes: Int?
) {
    IRAN("adhan_iran", "اذان سنتی ایرانی", "نوای اصیل ایرانی", R.raw.adhan_iran),
    MAKKAH("adhan_makkah", "اذان مکه مکرمه", "مسجدالحرام", R.raw.adhan_makkah),
    MADINAH("adhan_madinah", "اذان مدینه منوره", "مسجدالنبی", R.raw.adhan_madinah),
    AFASY_FAJR("adhan_afasy_fajr", "اذان صبح مشاری العفاسی", "ملایم و مناسب سحر", R.raw.adhan_afasy_fajr),
    IMADI("adhan_imadi", "اذان احمد العمادی", "آرام و دلنشین", R.raw.adhan_imadi),
    CUSTOM_DEVICE("device_ringtone", "صدای انتخابی از گوشی", "فایل یا زنگ دلخواه دستگاه", null);

    companion object {
        fun byId(id: String?): AdhanTrack = entries.firstOrNull { it.id == id } ?: IRAN
    }
}

enum class AmbientCategory(val key: String, val labelFa: String) {
    ALL("all", "همه"),
    NATURE("nature", "طبیعت"),
    WATER("water", "آب و باران"),
    COZY("cozy", "دنج"),
    NIGHT("night", "شب"),
    CITY("city", "شهر و کافه"),
    TRAVEL("travel", "سفر"),
    FOCUS("focus", "تمرکز")
}

data class AmbientSoundDef(
    val id: String,
    val titleFa: String,
    val category: AmbientCategory,
    val iconKey: String,
    @RawRes val rawRes: Int
)

data class QuickMixPreset(
    val id: String,
    val titleFa: String,
    val subtitleFa: String,
    val levels: Map<String, Float>
)

object AudioCatalog {
    val duaAfterAdhanRes: Int = R.raw.dua_after_adhan
    val studyBellRes: Int = R.raw.amb_singing_bowl

    val ambientSounds: List<AmbientSoundDef> = listOf(
        AmbientSoundDef("amb_rain", "باران آرام", AmbientCategory.WATER, "rain", R.raw.amb_rain),
        AmbientSoundDef("amb_rain_window", "باران روی پنجره", AmbientCategory.WATER, "rain_window", R.raw.amb_rain_window),
        AmbientSoundDef("amb_thunder", "رعد و برق", AmbientCategory.WATER, "thunder", R.raw.amb_thunder),
        AmbientSoundDef("amb_waves", "امواج دریا", AmbientCategory.WATER, "waves", R.raw.amb_waves),
        AmbientSoundDef("amb_river", "جریان رودخانه", AmbientCategory.WATER, "river", R.raw.amb_river),
        AmbientSoundDef("amb_waterfall", "آبشار", AmbientCategory.WATER, "waterfall", R.raw.amb_waterfall),
        AmbientSoundDef("amb_birds", "پرندگان جنگل", AmbientCategory.NATURE, "birds", R.raw.amb_birds),
        AmbientSoundDef("amb_forest_wind", "باد میان درختان", AmbientCategory.NATURE, "forest", R.raw.amb_forest_wind),
        AmbientSoundDef("amb_wind", "باد صحرا", AmbientCategory.NATURE, "wind", R.raw.amb_wind),
        AmbientSoundDef("amb_campfire", "آتش اردوگاه", AmbientCategory.COZY, "campfire", R.raw.amb_campfire),
        AmbientSoundDef("amb_clock", "تیک‌تاک ساعت", AmbientCategory.COZY, "clock", R.raw.amb_clock),
        AmbientSoundDef("amb_keyboard", "کیبورد آرام", AmbientCategory.COZY, "keyboard", R.raw.amb_keyboard),
        AmbientSoundDef("amb_night", "شب آرام", AmbientCategory.NIGHT, "night", R.raw.amb_night),
        AmbientSoundDef("amb_crickets", "جیرجیرک شب", AmbientCategory.NIGHT, "crickets", R.raw.amb_crickets),
        AmbientSoundDef("amb_cafe", "فضای کافه", AmbientCategory.CITY, "cafe", R.raw.amb_cafe),
        AmbientSoundDef("amb_library", "کتابخانه", AmbientCategory.CITY, "library", R.raw.amb_library),
        AmbientSoundDef("amb_road", "جاده شبانه", AmbientCategory.CITY, "road", R.raw.amb_road),
        AmbientSoundDef("amb_train", "داخل قطار", AmbientCategory.TRAVEL, "train", R.raw.amb_train),
        AmbientSoundDef("amb_brown_noise", "نویز قهوه‌ای", AmbientCategory.FOCUS, "noise_brown", R.raw.amb_brown_noise),
        AmbientSoundDef("amb_pink_noise", "نویز صورتی", AmbientCategory.FOCUS, "noise_pink", R.raw.amb_pink_noise),
        AmbientSoundDef("amb_alpha", "موج تمرکز آلفا", AmbientCategory.FOCUS, "alpha", R.raw.amb_alpha),
        AmbientSoundDef("amb_singing_bowl", "کاسه تبتی", AmbientCategory.FOCUS, "bowl", R.raw.amb_singing_bowl)
    )

    val quickMixes: List<QuickMixPreset> = listOf(
        QuickMixPreset(
            id = "deep_focus",
            titleFa = "تمرکز عمیق",
            subtitleFa = "نویز قهوه‌ای + باران + آلفا",
            levels = mapOf("amb_brown_noise" to 0.45f, "amb_rain" to 0.35f, "amb_alpha" to 0.25f)
        ),
        QuickMixPreset(
            id = "night_lofi",
            titleFa = "شب آرام",
            subtitleFa = "شب + باران پنجره + ساعت",
            levels = mapOf("amb_night" to 0.45f, "amb_rain_window" to 0.42f, "amb_clock" to 0.22f)
        ),
        QuickMixPreset(
            id = "cafe_study",
            titleFa = "مطالعه در کافه",
            subtitleFa = "کافه + کیبورد + باران",
            levels = mapOf("amb_cafe" to 0.50f, "amb_keyboard" to 0.25f, "amb_rain" to 0.25f)
        ),
        QuickMixPreset(
            id = "nature_calm",
            titleFa = "آرامش طبیعت",
            subtitleFa = "پرندگان + رودخانه + باد",
            levels = mapOf("amb_birds" to 0.45f, "amb_river" to 0.40f, "amb_forest_wind" to 0.35f)
        )
    )

    fun byId(id: String): AmbientSoundDef? = ambientSounds.firstOrNull { it.id == id }
}
