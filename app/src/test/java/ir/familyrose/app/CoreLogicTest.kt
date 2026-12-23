package ir.familyrose.app

import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerTimeCalculator
import ir.familyrose.app.util.ReligiousDuesUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class CoreLogicTest {

    @Test
    fun jalaliRoundTripMatchesNowruz() {
        val nowruz1405 = LocalDate.of(2026, 3, 21)
        val (jy, jm, jd) = PersianDateUtil.gregorianToJalali(nowruz1405.year, nowruz1405.monthValue, nowruz1405.dayOfMonth)
        assertEquals(1405, jy)
        assertEquals(1, jm)
        assertEquals(1, jd)
        val back = PersianDateUtil.jalaliToLocalDate(jy, jm, jd)
        assertEquals(nowruz1405, back)
    }

    @Test
    fun tehranPrayerTimesAreOrderedAndOffsetApplies() {
        val date = LocalDate.of(2026, 12, 23)
        val base = PrayerTimeCalculator.calculate(date, 35.6892, 51.3890, offsetMinutes = 0)
        assertTrue(base.fajr.isBefore(base.sunrise))
        assertTrue(base.sunrise.isBefore(base.dhuhr))
        assertTrue(base.dhuhr.isBefore(base.asr))
        assertTrue(base.asr.isBefore(base.maghrib))
        assertTrue(base.maghrib.isBefore(base.isha))

        val shifted = PrayerTimeCalculator.calculate(date, 35.6892, 51.3890, offsetMinutes = 5)
        assertEquals(base.dhuhr.plusMinutes(5), shifted.dhuhr)
    }

    @Test
    fun persianDigitsConversionWorks() {
        assertEquals("۱۴۰۵/۰۹/۳۰", PersianDateUtil.toFaDigits("1405/09/30"))
    }

    @Test
    fun religiousDueReminderLabelsMatchMilestones() {
        assertEquals("امروز سررسید است!", ReligiousDuesUtil.reminderLabelFor(0))
        assertTrue(ReligiousDuesUtil.reminderLabelFor(7) != null)
        assertTrue(ReligiousDuesUtil.reminderLabelFor(30) != null)
        assertEquals(null, ReligiousDuesUtil.reminderLabelFor(12))
    }
}
