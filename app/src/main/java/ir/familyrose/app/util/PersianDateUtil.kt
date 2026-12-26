package ir.familyrose.app.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

data class JalaliDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val monthName: String,
    val weekdayName: String,
    val isoDate: String
) {
    fun formattedFull(): String = "$weekdayName ${PersianDateUtil.toFaDigits(day)} $monthName ${PersianDateUtil.toFaDigits(year)}"
    fun formattedShort(): String = "${PersianDateUtil.toFaDigits(day)} $monthName"
}

data class HijriDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val monthName: String
) {
    fun formattedFull(): String = "${PersianDateUtil.toFaDigits(day)} $monthName ${PersianDateUtil.toFaDigits(year)}"
    fun formattedShort(): String = "${PersianDateUtil.toFaDigits(day)} $monthName"
}

data class GregorianDate(
    val year: Int,
    val month: Int,
    val day: Int,
    val monthName: String
) {
    fun formattedFull(): String = "${PersianDateUtil.toFaDigits(day)} $monthName ${PersianDateUtil.toFaDigits(year)}"
}

data class TripleDateInfo(
    val localDate: LocalDate,
    val isoDate: String,
    val jalali: JalaliDate,
    val hijri: HijriDate,
    val gregorian: GregorianDate
)

data class OfficialOccasion(
    val title: String,
    val calendarType: String,
    val month: Int,
    val day: Int,
    val isHoliday: Boolean = false
)

object PersianDateUtil {
    val tehranZone: ZoneId = ZoneId.of("Asia/Tehran")

    val jalaliMonths = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    val hijriMonths = listOf(
        "محرم", "صفر", "ربیع‌الاول", "ربیع‌الثانی",
        "جمادی‌الاول", "جمادی‌الثانی", "رجب", "شعبان",
        "رمضان", "شوال", "ذی‌القعده", "ذی‌الحجه"
    )

    val gregorianMonthsFa = listOf(
        "ژانویه", "فوریه", "مارس", "آوریل", "مه", "ژوئن",
        "ژوئیه", "اوت", "سپتامبر", "اکتبر", "نوامبر", "دسامبر"
    )

    val weekdaysShort = listOf("ش", "ی", "د", "س", "چ", "پ", "ج")

    fun toFaDigits(value: Int): String = toFaDigits(value.toString())

    fun toFaDigits(value: String): String {
        val fa = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
        return buildString(value.length) {
            for (ch in value) {
                append(if (ch in '0'..'9') fa[ch - '0'] else ch)
            }
        }
    }

    fun todayLocal(): LocalDate = LocalDate.now(tehranZone)

    fun todayIso(): String = todayLocal().format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun todayJalali(): JalaliDate = fromLocalDate(todayLocal())

    fun tripleFor(date: LocalDate, hijriOffsetDays: Int = 0): TripleDateInfo {
        return TripleDateInfo(
            localDate = date,
            isoDate = date.format(DateTimeFormatter.ISO_LOCAL_DATE),
            jalali = fromLocalDate(date),
            hijri = toHijriDate(date, hijriOffsetDays),
            gregorian = GregorianDate(
                year = date.year,
                month = date.monthValue,
                day = date.dayOfMonth,
                monthName = gregorianMonthsFa[date.monthValue - 1]
            )
        )
    }

    fun fromLocalDate(date: LocalDate): JalaliDate {
        val (jy, jm, jd) = gregorianToJalali(date.year, date.monthValue, date.dayOfMonth)
        val weekday = when (date.dayOfWeek) {
            DayOfWeek.SATURDAY -> "شنبه"
            DayOfWeek.SUNDAY -> "یکشنبه"
            DayOfWeek.MONDAY -> "دوشنبه"
            DayOfWeek.TUESDAY -> "سه‌شنبه"
            DayOfWeek.WEDNESDAY -> "چهارشنبه"
            DayOfWeek.THURSDAY -> "پنج‌شنبه"
            DayOfWeek.FRIDAY -> "جمعه"
        }
        return JalaliDate(
            year = jy,
            month = jm,
            day = jd,
            monthName = jalaliMonths[jm - 1],
            weekdayName = weekday,
            isoDate = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        )
    }

    /**
     * Converts a Gregorian date to Hijri using the Islamic Civil (Tabular) algorithm,
     * which matches Iran's official calendar much more closely than Saudi Umm al-Qura
     * (e.g., 5 Dey 1405 / 2026-12-26 -> 16 Rajab 1448). Optional [offsetDays] lets
     * users adjust ±2 days for local moon-sighting announcements.
     */
    fun toHijriDate(date: LocalDate, offsetDays: Int = 0): HijriDate {
        val shifted = date.plusDays(offsetDays.toLong())
        val (hy, hm, hd) = gregorianToHijriCivil(shifted.year, shifted.monthValue, shifted.dayOfMonth)
        val safeMonth = hm.coerceIn(1, 12)
        return HijriDate(hy, safeMonth, hd, hijriMonths[safeMonth - 1])
    }

    fun gregorianToHijriCivil(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val a = (14 - gm) / 12
        val y2 = gy + 4800 - a
        val m2 = gm + 12 * a - 3
        val jdn = gd + (153 * m2 + 2) / 5 + 365 * y2 + y2 / 4 - y2 / 100 + y2 / 400 - 32045
        var l = jdn - 1948440 + 10632
        val n = (l - 1) / 10631
        l = l - 10631 * n + 354
        val j = ((10985 - l) / 5316) * ((50 * l) / 17719) + (l / 5670) * ((43 * l) / 15238)
        l = l - ((30 - j) / 15) * ((17719 * j) / 50) - (j / 16) * ((15238 * j) / 43) + 29
        val hm = (24 * l) / 709
        val hd = l - (709 * hm) / 24
        val hy = 30 * n + j - 30
        return Triple(hy, hm, hd)
    }

    fun dayOfWeekIndexSatFirst(date: LocalDate): Int {
        // Sat=0, Sun=1, Mon=2, Tue=3, Wed=4, Thu=5, Fri=6
        return when (date.dayOfWeek) {
            DayOfWeek.SATURDAY -> 0
            DayOfWeek.SUNDAY -> 1
            DayOfWeek.MONDAY -> 2
            DayOfWeek.TUESDAY -> 3
            DayOfWeek.WEDNESDAY -> 4
            DayOfWeek.THURSDAY -> 5
            DayOfWeek.FRIDAY -> 6
        }
    }

    fun isJalaliLeap(jy: Int): Boolean {
        val a = jy - if (jy >= 0) 474 else 473
        val b = (a % 2820 + 2820) % 2820 + 474
        return (((b + 38) * 682) % 2816) < 682
    }

    fun jalaliMonthLength(jy: Int, jm: Int): Int = when {
        jm <= 6 -> 31
        jm <= 11 -> 30
        isJalaliLeap(jy) -> 30
        else -> 29
    }

    fun gregorianToJalali(gy: Int, gm: Int, gd: Int): Triple<Int, Int, Int> {
        val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
        val gy2 = if (gm > 2) gy + 1 else gy
        var days = 355666 + (365 * gy) + ((gy2 + 3) / 4) - ((gy2 + 99) / 100) + ((gy2 + 399) / 400) + gd + gdm[gm - 1]
        var jy = -1595 + (33 * (days / 12053))
        days %= 12053
        jy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            jy += (days - 1) / 365
            days = (days - 1) % 365
        }
        val jm: Int
        val jd: Int
        if (days < 186) {
            jm = 1 + (days / 31)
            jd = 1 + (days % 31)
        } else {
            jm = 7 + ((days - 186) / 30)
            jd = 1 + ((days - 186) % 30)
        }
        return Triple(jy, jm, jd)
    }

    fun jalaliToLocalDate(jy: Int, jm: Int, jd: Int): LocalDate {
        val jyAdj = jy + 1595
        var days = -355668 + (365 * jyAdj) + ((jyAdj / 33) * 8) + (((jyAdj % 33) + 3) / 4) + jd +
            if (jm < 7) (jm - 1) * 31 else ((jm - 7) * 30) + 186
        var gy = 400 * (days / 146097)
        days %= 146097
        if (days > 36524) {
            gy += 100 * (--days / 36524)
            days %= 36524
            if (days >= 365) days++
        }
        gy += 4 * (days / 1461)
        days %= 1461
        if (days > 365) {
            gy += (days - 1) / 365
            days = (days - 1) % 365
        }
        var gd = days + 1
        val salA = intArrayOf(
            0, 31, if ((gy % 4 == 0 && gy % 100 != 0) || (gy % 400 == 0)) 29 else 28,
            31, 30, 31, 30, 31, 31, 30, 31, 30, 31
        )
        var gm = 1
        while (gm <= 12 && gd > salA[gm]) {
            gd -= salA[gm]
            gm++
        }
        return LocalDate.of(gy, gm, gd)
    }

    fun daysBetween(startIso: String, endIso: String): Int {
        return runCatching {
            val s = LocalDate.parse(startIso)
            val e = LocalDate.parse(endIso)
            ChronoUnit.DAYS.between(s, e).toInt()
        }.getOrDefault(0)
    }

    private val officialOccasions = listOf(
        OfficialOccasion("جشن نوروز (آغاز سال نو)", "jalali", 1, 1, true),
        OfficialOccasion("نوروز", "jalali", 1, 2, true),
        OfficialOccasion("نوروز", "jalali", 1, 3, true),
        OfficialOccasion("نوروز", "jalali", 1, 4, true),
        OfficialOccasion("روز جمهوری اسلامی", "jalali", 1, 12, true),
        OfficialOccasion("روز طبیعت (سیزده‌بدر)", "jalali", 1, 13, true),
        OfficialOccasion("روز معلم", "jalali", 2, 12, false),
        OfficialOccasion("رحلت امام خمینی", "jalali", 3, 14, true),
        OfficialOccasion("قیام ۱۵ خرداد", "jalali", 3, 15, true),
        OfficialOccasion("جشن شب یلدا", "jalali", 9, 30, false),
        OfficialOccasion("پیروزی انقلاب اسلامی", "jalali", 11, 22, true),
        OfficialOccasion("ملی شدن صنعت نفت", "jalali", 12, 29, true),

        OfficialOccasion("تاسوعای حسینی", "hijri", 1, 9, true),
        OfficialOccasion("عاشورای حسینی", "hijri", 1, 10, true),
        OfficialOccasion("اربعین حسینی", "hijri", 2, 20, true),
        OfficialOccasion("رحلت پیامبر اکرم (ص) و شهادت امام حسن (ع)", "hijri", 2, 28, true),
        OfficialOccasion("شهادت امام رضا (ع)", "hijri", 2, 29, true),
        OfficialOccasion("شهادت امام حسن عسکری (ع)", "hijri", 3, 8, true),
        OfficialOccasion("ولادت پیامبر اکرم (ص) و امام صادق (ع)", "hijri", 3, 17, true),
        OfficialOccasion("شهادت حضرت فاطمه زهرا (س)", "hijri", 6, 3, true),
        OfficialOccasion("ولادت حضرت فاطمه زهرا (س) و روز مادر", "hijri", 6, 20, false),
        OfficialOccasion("ولادت امام علی (ع) و روز پدر", "hijri", 7, 13, true),
        OfficialOccasion("وفات حضرت زینب (س)", "hijri", 7, 15, false),
        OfficialOccasion("شهادت امام موسی کاظم (ع)", "hijri", 7, 25, false),
        OfficialOccasion("مبعث پیامبر اکرم (ص)", "hijri", 7, 27, true),
        OfficialOccasion("ولادت امام حسین (ع) و روز پاسدار", "hijri", 8, 3, false),
        OfficialOccasion("ولادت حضرت ابوالفضل (ع) و روز جانباز", "hijri", 8, 4, false),
        OfficialOccasion("ولادت امام سجاد (ع)", "hijri", 8, 5, false),
        OfficialOccasion("ولادت امام زمان (عج) - نیمه شعبان", "hijri", 8, 15, true),
        OfficialOccasion("آغاز ماه مبارک رمضان", "hijri", 9, 1, false),
        OfficialOccasion("ولادت امام حسن مجتبی (ع)", "hijri", 9, 15, false),
        OfficialOccasion("شب قدر (نوزدهم رمضان)", "hijri", 9, 19, false),
        OfficialOccasion("شهادت امام علی (ع) و شب قدر", "hijri", 9, 21, true),
        OfficialOccasion("شب قدر (بیست و سوم رمضان)", "hijri", 9, 23, false),
        OfficialOccasion("عید سعید فطر", "hijri", 10, 1, true),
        OfficialOccasion("تعطیلات عید فطر", "hijri", 10, 2, true),
        OfficialOccasion("شهادت امام صادق (ع)", "hijri", 10, 25, true),
        OfficialOccasion("عید سعید قربان", "hijri", 12, 10, true),
        OfficialOccasion("عید سعید غدیر خم", "hijri", 12, 18, true),

        OfficialOccasion("آغاز سال نو میلادی", "gregorian", 1, 1, false)
    )

    fun occasionsFor(info: TripleDateInfo): List<OfficialOccasion> {
        return officialOccasions.filter { occ ->
            when (occ.calendarType) {
                "jalali" -> info.jalali.month == occ.month && info.jalali.day == occ.day
                "hijri" -> info.hijri.month == occ.month && info.hijri.day == occ.day
                "gregorian" -> info.gregorian.month == occ.month && info.gregorian.day == occ.day
                else -> false
            }
        }
    }
}
