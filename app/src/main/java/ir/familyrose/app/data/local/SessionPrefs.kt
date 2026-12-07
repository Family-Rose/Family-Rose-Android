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
    val adhanFajr: Boolean = true,
    val adhanDhuhr: Boolean = true,
    val adhanAsr: Boolean = false,
    val adhanMaghrib: Boolean = true,
    val adhanIsha: Boolean = false,
    val weatherTemp: String = "",
    val weatherCondition: String = "",
    val weatherForecastLine: String = "",
    val weatherUpdatedMs: Long = 0L,
    val matrixPeriod: Int = 0,
    val lastSyncAtMs: Long = 0L
) {
    val isLoggedIn: Boolean get() = !accessToken.isNullOrBlank() && !familyId.isNullOrBlank()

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
            adhanFajr = prefs.getBoolean("adhan_fajr", true),
            adhanDhuhr = prefs.getBoolean("adhan_dhuhr", true),
            adhanAsr = prefs.getBoolean("adhan_asr", false),
            adhanMaghrib = prefs.getBoolean("adhan_maghrib", true),
            adhanIsha = prefs.getBoolean("adhan_isha", false),
            weatherTemp = prefs.getString("weather_temp", "") ?: "",
            weatherCondition = prefs.getString("weather_cond", "") ?: "",
            weatherForecastLine = prefs.getString("weather_forecast", "") ?: "",
            weatherUpdatedMs = prefs.getLong("weather_updated_ms", 0L),
            matrixPeriod = prefs.getInt("matrix_period", 0),
            lastSyncAtMs = prefs.getLong("last_sync_ms", 0L)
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
        gender: String?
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

    fun clearAuthKeepDeviceSettings() {
        prefs.edit()
            .remove("access_token")
            .remove("refresh_token")
            .remove("user_id")
            .remove("email")
            .remove("family_id")
            .remove("member_id")
            .remove("display_name")
            .putString("gender", "male")
            .apply()
        _sessionFlow.value = readSession()
    }
}
