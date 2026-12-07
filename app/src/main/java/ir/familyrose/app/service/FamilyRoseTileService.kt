package ir.familyrose.app.service

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.ui.MainActivity
import ir.familyrose.app.util.AudioCatalog
import ir.familyrose.app.util.DailyPrayerTimes
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerTimeCalculator
import java.time.LocalTime

class FamilyRoseTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val active = StudyAmbientManager.levels.value.isNotEmpty()
        if (active) {
            StudyAmbientManager.stopAllSounds(this)
        } else {
            val deep = AudioCatalog.quickMixes.first()
            StudyAmbientManager.applyMix(this, deep.levels)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        val app = applicationContext as? FamilyRoseApp
        val s = app?.sessionPrefs?.current()
        val active = StudyAmbientManager.levels.value.isNotEmpty()

        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "توقف صدای تمرکز" else "تمرکز Family Rose"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && s != null) {
            val times = PrayerTimeCalculator.calculate(PersianDateUtil.todayLocal(), s.cityLat, s.cityLon)
            val (nextSlot, nextTime) = times.nextPrayer(LocalTime.now(PersianDateUtil.tehranZone))
            tile.subtitle = "اذان ${nextSlot.labelFa}: ${DailyPrayerTimes.formatFa(nextTime)}"
        }
        tile.updateTile()
    }
}
