package ir.familyrose.app

import android.app.Application
import ir.familyrose.app.data.local.AppDatabase
import ir.familyrose.app.data.local.SessionPrefs
import ir.familyrose.app.data.remote.SupabaseApi
import ir.familyrose.app.data.remote.WeatherApi
import ir.familyrose.app.data.sync.SyncRepository
import ir.familyrose.app.data.sync.SyncWorker
import ir.familyrose.app.service.CalendarStatusService

class FamilyRoseApp : Application() {
    lateinit var db: AppDatabase
        private set
    lateinit var sessionPrefs: SessionPrefs
        private set
    lateinit var repository: SyncRepository
        private set

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.getInstance(this)
        sessionPrefs = SessionPrefs(this)
        repository = SyncRepository(this, db, sessionPrefs, SupabaseApi(), WeatherApi())
        CalendarStatusService.ensureChannels(this)
        SyncWorker.schedulePeriodic(this)
    }
}
