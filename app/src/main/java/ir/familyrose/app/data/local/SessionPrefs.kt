package ir.familyrose.app.data.local

import android.content.Context
import ir.familyrose.app.util.CityCatalog
import ir.familyrose.app.util.CityInfo
import ir.familyrose.app.util.PrayerSlot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class UserSession(
    val accessToken: String? = null,
    val refreshToken: String? = null,
    val userId: String? = null,
    val email: String? = null,
    val familyId: String? = null,
    val memberId: String? = null,
    val displayName: String? = null,
    val gender: String = "male",
    val memberType: String = "member",
    val birthDate: String? = null,
    val accentHex: String = "#D88C9A",
    val persistentNotificationEnabled: Boolean = true,
    val occasionNotificationEnabled: Boolean = true,
    val cityId: String = "tehran",
    val cityNameFa: String = "تهران",
    val cityLat: Double = 35.6892,
    val cityLon: Double = 51.3890,
    val hijriOffsetDays: Int = 0,
    val adhanMasterEnabled: Boolean = true,
    val prayerFollowUp30mEnabled: Boolean = true,
    val adhanRingtoneUri: String? = null,
    val adhanTrackId: String = "adhan_iran",
    val fajrAdhanTrackId: String = "adhan_afasy_fajr",
    val adhanFullScreenEnabled: Boolean = true,
    val adhanPlayMode: String = "screen_off_only", // screen_off_only | always | silent_notif
    val adhanTimeOffsetMinutes: Int = 0,
    val adhanFajr: Boolean = true,
    val adhanDhuhr: Boolean = true,
    val adhanAsr: Boolean = false,
    val adhanMaghrib: Boolean = true,
    val adhanIsha: Boolean = false,
    // Lifetime Prayer Jar & Qada Vessel
    val lifetimePrayersBaseline: Int = 0,
    val qadaInitialTotal: Int = 0,
    // Occasion Greeting Card
    val occasionGreetingPopupEnabled: Boolean = true,
    val lastGreetingShownDate: String = "",
    // Religious Financial Year (Khoms / Zakat / Custom Dues)
    val khomsEnabled: Boolean = false,
    val khomsMonth: Int = 12,
    val khomsDay: Int = 28,
    val zakatFitrEnabled: Boolean = true,
    val religiousDuesJson: String = "[]",
    val weatherTemp: String = "",
    val weatherCondition: String = "",
    val weatherForecastLine: String = "",
    val weatherUpdatedMs: Long = 0L,
    val matrixPeriod: Int = 0,
    val lastSyncAtMs: Long = 0L,
    // Theme Studio (Liquid Glass)
    val themePreset: String = "liquid_glass",
    val isDarkMode: Boolean = true,
    val glassIntensity: Float = 0.72f,
    val cornerStyle: String = "squircle", // squircle | rounded
    val animateBackground: Boolean = true,
    val customAccentHex: String = "",
    // Custom Notification Styling
    val notifTheme: String = "dynamic", // dynamic | midnight_rose | emerald | royal_navy | golden
    // Study & Ambient Mixer
    val studyWorkMinutes: Int = 25,
    val studyBreakMinutes: Int = 5,
    val studyTodayMinutes: Int = 0,
    val studyTodayDate: String = "",
    val savedMixesJson: String = "[]",
    // 3D UI & Wallpaper Studio (opt-in, completely reversible)
    val studioSceneJson: String = ""
) {
    val isLoggedIn: Boolean get() = !accessToken.isNullOrBlank()
    val hasFamily: Boolean get() = !accessToken.isNullOrBlank() && !familyId.isNullOrBlank()

    fun isAdhanEnabledFor(slot: PrayerSlot): Boolean {
        if (!adhanMasterEnabled) return false
        return when (slot) {
            PrayerSlot.FAJR -> adhanFajr
            PrayerSlot.DHUHR -> adhanDhuhr
            PrayerSlot.ASR -> adhanAsr
            PrayerSlot.MAGHRIB -> adhanMaghrib
            PrayerSlot.ISHA -> adhanIsha
        }
    }

    fun trackIdFor(slot: PrayerSlot): String =
        if (slot == PrayerSlot.FAJR) fajrAdhanTrackId else adhanTrackId

    fun cityInfo(): CityInfo = CityInfo(cityId, cityNameFa, "", cityLat, cityLon)
}

class SessionPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("family_rose_session", Context.MODE_PRIVATE)
    private val _sessionFlow = MutableStateFlow(readSession())
    val sessionFlow: StateFlow<UserSession> = _sessionFlow.asStateFlow()

    fun current(): UserSession = _sessionFlow.value

    private fun readSession(): UserSession {
        val defaultCity = CityCatalog.cities.first()
        return UserSession(
            accessToken = prefs.getString("access_token", null),
            refreshToken = prefs.getString("refresh_token", null),
            userId = prefs.getString("user_id", null),
            email = prefs.getString("email", null),
            familyId = prefs.getString("family_id", null),
            memberId = prefs.getString("member_id", null),
            displayName = prefs.getString("display_name", null),
            gender = prefs.getString("gender", "male") ?: "male",
            memberType = prefs.getString("member_type", "member") ?: "member",
            birthDate = prefs.getString("birth_date", null),
            accentHex = prefs.getString("accent_hex", "#D88C9A") ?: "#D88C9A",
            persistentNotificationEnabled = prefs.getBoolean("persistent_notif", true),
            occasionNotificationEnabled = prefs.getBoolean("occasion_notif", true),
            cityId = prefs.getString("city_id", defaultCity.id) ?: defaultCity.id,
            cityNameFa = prefs.getString("city_name_fa", defaultCity.nameFa) ?: defaultCity.nameFa,
            cityLat = Double.fromBits(prefs.getLong("city_lat_bits", defaultCity.lat.toRawBits())),
            cityLon = Double.fromBits(prefs.getLong("city_lon_bits", defaultCity.lon.toRawBits())),
            hijriOffsetDays = prefs.getInt("hijri_offset", 0),
            adhanMasterEnabled = prefs.getBoolean("adhan_master", true),
            prayerFollowUp30mEnabled = prefs.getBoolean("prayer_followup_30m", true),
            adhanRingtoneUri = prefs.getString("adhan_ringtone_uri", null),
            adhanTrackId = prefs.getString("adhan_track_id", "adhan_iran") ?: "adhan_iran",
            fajrAdhanTrackId = prefs.getString("fajr_adhan_track_id", "adhan_afasy_fajr") ?: "adhan_afasy_fajr",
            adhanFullScreenEnabled = prefs.getBoolean("adhan_fullscreen", true),
            adhanPlayMode = prefs.getString("adhan_play_mode", "screen_off_only") ?: "screen_off_only",
            adhanTimeOffsetMinutes = prefs.getInt("adhan_time_offset_min", 0),
            adhanFajr = prefs.getBoolean("adhan_fajr", true),
            adhanDhuhr = prefs.getBoolean("adhan_dhuhr", true),
            adhanAsr = prefs.getBoolean("adhan_asr", false),
            adhanMaghrib = prefs.getBoolean("adhan_maghrib", true),
            adhanIsha = prefs.getBoolean("adhan_isha", false),
            lifetimePrayersBaseline = prefs.getInt("lifetime_prayers_base", 0),
            qadaInitialTotal = prefs.getInt("qada_initial_total", 0),
            occasionGreetingPopupEnabled = prefs.getBoolean("occasion_greeting_popup", true),
            lastGreetingShownDate = prefs.getString("last_greeting_date", "") ?: "",
            khomsEnabled = prefs.getBoolean("khoms_enabled", false),
            khomsMonth = prefs.getInt("khoms_month", 12),
            khomsDay = prefs.getInt("khoms_day", 28),
            zakatFitrEnabled = prefs.getBoolean("zakat_fitr_enabled", true),
            religiousDuesJson = prefs.getString("religious_dues_json", "[]") ?: "[]",
            weatherTemp = prefs.getString("weather_temp", "") ?: "",
            weatherCondition = prefs.getString("weather_cond", "") ?: "",
            weatherForecastLine = prefs.getString("weather_forecast", "") ?: "",
            weatherUpdatedMs = prefs.getLong("weather_updated_ms", 0L),
            matrixPeriod = prefs.getInt("matrix_period", 0),
            lastSyncAtMs = prefs.getLong("last_sync_ms", 0L),
            themePreset = prefs.getString("theme_preset", "liquid_glass") ?: "liquid_glass",
            isDarkMode = prefs.getBoolean("is_dark_mode", true),
            glassIntensity = prefs.getFloat("glass_intensity", 0.72f),
            cornerStyle = prefs.getString("corner_style", "squircle") ?: "squircle",
            animateBackground = prefs.getBoolean("animate_bg", true),
            customAccentHex = prefs.getString("custom_accent_hex", "") ?: "",
            notifTheme = prefs.getString("notif_theme", "dynamic") ?: "dynamic",
            studyWorkMinutes = prefs.getInt("study_work_min", 25),
            studyBreakMinutes = prefs.getInt("study_break_min", 5),
            studyTodayMinutes = prefs.getInt("study_today_min", 0),
            studyTodayDate = prefs.getString("study_today_date", "") ?: "",
            savedMixesJson = prefs.getString("saved_mixes_json", "[]") ?: "[]",
            studioSceneJson = prefs.getString("studio_scene_json", "") ?: ""
        )
    }

    fun saveAuth(
        accessToken: String,
        refreshToken: String,
        userId: String,
        email: String,
        familyId: String?,
        memberId: String?,
        displayName: String?,
        gender: String?,
        memberType: String? = null,
        birthDate: String? = null,
        accentHex: String? = null
    ) {
        prefs.edit()
            .putString("access_token", accessToken)
            .putString("refresh_token", refreshToken)
            .putString("user_id", userId)
            .putString("email", email)
            .putString("family_id", familyId)
            .putString("member_id", memberId)
            .putString("display_name", displayName)
            .putString("gender", gender ?: "male")
            .putString("member_type", memberType ?: "member")
            .putString("birth_date", birthDate)
            .putString("accent_hex", accentHex ?: "#D88C9A")
            .apply()
        _sessionFlow.value = readSession()
    }

    fun updateProfileLocal(displayName: String, gender: String, birthDate: String?, accentHex: String) {
        prefs.edit()
            .putString("display_name", displayName)
            .putString("gender", gender)
            .putString("birth_date", birthDate)
            .putString("accent_hex", accentHex)
            .apply()
        _sessionFlow.value = readSession()
    }

    fun updateTokens(accessToken: String, refreshToken: String) {
        prefs.edit()
            .putString("access_token", accessToken)
            .putString("refresh_token", refreshToken)
            .apply()
        _sessionFlow.value = readSession()
    }

    fun setCity(city: CityInfo) {
        prefs.edit()
            .putString("city_id", city.id)
            .putString("city_name_fa", city.nameFa)
            .putLong("city_lat_bits", city.lat.toRawBits())
            .putLong("city_lon_bits", city.lon.toRawBits())
            .apply()
        _sessionFlow.value = readSession()
    }

    fun setWeather(temp: String, cond: String, forecastLine: String, updatedMs: Long) {
        prefs.edit()
            .putString("weather_temp", temp)
            .putString("weather_cond", cond)
            .putString("weather_forecast", forecastLine)
            .putLong("weather_updated_ms", updatedMs)
            .apply()
        _sessionFlow.value = readSession()
    }

    fun setHijriOffset(offset: Int) {
        prefs.edit().putInt("hijri_offset", offset.coerceIn(-2, 2)).apply()
        _sessionFlow.value = readSession()
    }

    fun setPersistentNotification(enabled: Boolean) {
        prefs.edit().putBoolean("persistent_notif", enabled).apply()
        _sessionFlow.value = readSession()
    }

    fun setOccasionNotification(enabled: Boolean) {
        prefs.edit().putBoolean("occasion_notif", enabled).apply()
        _sessionFlow.value = readSession()
    }

    fun setAdhanMaster(enabled: Boolean) {
        prefs.edit().putBoolean("adhan_master", enabled).apply()
        _sessionFlow.value = readSession()
    }

    fun setPrayerFollowUp30m(enabled: Boolean) {
        prefs.edit().putBoolean("prayer_followup_30m", enabled).apply()
        _sessionFlow.value = readSession()
    }

    fun setAdhanRingtoneUri(uri: String?) {
        prefs.edit().putString("adhan_ringtone_uri", uri).apply()
        _sessionFlow.value = readSession()
    }

    fun setAdhanTrackId(trackId: String) {
        prefs.edit().putString("adhan_track_id", trackId).apply()
        _sessionFlow.value = readSession()
    }

    fun setFajrAdhanTrackId(trackId: String) {
        prefs.edit().putString("fajr_adhan_track_id", trackId).apply()
        _sessionFlow.value = readSession()
    }

    fun setAdhanFullScreen(enabled: Boolean) {
        prefs.edit().putBoolean("adhan_fullscreen", enabled).apply()
        _sessionFlow.value = readSession()
    }

    fun setAdhanPlayMode(mode: String) {
        prefs.edit().putString("adhan_play_mode", mode).apply()
        _sessionFlow.value = readSession()
    }

    fun setAdhanTimeOffset(minutes: Int) {
        prefs.edit().putInt("adhan_time_offset_min", minutes.coerceIn(-15, 15)).apply()
        _sessionFlow.value = readSession()
    }

    fun setLifetimePrayersBaseline(count: Int) {
        prefs.edit().putInt("lifetime_prayers_base", count.coerceAtLeast(0)).apply()
        _sessionFlow.value = readSession()
    }

    fun setQadaInitialTotal(count: Int) {
        prefs.edit().putInt("qada_initial_total", count.coerceAtLeast(0)).apply()
        _sessionFlow.value = readSession()
    }

    fun setOccasionGreetingPopup(enabled: Boolean) {
        prefs.edit().putBoolean("occasion_greeting_popup", enabled).apply()
        _sessionFlow.value = readSession()
    }

    fun setLastGreetingShownDate(isoDate: String) {
        prefs.edit().putString("last_greeting_date", isoDate).apply()
        _sessionFlow.value = readSession()
    }

    fun setKhomsConfig(enabled: Boolean, month: Int, day: Int) {
        prefs.edit()
            .putBoolean("khoms_enabled", enabled)
            .putInt("khoms_month", month.coerceIn(1, 12))
            .putInt("khoms_day", day.coerceIn(1, 30))
            .apply()
        _sessionFlow.value = readSession()
    }

    fun setZakatFitrEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("zakat_fitr_enabled", enabled).apply()
        _sessionFlow.value = readSession()
    }

    fun setReligiousDuesJson(jsonStr: String) {
        prefs.edit().putString("religious_dues_json", jsonStr).apply()
        _sessionFlow.value = readSession()
    }

    fun setAdhanForSlot(slot: PrayerSlot, enabled: Boolean) {
        val key = when (slot) {
            PrayerSlot.FAJR -> "adhan_fajr"
            PrayerSlot.DHUHR -> "adhan_dhuhr"
            PrayerSlot.ASR -> "adhan_asr"
            PrayerSlot.MAGHRIB -> "adhan_maghrib"
            PrayerSlot.ISHA -> "adhan_isha"
        }
        prefs.edit().putBoolean(key, enabled).apply()
        _sessionFlow.value = readSession()
    }

    fun setMatrixPeriod(period: Int) {
        prefs.edit().putInt("matrix_period", period.coerceAtLeast(0)).apply()
        _sessionFlow.value = readSession()
    }

    fun setLastSync(ms: Long) {
        prefs.edit().putLong("last_sync_ms", ms).apply()
        _sessionFlow.value = readSession()
    }

    fun setThemePreset(preset: String) {
        prefs.edit().putString("theme_preset", preset).apply()
        _sessionFlow.value = readSession()
    }

    fun setDarkMode(dark: Boolean) {
        prefs.edit().putBoolean("is_dark_mode", dark).apply()
        _sessionFlow.value = readSession()
    }

    fun setGlassIntensity(value: Float) {
        prefs.edit().putFloat("glass_intensity", value.coerceIn(0.2f, 1.0f)).apply()
        _sessionFlow.value = readSession()
    }

    fun setCornerStyle(style: String) {
        prefs.edit().putString("corner_style", style).apply()
        _sessionFlow.value = readSession()
    }

    fun setAnimateBackground(animate: Boolean) {
        prefs.edit().putBoolean("animate_bg", animate).apply()
        _sessionFlow.value = readSession()
    }

    fun setCustomAccentHex(hex: String) {
        prefs.edit().putString("custom_accent_hex", hex).apply()
        _sessionFlow.value = readSession()
    }

    fun setNotifTheme(theme: String) {
        prefs.edit().putString("notif_theme", theme).apply()
        _sessionFlow.value = readSession()
    }

    fun setStudyDurations(workMinutes: Int, breakMinutes: Int) {
        prefs.edit()
            .putInt("study_work_min", workMinutes.coerceIn(5, 120))
            .putInt("study_break_min", breakMinutes.coerceIn(1, 45))
            .apply()
        _sessionFlow.value = readSession()
    }

    fun addStudyMinutesToday(todayIso: String, deltaMin: Int) {
        val current = current()
        val prev = if (current.studyTodayDate == todayIso) current.studyTodayMinutes else 0
        prefs.edit()
            .putString("study_today_date", todayIso)
            .putInt("study_today_min", prev + deltaMin.coerceAtLeast(0))
            .apply()
        _sessionFlow.value = readSession()
    }

    fun setSavedMixesJson(jsonStr: String) {
        prefs.edit().putString("saved_mixes_json", jsonStr).apply()
        _sessionFlow.value = readSession()
    }

    fun setStudioSceneJson(jsonStr: String) {
        prefs.edit().putString("studio_scene_json", jsonStr).apply()
        _sessionFlow.value = readSession()
    }

    fun revertStudioToDefaultTheme() {
        prefs.edit()
            .putString("custom_accent_hex", "")
            .putString("theme_preset", "liquid_glass")
            .putString("notif_theme", "dynamic")
            .putFloat("glass_intensity", 0.72f)
            .putBoolean("animate_bg", true)
            .apply()
        _sessionFlow.value = readSession()
    }

    fun clearAuthKeepDeviceSettings() {
        prefs.edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("user_id")
            .remove("email")
            .remove("family_id")
            .remove("member_id")
            .remove("display_name")
            .remove("birth_date")
            .putString("gender", "male")
            .putString("member_type", "member")
            .apply()
        _sessionFlow.value = readSession()
    }
}
