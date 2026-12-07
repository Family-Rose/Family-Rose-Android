package ir.familyrose.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TaskEntity::class,
        PrayerLogEntity::class,
        WorshipDayModeEntity::class,
        QadaBankEntity::class,
        FastingLogEntity::class,
        ChellehEntity::class,
        ChellehItemEntity::class,
        ChellehLogEntity::class,
        DisciplineRowEntity::class,
        DisciplineLogEntity::class,
        PersonalEventEntity::class,
        SyncQueueEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun prayerDao(): PrayerDao
    abstract fun chellehDao(): ChellehDao
    abstract fun disciplineDao(): DisciplineDao
    abstract fun personalEventDao(): PersonalEventDao
    abstract fun syncQueueDao(): SyncQueueDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "family_rose_offline.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
