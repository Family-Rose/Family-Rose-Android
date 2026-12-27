package ir.familyrose.app.studio.engine

import android.app.KeyguardManager
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.studio.model.StudioConfigCodec
import ir.familyrose.app.studio.model.StudioSceneConfig
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerTimeCalculator
import java.time.LocalDate
import java.time.LocalTime

/**
 * Battery-conscious 3D Parallax Live Wallpaper Service for Family Rose.
 * - Renders smoothly (~30fps) ONLY while visible.
 * - Stops gyroscope + render loop immediately when hidden or screen turns off.
 * - Implements [Engine.onComputeColors] so Android 12–16 Material You automatically
 *   syncs Quick Settings, supported apps, and stock Lock Screen clock to the Studio theme.
 */
class FamilyRoseWallpaperService : WallpaperService() {

    override fun onCreateEngine(): Engine = RoseWallpaperEngine()

    inner class RoseWallpaperEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val renderer by lazy { SceneRenderer(this@FamilyRoseWallpaperService) }
        private val sensorHub by lazy { ParallaxSensorHub(this@FamilyRoseWallpaperService) }
        private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }

        private var visible = false
        private var startMs = SystemClock.elapsedRealtime()
        private var pageOffsetX = 0.5f
        private var rippleX = -1f
        private var rippleY = -1f
        private var rippleStartMs = 0L
        private var lastPalette: ResolvedScenePalette? = null
        private var lastColorBroadcastMs = 0L

        private val drawRunnable = object : Runnable {
            override fun run() {
                if (!visible) return
                val cfg = readConfig()
                drawFrame(cfg)
                val rippleActive = (SystemClock.elapsedRealtime() - rippleStartMs) < 900L
                val delayMs = when {
                    rippleActive || cfg.animSpeed > 0.05f -> 33L // ~30 fps smooth, battery-friendly
                    else -> 15_000L // ultra low-power clock refresh when animation speed is 0
                }
                handler.postDelayed(this, delayMs)
            }
        }

        override fun onCreate(surfaceHolder: SurfaceHolder) {
            super.onCreate(surfaceHolder)
            setTouchEventsEnabled(true)
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (visible) {
                sensorHub.start()
                handler.removeCallbacks(drawRunnable)
                handler.post(drawRunnable)
            } else {
                sensorHub.stop()
                handler.removeCallbacks(drawRunnable)
            }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            if (visible) drawFrame(readConfig())
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            visible = false
            sensorHub.stop()
            handler.removeCallbacks(drawRunnable)
            super.onSurfaceDestroyed(holder)
        }

        override fun onOffsetsChanged(
            xOffset: Float,
            yOffset: Float,
            xOffsetStep: Float,
            yOffsetStep: Float,
            xPixelOffset: Int,
            yPixelOffset: Int
        ) {
            pageOffsetX = xOffset.coerceIn(0f, 1f)
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                rippleX = event.x
                rippleY = event.y
                rippleStartMs = SystemClock.elapsedRealtime()
                if (visible) {
                    handler.removeCallbacks(drawRunnable)
                    handler.post(drawRunnable)
                }
            }
            super.onTouchEvent(event)
        }

        override fun onComputeColors(): WallpaperColors? {
            val cfg = readConfig()
            if (!cfg.syncSystemColors) return null
            val app = applicationContext as FamilyRoseApp
            val s = app.sessionPrefs.current()
            val times = PrayerTimeCalculator.calculate(
                LocalDate.now(PersianDateUtil.tehranZone),
                s.cityLat, s.cityLon, s.adhanTimeOffsetMinutes
            )
            val pal = ScenePaletteEngine.resolve(cfg, LocalTime.now(PersianDateUtil.tehranZone), times)
            return ScenePaletteEngine.toWallpaperColors(pal)
        }

        private fun readConfig(): StudioSceneConfig {
            val app = applicationContext as FamilyRoseApp
            return StudioConfigCodec.decode(app.sessionPrefs.current().studioSceneJson)
        }

        private fun drawFrame(cfg: StudioSceneConfig) {
            val holder = surfaceHolder
            var canvas: Canvas? = null
            try {
                canvas = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                    holder.lockHardwareCanvas()
                } else {
                    holder.lockCanvas()
                }
                if (canvas == null) return
                val app = applicationContext as FamilyRoseApp
                val s = app.sessionPrefs.current()
                val elapsed = (SystemClock.elapsedRealtime() - startMs) / 1000f
                val rippleElapsed = (SystemClock.elapsedRealtime() - rippleStartMs) / 900f
                val isLocked = (keyguard?.isKeyguardLocked == true) && !isPreview

                val pal = renderer.draw(
                    canvas = canvas,
                    width = canvas.width.toFloat(),
                    height = canvas.height.toFloat(),
                    state = SceneRenderState(
                        config = cfg,
                        timeSec = elapsed,
                        tiltX = sensorHub.tiltX,
                        tiltY = sensorHub.tiltY,
                        pageOffsetX = pageOffsetX,
                        isLockScreen = isLocked,
                        cityLat = s.cityLat,
                        cityLon = s.cityLon,
                        cityNameFa = s.cityNameFa,
                        hijriOffsetDays = s.hijriOffsetDays,
                        adhanOffsetMinutes = s.adhanTimeOffsetMinutes,
                        rippleX = rippleX,
                        rippleY = rippleY,
                        rippleProgress = if (rippleStartMs > 0L) rippleElapsed.coerceIn(0f, 1f) else 1f
                    )
                )

                val prev = lastPalette
                val nowMs = SystemClock.elapsedRealtime()
                if (cfg.syncSystemColors && (prev == null || prev.primary != pal.primary || prev.bgBottom != pal.bgBottom) && nowMs - lastColorBroadcastMs > 4000L) {
                    lastPalette = pal
                    lastColorBroadcastMs = nowMs
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O_MR1) {
                        notifyColorsChanged()
                    }
                }
            } catch (_: Exception) {
                // Swallow transient surface teardown exceptions cleanly
            } finally {
                if (canvas != null) {
                    runCatching { holder.unlockCanvasAndPost(canvas) }
                }
            }
        }
    }

    companion object {
        fun openWallpaperChooser(context: Context) {
            val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                    ComponentName(context, FamilyRoseWallpaperService::class.java)
                )
            }
            runCatching {
                context.startActivity(intent)
            }.onFailure {
                runCatching {
                    context.startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
                }
            }
        }
    }
}
