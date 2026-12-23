package ir.familyrose.app.util

import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class CityInfo(
    val id: String,
    val nameFa: String,
    val provinceFa: String,
    val lat: Double,
    val lon: Double
)

enum class PrayerSlot(val key: String, val labelFa: String) {
    FAJR("fajr", "صبح"),
    DHUHR("dhuhr", "ظهر"),
    ASR("asr", "عصر"),
    MAGHRIB("maghrib", "مغرب"),
    ISHA("isha", "عشاء")
}

data class DailyPrayerTimes(
    val date: LocalDate,
    val fajr: LocalTime,
    val sunrise: LocalTime,
    val dhuhr: LocalTime,
    val asr: LocalTime,
    val maghrib: LocalTime,
    val isha: LocalTime
) {
    fun timeFor(slot: PrayerSlot): LocalTime = when (slot) {
        PrayerSlot.FAJR -> fajr
        PrayerSlot.DHUHR -> dhuhr
        PrayerSlot.ASR -> asr
        PrayerSlot.MAGHRIB -> maghrib
        PrayerSlot.ISHA -> isha
    }

    fun nextPrayer(now: LocalTime): Pair<PrayerSlot, LocalTime> {
        val ordered = listOf(
            PrayerSlot.FAJR to fajr,
            PrayerSlot.DHUHR to dhuhr,
            PrayerSlot.ASR to asr,
            PrayerSlot.MAGHRIB to maghrib,
            PrayerSlot.ISHA to isha
        )
        return ordered.firstOrNull { it.second.isAfter(now) } ?: (PrayerSlot.FAJR to fajr)
    }

    companion object {
        fun formatFa(t: LocalTime): String =
            PersianDateUtil.toFaDigits("%02d:%02d".format(t.hour, t.minute))
    }
}

object CityCatalog {
    val cities = listOf(
        CityInfo("tehran", "تهران", "تهران", 35.6892, 51.3890),
        CityInfo("salmas", "سلماس", "آذربایجان غربی", 38.1973, 44.7653),
        CityInfo("urmia", "ارومیه", "آذربایجان غربی", 37.5527, 45.0761),
        CityInfo("tabriz", "تبریز", "آذربایجان شرقی", 38.0962, 46.2738),
        CityInfo("mashhad", "مشهد", "خراسان رضوی", 36.2605, 59.6168),
        CityInfo("isfahan", "اصفهان", "اصفهان", 32.6539, 51.6660),
        CityInfo("shiraz", "شیراز", "فارس", 29.5918, 52.5837),
        CityInfo("qom", "قم", "قم", 34.6416, 50.8746),
        CityInfo("karaj", "کرج", "البرز", 35.8400, 50.9391),
        CityInfo("ahvaz", "اهواز", "خوزستان", 31.3183, 48.6706),
        CityInfo("rasht", "رشت", "گیلان", 37.2808, 49.5832),
        CityInfo("kerman", "کرمان", "کرمان", 30.2839, 57.0834),
        CityInfo("yazd", "یزد", "یزد", 31.8974, 54.3569),
        CityInfo("hamedan", "همدان", "همدان", 34.7983, 48.5148),
        CityInfo("ardabil", "اردبیل", "اردبیل", 38.2498, 48.2933),
        CityInfo("zanjan", "زنجان", "زنجان", 36.6736, 48.4787),
        CityInfo("qazvin", "قزوین", "قزوین", 36.2797, 50.0049),
        CityInfo("kermanshah", "کرمانشاه", "کرمانشاه", 34.3142, 47.0650),
        CityInfo("bandar_abbas", "بندرعباس", "هرمزگان", 27.1865, 56.2808),
        CityInfo("sari", "ساری", "مازندران", 36.5633, 53.0601),
        CityInfo("sanandaj", "سنندج", "کردستان", 35.3119, 46.9960),
        CityInfo("bushehr", "بوشهر", "بوشهر", 28.9234, 50.8203),
        CityInfo("gorgan", "گرگان", "گلستان", 36.8427, 54.4439),
        CityInfo("khorramabad", "خرم‌آباد", "لرستان", 33.4878, 48.3558),
        CityInfo("khoy", "خوی", "آذربایجان غربی", 38.5504, 44.9535)
    )

    fun byIdOrName(idOrName: String?): CityInfo {
        if (idOrName.isNullOrBlank()) return cities.first()
        return cities.firstOrNull { it.id.equals(idOrName, true) || it.nameFa == idOrName } ?: cities.first()
    }
}

/**
 * Astronomical prayer time calculator using Institute of Geophysics, University of Tehran method.
 * Fajr angle: 17.7 deg | Maghrib angle: 4.5 deg | Isha angle: 14.0 deg | Asr shadow factor: 1.0
 */
object PrayerTimeCalculator {
    private const val FAJR_ANGLE = 17.7
    private const val MAGHRIB_ANGLE = 4.5
    private const val ISHA_ANGLE = 14.0
    private const val SUNRISE_ANGLE = 0.833
    private const val TZ_HOURS = 3.5

    fun calculate(date: LocalDate, lat: Double, lon: Double, offsetMinutes: Int = 0): DailyPrayerTimes {
        val jd = julianDate(date.year, date.monthValue, date.dayOfMonth) - lon / (15.0 * 24.0)
        val (decl, eqt) = sunPosition(jd + 0.5)
        val dhuhrHours = 12.0 + TZ_HOURS - lon / 15.0 - eqt

        val sunriseH = dhuhrHours - hourAngle(lat, decl, -SUNRISE_ANGLE)
        val sunsetH = dhuhrHours + hourAngle(lat, decl, -SUNRISE_ANGLE)
        val fajrH = dhuhrHours - hourAngle(lat, decl, -FAJR_ANGLE)
        val asrAlt = Math.toDegrees(atan2(1.0, 1.0 + tan(Math.toRadians(kotlin.math.abs(lat - decl)))))
        val asrH = dhuhrHours + hourAngle(lat, decl, asrAlt)
        val maghribH = dhuhrHours + hourAngle(lat, decl, -MAGHRIB_ANGLE)
        val ishaH = dhuhrHours + hourAngle(lat, decl, -ISHA_ANGLE)

        val delta = offsetMinutes.toLong()
        return DailyPrayerTimes(
            date = date,
            fajr = hoursToLocalTime(fajrH).plusMinutes(delta),
            sunrise = hoursToLocalTime(sunriseH).plusMinutes(delta),
            dhuhr = hoursToLocalTime(dhuhrHours).plusMinutes(delta),
            asr = hoursToLocalTime(asrH).plusMinutes(delta),
            maghrib = hoursToLocalTime(if (maghribH > sunsetH) maghribH else sunsetH + 0.25).plusMinutes(delta),
            isha = hoursToLocalTime(ishaH).plusMinutes(delta)
        )
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = Math.toDegrees(atan2(dcos(e) * dsin(l), dcos(l))) / 15.0
        val decl = Math.toDegrees(asin(dsin(e) * dsin(l)))
        val eqt = q / 15.0 - fixHour(ra)
        return decl to eqt
    }

    private fun hourAngle(lat: Double, decl: Double, altDeg: Double): Double {
        val cosH = (dsin(altDeg) - dsin(lat) * dsin(decl)) / (dcos(lat) * dcos(decl))
        val clamped = cosH.coerceIn(-0.999, 0.999)
        return Math.toDegrees(acos(clamped)) / 15.0
    }

    private fun hoursToLocalTime(hours: Double): LocalTime {
        val fixed = fixHour(hours)
        val totalMinutes = kotlin.math.round(fixed * 60.0).toInt().coerceIn(0, 23 * 60 + 59)
        return LocalTime.of(totalMinutes / 60, totalMinutes % 60)
    }

    private fun dsin(d: Double) = sin(d * PI / 180.0)
    private fun dcos(d: Double) = cos(d * PI / 180.0)
    private fun fixAngle(a: Double) = ((a % 360.0) + 360.0) % 360.0
    private fun fixHour(h: Double) = ((h % 24.0) + 24.0) % 24.0
}
