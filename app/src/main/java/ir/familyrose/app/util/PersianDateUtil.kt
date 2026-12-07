package ir.familyrose.app.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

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

object PersianDateUtil {
    private val tehranZone = ZoneId.of("Asia/Tehran")

    private val monthNames = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند"
    )

    fun toFaDigits(value: Int): String = toFaDigits(value.toString())

    fun toFaDigits(value: String): String {
        val fa = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')
        return buildString(value.length) {
            for (ch in value) {
                append(if (ch in '0'..'9') fa[ch - '0'] else ch)
            }
        }
    }

    fun todayIso(): String = LocalDate.now(tehranZone).format(DateTimeFormatter.ISO_LOCAL_DATE)

    fun todayJalali(): JalaliDate = fromLocalDate(LocalDate.now(tehranZone))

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
            monthName = monthNames[jm - 1],
            weekdayName = weekday,
            isoDate = date.format(DateTimeFormatter.ISO_LOCAL_DATE)
        )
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
}
