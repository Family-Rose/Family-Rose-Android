package ir.familyrose.app

import ir.familyrose.app.launcher.model.LauncherConfig
import ir.familyrose.app.launcher.model.LauncherLayoutMode
import ir.familyrose.app.launcher.model.LauncherScrollAxis
import ir.familyrose.app.studio.model.StudioConfigCodec
import ir.familyrose.app.studio.model.StudioPresets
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

    @Test
    fun hijriCivilMatchesOfficialIranianDates1405() {
        val today = LocalDate.of(2026, 12, 26) // 5 Dey 1405
        val hToday = PersianDateUtil.toHijriDate(today)
        assertEquals(1448, hToday.year)
        assertEquals(7, hToday.month)
        assertEquals(16, hToday.day)
        assertEquals("رجب", hToday.monthName)

        // 2 Dey 1405 = 13 Rajab 1448 (Wiladat Imam Ali)
        assertEquals(Triple(1448, 7, 13), PersianDateUtil.gregorianToHijriCivil(2026, 12, 23))
        // 16 Dey 1405 = 27 Rajab 1448 (Mab'ath)
        assertEquals(Triple(1448, 7, 27), PersianDateUtil.gregorianToHijriCivil(2027, 1, 6))
        // 4 Bahman 1405 = 15 Sha'ban 1448
        assertEquals(Triple(1448, 8, 15), PersianDateUtil.gregorianToHijriCivil(2027, 1, 24))
        // 19 Bahman 1405 = 1 Ramadan 1448
        assertEquals(Triple(1448, 9, 1), PersianDateUtil.gregorianToHijriCivil(2027, 2, 8))
        // 19 Esfand 1405 = 1 Shawwal 1448 (Eid al-Fitr)
        assertEquals(Triple(1448, 10, 1), PersianDateUtil.gregorianToHijriCivil(2027, 3, 10))
        // 6 Khordad 1405 = 10 Dhul-Hijjah 1447 (Eid al-Adha)
        assertEquals(Triple(1447, 12, 10), PersianDateUtil.gregorianToHijriCivil(2026, 5, 27))

        // Manual offset applies cleanly
        assertEquals(15, PersianDateUtil.toHijriDate(today, offsetDays = -1).day)
        assertEquals(17, PersianDateUtil.toHijriDate(today, offsetDays = 1).day)
    }

    @Test
    fun studioConfigShareRoundTripAndClampingWork() {
        val sample = StudioPresets.byId("emerald_dome").copy(
            studioEnabled = true,
            clockMode = "always",
            clockStyle = "vertical_split",
            depthIntensity = 0.88f
        )
        val exported = StudioConfigCodec.exportShareText(sample)
        assertTrue(exported.startsWith("FRTHEME:"))
        val imported = StudioConfigCodec.importShareText(exported).getOrThrow()
        assertEquals("emerald_dome", imported.presetId)
        assertEquals("always", imported.clockMode)
        assertEquals("vertical_split", imported.clockStyle)

        // Out-of-range values from external share text are clamped safely
        val wild = StudioConfigCodec.importShareText("""FRTHEME:{"depthIntensity":9.5,"animSpeed":-2,"clockScale":5.0,"clockVerticalBias":0.01}""").getOrThrow()
        assertEquals(1.0f, wild.depthIntensity, 0.001f)
        assertEquals(0.0f, wild.animSpeed, 0.001f)
        assertEquals(1.35f, wild.clockScale, 0.001f)
        assertEquals(0.16f, wild.clockVerticalBias, 0.001f)
    }

    @Test
    fun launcherModesAndScrollAxesResolveSafely() {
        assertEquals(LauncherLayoutMode.STACKED_CARDS, LauncherLayoutMode.byId("unknown"))
        assertEquals(LauncherLayoutMode.MINIMAL_RAIL, LauncherLayoutMode.byId("minimal_rail"))
        assertEquals(LauncherLayoutMode.ORBITAL_CANVAS, LauncherLayoutMode.byId("orbital_canvas"))
        assertEquals(LauncherScrollAxis.VERTICAL, LauncherScrollAxis.byId(null))
        assertEquals(LauncherScrollAxis.HORIZONTAL, LauncherScrollAxis.byId("horizontal"))

        val defaultCfg = LauncherConfig()
        assertEquals(LauncherLayoutMode.STACKED_CARDS, defaultCfg.layoutModeEnum())
        assertEquals(LauncherScrollAxis.VERTICAL, defaultCfg.scrollAxisEnum())
    }
}
