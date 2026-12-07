package ir.familyrose.app.data.remote

import ir.familyrose.app.util.CityInfo
import ir.familyrose.app.util.PersianDateUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

@Serializable
data class OpenMeteoResponse(
    val current: CurrentWeatherDto? = null,
    val hourly: HourlyWeatherDto? = null
)

@Serializable
data class CurrentWeatherDto(
    @SerialName("temperature_2m") val temperature2m: Double = 0.0,
    @SerialName("weather_code") val weatherCode: Int = 0
)

@Serializable
data class HourlyWeatherDto(
    val time: List<String> = emptyList(),
    @SerialName("precipitation_probability") val precipProb: List<Int> = emptyList(),
    val precipitation: List<Double> = emptyList(),
    @SerialName("weather_code") val weatherCode: List<Int> = emptyList()
)

@Serializable
data class GeoSearchResponse(
    val results: List<GeoCityDto> = emptyList()
)

@Serializable
data class GeoCityDto(
    val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val admin1: String? = null,
    val country: String? = null
)

data class WeatherSnapshot(
    val tempLabel: String,
    val conditionLabel: String,
    val forecastLine: String,
    val fetchedAtMs: Long
)

class WeatherApi {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun fetchForCity(lat: Double, lon: Double): Result<WeatherSnapshot> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "https://api.open-meteo.com/v1/forecast" +
                "?latitude=$lat&longitude=$lon" +
                "&current=temperature_2m,weather_code" +
                "&hourly=precipitation_probability,precipitation,weather_code" +
                "&forecast_days=2&timezone=Asia%2FTehran"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val raw = resp.body?.string().orEmpty()
                val parsed = json.decodeFromString<OpenMeteoResponse>(raw)
                val cur = parsed.current ?: error("No weather data")
                val tempInt = cur.temperature2m.roundToInt()
                val cond = wmoToFa(cur.weatherCode)
                val forecastLine = buildTodayToTomorrowNightSummary(parsed.hourly)
                WeatherSnapshot(
                    tempLabel = "${PersianDateUtil.toFaDigits(tempInt)}°",
                    conditionLabel = cond,
                    forecastLine = forecastLine,
                    fetchedAtMs = System.currentTimeMillis()
                )
            }
        }
    }

    suspend fun searchCity(query: String): List<CityInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=8&language=fa"
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching emptyList()
                val parsed = json.decodeFromString<GeoSearchResponse>(resp.body?.string().orEmpty())
                parsed.results.map {
                    CityInfo(
                        id = "geo_${it.id}",
                        nameFa = it.name,
                        provinceFa = listOfNotNull(it.admin1, it.country).joinToString("، "),
                        lat = it.latitude,
                        lon = it.longitude
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun buildTodayToTomorrowNightSummary(hourly: HourlyWeatherDto?): String {
        if (hourly == null || hourly.time.isEmpty()) return "وضعیت تا فردا شب در دسترس نیست"
        val now = LocalDateTime.now(PersianDateUtil.tehranZone)
        val today = now.toLocalDate()
        val tomorrow = today.plusDays(1)

        var maxProb = 0
        var totalPrecip = 0.0
        var hasSnow = false
        val rainSlots = mutableListOf<String>()

        for (i in hourly.time.indices) {
            val dt = runCatching { LocalDateTime.parse(hourly.time[i]) }.getOrNull() ?: continue
            if (dt.isBefore(now.minusMinutes(30))) continue
            if (dt.toLocalDate().isAfter(tomorrow)) continue

            val prob = hourly.precipProb.getOrNull(i) ?: 0
            val mm = hourly.precipitation.getOrNull(i) ?: 0.0
            val code = hourly.weatherCode.getOrNull(i) ?: 0
            if (prob > maxProb) maxProb = prob
            totalPrecip += mm
            if (code in listOf(71, 73, 75, 77, 85, 86)) hasSnow = true

            if (prob >= 35 || mm >= 0.2 || code in 51..99) {
                val period = when {
                    dt.toLocalDate() == today && dt.hour < 18 -> "امروز"
                    dt.toLocalDate() == today -> "امشب"
                    dt.hour < 12 -> "فردا صبح"
                    dt.hour < 18 -> "فردا ظهر"
                    else -> "فردا شب"
                }
                if (period !in rainSlots) rainSlots.add(period)
            }
        }

        return if (rainSlots.isEmpty()) {
            val dominantCode = hourly.weatherCode.firstOrNull() ?: 0
            if (dominantCode <= 1) "تا فردا شب بارندگی نیست • آسمان صاف"
            else "تا فردا شب بارندگی پیش‌بینی نمی‌شود"
        } else {
            val kind = if (hasSnow) "بارش برف/باران" else "بارندگی"
            val whenText = rainSlots.take(3).joinToString(" و ")
            "احتمال $kind در $whenText (تا ${PersianDateUtil.toFaDigits(maxProb)}٪)"
        }
    }

    private fun wmoToFa(code: Int): String = when (code) {
        0 -> "صاف"
        1, 2 -> "کمی ابری"
        3 -> "ابری"
        45, 48 -> "مه‌آلود"
        51, 53, 55, 56, 57 -> "نم‌نم باران"
        61, 63, 65, 66, 67, 80, 81, 82 -> "بارانی"
        71, 73, 75, 77, 85, 86 -> "برفی"
        95, 96, 99 -> "رعدوبرق"
        else -> "متغیر"
    }
}
