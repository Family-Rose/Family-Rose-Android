package ir.familyrose.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY isDaily DESC, updatedAt DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks")
    suspend fun getAllOnce(): List<TaskEntity>

    @Query("SELECT * FROM tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks WHERE completedOnDate IS NULL OR completedOnDate != :todayIso")
    suspend fun countPendingForDate(todayIso: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tasks WHERE isDirty = 0 AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedNotIn(activeIds: List<String>)

    @Query("DELETE FROM tasks WHERE isDirty = 0")
    suspend fun clearSynced()
}

@Dao
interface PrayerDao {
    @Query("SELECT * FROM prayer_logs WHERE prayerDate = :dateIso")
    suspend fun getForDateOnce(dateIso: String): List<PrayerLogEntity>

    @Query("SELECT * FROM prayer_logs WHERE prayerDate = :dateIso")
    fun observeForDate(dateIso: String): Flow<List<PrayerLogEntity>>

    @Query("SELECT * FROM prayer_logs WHERE prayerDate = :dateIso AND prayerName = :prayerName LIMIT 1")
    suspend fun getForDateAndPrayer(dateIso: String, prayerName: String): PrayerLogEntity?

    @Query("SELECT COUNT(*) FROM prayer_logs WHERE status IN ('on_time', 'completed', 'qada')")
    fun observeTotalLoggedPrayers(): Flow<Int>

    @Query("SELECT COUNT(*) FROM prayer_logs WHERE status = 'on_time'")
    fun observeOnTimePrayers(): Flow<Int>

    @Query("SELECT * FROM prayer_logs WHERE prayerDate >= :startDateIso ORDER BY prayerDate ASC")
    fun observePrayersSince(startDateIso: String): Flow<List<PrayerLogEntity>>

    @Query("SELECT COUNT(*) FROM prayer_logs WHERE status IN ('on_time', 'completed', 'qada')")
    suspend fun countTotalLoggedPrayersOnce(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: PrayerLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<PrayerLogEntity>)

    @Query("DELETE FROM prayer_logs WHERE isDirty = 0")
    suspend fun clearSynced()

    @Query("SELECT * FROM worship_day_modes WHERE logDate = :dateIso LIMIT 1")
    fun observeDayMode(dateIso: String): Flow<WorshipDayModeEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDayMode(mode: WorshipDayModeEntity)

    @Query("DELETE FROM worship_day_modes WHERE isDirty = 0")
    suspend fun clearSyncedModes()

    @Query("SELECT * FROM qada_bank")
    fun observeQadaBank(): Flow<List<QadaBankEntity>>

    @Query("SELECT * FROM qada_bank")
    suspend fun getQadaBankOnce(): List<QadaBankEntity>

    @Query("SELECT * FROM qada_bank WHERE prayerName = :prayerName LIMIT 1")
    suspend fun getQadaByPrayer(prayerName: String): QadaBankEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQada(row: QadaBankEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllQada(rows: List<QadaBankEntity>)

    @Query("DELETE FROM qada_bank WHERE isDirty = 0")
    suspend fun clearSyncedQada()

    @Query("SELECT * FROM fasting_logs WHERE fastDate = :dateIso LIMIT 1")
    fun observeFasting(dateIso: String): Flow<FastingLogEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFasting(row: FastingLogEntity)

    @Query("DELETE FROM fasting_logs WHERE isDirty = 0")
    suspend fun clearSyncedFasting()
}

@Dao
interface ChellehDao {
    @Query("SELECT * FROM chellehs ORDER BY startDate DESC")
    fun observeChellehs(): Flow<List<ChellehEntity>>

    @Query("SELECT * FROM chellehs")
    suspend fun getChellehsOnce(): List<ChellehEntity>

    @Query("SELECT * FROM chelleh_items ORDER BY sortOrder ASC")
    fun observeItems(): Flow<List<ChellehItemEntity>>

    @Query("SELECT * FROM chelleh_items")
    suspend fun getItemsOnce(): List<ChellehItemEntity>

    @Query("SELECT * FROM chelleh_logs WHERE logDate = :dateIso")
    fun observeLogsForDate(dateIso: String): Flow<List<ChellehLogEntity>>

    @Query("SELECT * FROM chelleh_logs")
    fun observeAllLogs(): Flow<List<ChellehLogEntity>>

    @Query("SELECT * FROM chelleh_logs WHERE logDate = :dateIso")
    suspend fun getLogsForDateOnce(dateIso: String): List<ChellehLogEntity>

    @Query("SELECT * FROM chelleh_logs WHERE itemId = :itemId AND logDate = :dateIso LIMIT 1")
    suspend fun getLog(itemId: String, dateIso: String): ChellehLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChelleh(c: ChellehEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChellehs(list: List<ChellehEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertItems(list: List<ChellehItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: ChellehLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLogs(list: List<ChellehLogEntity>)

    @Query("DELETE FROM chelleh_logs WHERE id = :id")
    suspend fun deleteLogById(id: String)

    @Query("DELETE FROM chellehs WHERE id = :id")
    suspend fun deleteChellehById(id: String)

    @Query("DELETE FROM chelleh_items WHERE chellehId = :chellehId")
    suspend fun deleteItemsForChelleh(chellehId: String)

    @Query("DELETE FROM chelleh_logs WHERE chellehId = :chellehId")
    suspend fun deleteLogsForChelleh(chellehId: String)

    @Query("DELETE FROM chellehs WHERE isDirty = 0 AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedChellehs(activeIds: List<String>)

    @Query("DELETE FROM chelleh_items WHERE isDirty = 0 AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedItems(activeIds: List<String>)

    @Query("DELETE FROM chellehs WHERE isDirty = 0")
    suspend fun clearSyncedChellehs()

    @Query("DELETE FROM chelleh_items WHERE isDirty = 0")
    suspend fun clearSyncedItems()

    @Query("DELETE FROM chelleh_logs WHERE isDirty = 0")
    suspend fun clearSyncedLogs()
}

@Dao
interface DisciplineDao {
    @Query("SELECT * FROM discipline_rows ORDER BY sortOrder ASC")
    fun observeRows(): Flow<List<DisciplineRowEntity>>

    @Query("SELECT * FROM discipline_rows")
    suspend fun getRowsOnce(): List<DisciplineRowEntity>

    @Query("SELECT * FROM discipline_logs")
    fun observeLogs(): Flow<List<DisciplineLogEntity>>

    @Query("SELECT * FROM discipline_logs")
    suspend fun getLogsOnce(): List<DisciplineLogEntity>

    @Query("SELECT * FROM discipline_logs WHERE rowId = :rowId AND dayIndex = :dayIndex LIMIT 1")
    suspend fun getLog(rowId: String, dayIndex: Int): DisciplineLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRow(row: DisciplineRowEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRows(rows: List<DisciplineRowEntity>)

    @Query("DELETE FROM discipline_rows WHERE id = :id")
    suspend fun deleteRowById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: DisciplineLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLogs(logs: List<DisciplineLogEntity>)

    @Query("DELETE FROM discipline_logs WHERE id = :id")
    suspend fun deleteLogById(id: String)

    @Query("DELETE FROM discipline_logs WHERE rowId = :rowId")
    suspend fun deleteLogsForRow(rowId: String)

    @Query("DELETE FROM discipline_rows WHERE isDirty = 0 AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedRows(activeIds: List<String>)

    @Query("DELETE FROM discipline_rows WHERE isDirty = 0")
    suspend fun clearSyncedRows()

    @Query("DELETE FROM discipline_logs WHERE isDirty = 0")
    suspend fun clearSyncedLogs()
}

@Dao
interface PersonalEventDao {
    @Query("SELECT * FROM personal_events ORDER BY eventMonth ASC, eventDay ASC")
    fun observeAll(): Flow<List<PersonalEventEntity>>

    @Query("SELECT * FROM personal_events")
    suspend fun getAllOnce(): List<PersonalEventEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(event: PersonalEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(events: List<PersonalEventEntity>)

    @Query("DELETE FROM personal_events WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM personal_events WHERE isDirty = 0 AND id NOT IN (:activeIds)")
    suspend fun pruneSyncedNotIn(activeIds: List<String>)

    @Query("DELETE FROM personal_events WHERE isDirty = 0")
    suspend fun clearSynced()
}

@Dao
interface SyncQueueDao {
    @Query("SELECT COUNT(*) FROM sync_queue")
    fun observeCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM sync_queue")
    suspend fun getCountOnce(): Int

    @Query("SELECT * FROM sync_queue ORDER BY id ASC")
    suspend fun getAllPending(): List<SyncQueueEntity>

    @Insert
    suspend fun enqueue(item: SyncQueueEntity)

    @Query("DELETE FROM sync_queue WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE sync_queue SET retryCount = :retryCount, lastError = :lastError WHERE id = :id")
    suspend fun markFailed(id: Long, retryCount: Int, lastError: String?)
}
