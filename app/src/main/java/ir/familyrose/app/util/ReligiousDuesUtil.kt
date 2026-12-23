package ir.familyrose.app.util

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Serializable
data class ReligiousDueItem(
    val id: String,
    val title: String,
    val dueType: String = "khoms", // khoms | zakat | nazr | kaffarah | sadaqah | custom
    val calendarType: String = "jalali", // jalali | hijri
    val month: Int,
    val day: Int,
    val notifyDaysBefore: Int = 7,
    val amountNote: String = ""
)

object ReligiousDuesUtil {
    private val json = Json { ignoreUnknownKeys = true }

    fun parseList(raw: String): List<ReligiousDueItem> =
        runCatching { json.decodeFromString<List<ReligiousDueItem>>(raw) }.getOrDefault(emptyList())

    fun encodeList(list: List<ReligiousDueItem>): String =
        json.encodeToString(list)

    /** Returns how many days from [today] until the next occurrence of ([calendarType], [month], [day]). */
    fun daysUntilNext(today: LocalDate, calendarType: String, month: Int, day: Int, hijriOffsetDays: Int = 0): Int {
        for (delta in 0..370) {
            val candidate = today.plusDays(delta.toLong())
            val triple = PersianDateUtil.tripleFor(candidate, hijriOffsetDays)
            val match = when (calendarType) {
                "hijri" -> triple.hijri.month == month && triple.hijri.day == day
                else -> triple.jalali.month == month && triple.jalali.day == day
            }
            if (match) return delta
        }
        return -1
    }

    fun reminderLabelFor(daysLeft: Int): String? = when (daysLeft) {
        0 -> "امروز سررسید است!"
        7 -> "۷ روز تا سررسید باقی مانده"
        30 -> "۳۰ روز تا سررسید — وقت بررسی و حسابرسی است"
        else -> null
    }
}
