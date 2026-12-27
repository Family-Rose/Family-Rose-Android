package ir.familyrose.app.studio.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class StudioSceneConfig(
    val schemaVersion: Int = 1,
    val studioEnabled: Boolean = false,
    val presetId: String = "midnight_rose",
    val nameFa: String = "رز نیمه‌شب",
    val seedHex: String = "#E295A4",
    val secondaryHex: String = "#38BDF8",
    val bgTopHex: String = "#0A0F1F",
    val bgBottomHex: String = "#26132E",
    val sceneStyle: String = "liquid_orbs", // liquid_orbs | starfield_geometry | horizon_layers
    val syncWithPrayerSky: Boolean = true,
    val depthIntensity: Float = 0.72f,     // 0f..1f
    val animSpeed: Float = 0.55f,          // 0f..1f (0 = static low power)
    val clockMode: String = "smart",       // smart | always | none
    val clockStyle: String = "glass_bold", // glass_bold | minimal_thin | persian_classic | vertical_split
    val clockScale: Float = 1.0f,          // 0.7f..1.35f
    val clockVerticalBias: Float = 0.30f,  // 0.16f..0.72f
    val showPersianDigits: Boolean = true,
    val use24Hour: Boolean = true,
    val showDatesBelowClock: Boolean = true,
    val showNextPrayerChip: Boolean = true,
    val syncAppTheme: Boolean = true,
    val syncSystemColors: Boolean = true,
    val updatedAtMs: Long = 0L
)

object StudioPresets {
    val all: List<StudioSceneConfig> = listOf(
        StudioSceneConfig(
            presetId = "midnight_rose",
            nameFa = "رز نیمه‌شب",
            seedHex = "#E295A4",
            secondaryHex = "#38BDF8",
            bgTopHex = "#090D1B",
            bgBottomHex = "#2A1432",
            sceneStyle = "liquid_orbs",
            syncWithPrayerSky = false,
            depthIntensity = 0.75f,
            animSpeed = 0.55f,
            clockStyle = "glass_bold"
        ),
        StudioSceneConfig(
            presetId = "horizon_sky",
            nameFa = "افق اذان",
            seedHex = "#F472B6",
            secondaryHex = "#FBBF24",
            bgTopHex = "#0E1730",
            bgBottomHex = "#4C1D42",
            sceneStyle = "horizon_layers",
            syncWithPrayerSky = true,
            depthIntensity = 0.80f,
            animSpeed = 0.45f,
            clockStyle = "minimal_thin"
        ),
        StudioSceneConfig(
            presetId = "emerald_dome",
            nameFa = "گنبد زمردی",
            seedHex = "#34D399",
            secondaryHex = "#FBBF24",
            bgTopHex = "#051916",
            bgBottomHex = "#0D3530",
            sceneStyle = "starfield_geometry",
            syncWithPrayerSky = false,
            depthIntensity = 0.82f,
            animSpeed = 0.50f,
            clockStyle = "persian_classic"
        ),
        StudioSceneConfig(
            presetId = "desert_gold",
            nameFa = "طلای کویر",
            seedHex = "#F59E0B",
            secondaryHex = "#FB923C",
            bgTopHex = "#1A1109",
            bgBottomHex = "#3D2212",
            sceneStyle = "horizon_layers",
            syncWithPrayerSky = false,
            depthIntensity = 0.70f,
            animSpeed = 0.35f,
            clockStyle = "vertical_split"
        ),
        StudioSceneConfig(
            presetId = "lavender_prism",
            nameFa = "منشور یاسی",
            seedHex = "#C084FC",
            secondaryHex = "#F472B6",
            bgTopHex = "#0D0A1E",
            bgBottomHex = "#2A1542",
            sceneStyle = "liquid_orbs",
            syncWithPrayerSky = false,
            depthIntensity = 0.85f,
            animSpeed = 0.65f,
            clockStyle = "glass_bold"
        )
    )

    val seedSwatches = listOf(
        "#E295A4", "#38BDF8", "#34D399", "#FBBF24",
        "#C084FC", "#FB7185", "#14B8A6", "#F97316"
    )

    val sceneStyles = listOf(
        "liquid_orbs" to "گوی‌های شیشه‌ای",
        "horizon_layers" to "افق چندلایه",
        "starfield_geometry" to "هندسه اسلامی و ستاره"
    )

    val clockModes = listOf(
        "smart" to "هوشمند (قفل بدون تکرار)",
        "always" to "تمام‌ساعت روی هر دو صفحه",
        "none" to "بدون ساعت"
    )

    val clockStyles = listOf(
        "glass_bold" to "شیشه‌ای برجسته",
        "minimal_thin" to "مینیمال ظریف",
        "persian_classic" to "کلاسیک فارسی",
        "vertical_split" to "عمودی مدرن"
    )

    fun byId(id: String?): StudioSceneConfig =
        all.firstOrNull { it.presetId == id } ?: all.first()
}

object StudioConfigCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun decode(raw: String?): StudioSceneConfig {
        if (raw.isNullOrBlank()) return StudioSceneConfig()
        return runCatching { json.decodeFromString<StudioSceneConfig>(raw) }
            .getOrDefault(StudioSceneConfig())
    }

    fun encode(config: StudioSceneConfig): String = json.encodeToString(config)

    fun exportShareText(config: StudioSceneConfig): String =
        "FRTHEME:" + encode(config.copy(studioEnabled = true, updatedAtMs = System.currentTimeMillis()))

    fun importShareText(raw: String): Result<StudioSceneConfig> = runCatching {
        val cleaned = raw.trim().removePrefix("FRTHEME:").trim()
        require(cleaned.startsWith("{") && cleaned.endsWith("}")) { "فرمت کد تم نامعتبر است" }
        val decoded = json.decodeFromString<StudioSceneConfig>(cleaned)
        decoded.copy(
            depthIntensity = decoded.depthIntensity.coerceIn(0f, 1f),
            animSpeed = decoded.animSpeed.coerceIn(0f, 1f),
            clockScale = decoded.clockScale.coerceIn(0.7f, 1.35f),
            clockVerticalBias = decoded.clockVerticalBias.coerceIn(0.16f, 0.72f),
            updatedAtMs = System.currentTimeMillis()
        )
    }
}
