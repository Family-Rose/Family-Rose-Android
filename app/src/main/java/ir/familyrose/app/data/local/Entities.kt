package ir.familyrose.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val assignedTo: String?,
    val title: String,
    val category: String = "household",
    val scope: String = "personal_solo",
    val isDaily: Boolean = true,
    val rotationEnabled: Boolean = false,
    val rewardPoints: Int = 10,
    val completedOnDate: String? = null,
    val updatedAt: Long = System.currentTimeMillis(),
    val isDirty: Boolean = false
)

@Entity(
    tableName = "prayer_logs",
    indices = [Index(value = ["memberId", "prayerDate", "prayerName"], unique = true)]
)
data class PrayerLogEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val memberId: String,
    val prayerDate: String,
    val prayerName: String,
    val status: String, // on_time | completed | qada | missed
    val pointsAwarded: Int = 10,
    val isDirty: Boolean = false
)

@Entity(
    tableName = "worship_day_modes",
    indices = [Index(value = ["memberId", "logDate"], unique = true)]
)
data class WorshipDayModeEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val memberId: String,
    val logDate: String,
    val dayMode: String, // normal | travel | excused
    val isDirty: Boolean = false
)

@Entity(
    tableName = "qada_bank",
    indices = [Index(value = ["memberId", "prayerName"], unique = true)]
)
data class QadaBankEntity(
    @PrimaryKey val id: String,
    val memberId: String,
    val prayerName: String,
    val remainingCount: Int = 0,
    val isDirty: Boolean = false
)

@Entity(
    tableName = "fasting_logs",
    indices = [Index(value = ["memberId", "fastDate"], unique = true)]
)
data class FastingLogEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val memberId: String,
    val fastDate: String,
    val fastType: String, // none | wajib | mustahab | qada
    val isDirty: Boolean = false
)

@Entity(tableName = "chellehs")
data class ChellehEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val ownerId: String,
    val title: String,
    val chellehType: String = "do", // do | avoid
    val startDate: String,
    val durationDays: Int = 40,
    val isDirty: Boolean = false
)

@Entity(tableName = "chelleh_items")
data class ChellehItemEntity(
    @PrimaryKey val id: String,
    val chellehId: String,
    val title: String,
    val sortOrder: Int = 0,
    val isDirty: Boolean = false
)

@Entity(
    tableName = "chelleh_logs",
    indices = [Index(value = ["itemId", "logDate"], unique = true)]
)
data class ChellehLogEntity(
    @PrimaryKey val id: String,
    val chellehId: String,
    val itemId: String,
    val memberId: String,
    val logDate: String,
    val isDirty: Boolean = false
)

@Entity(tableName = "discipline_rows")
data class DisciplineRowEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val memberId: String,
    val title: String,
    val sortOrder: Int = 0,
    val isDirty: Boolean = false
)

@Entity(
    tableName = "discipline_logs",
    indices = [Index(value = ["rowId", "memberId", "dayIndex"], unique = true)]
)
data class DisciplineLogEntity(
    @PrimaryKey val id: String,
    val rowId: String,
    val memberId: String,
    val dayIndex: Int,
    val isDirty: Boolean = false
)

@Entity(tableName = "personal_events")
data class PersonalEventEntity(
    @PrimaryKey val id: String,
    val familyId: String,
    val memberId: String,
    val title: String,
    val category: String = "custom",
    val calendarType: String = "jalali", // jalali | hijri | gregorian
    val eventMonth: Int,
    val eventDay: Int,
    val eventYear: Int? = null,
    val colorHex: String = "#D88C9A",
    val isRecurring: Boolean = true,
    val notifyEnabled: Boolean = true,
    val notes: String? = null,
    val isDirty: Boolean = false
)

@Entity(tableName = "sync_queue")
data class SyncQueueEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val tableName: String,
    val operation: String,
    val recordId: String,
    val payloadJson: String,
    val createdAt: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String? = null
)
