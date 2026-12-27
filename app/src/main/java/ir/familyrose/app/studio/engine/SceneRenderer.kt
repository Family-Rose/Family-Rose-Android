package ir.familyrose.app.studio.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import androidx.core.content.res.ResourcesCompat
import ir.familyrose.app.R
import ir.familyrose.app.studio.model.StudioSceneConfig
import ir.familyrose.app.util.DailyPrayerTimes
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerTimeCalculator
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

data class SceneRenderState(
    val config: StudioSceneConfig,
    val timeSec: Float,
    val tiltX: Float,
    val tiltY: Float,
    val pageOffsetX: Float = 0.5f,
    val isLockScreen: Boolean = false,
    val cityLat: Double = 35.6892,
    val cityLon: Double = 51.3890,
    val cityNameFa: String = "تهران",
    val hijriOffsetDays: Int = 0,
    val adhanOffsetMinutes: Int = 0,
    val rippleX: Float = -1f,
    val rippleY: Float = -1f,
    val rippleProgress: Float = 1f // 0..1 (<1 draws ripple)
)

/**
 * Shared 3D parallax + AGSL shader + built-in glass clock renderer.
 * Used identically by BOTH the in-app interactive Studio preview and [FamilyRoseWallpaperService].
 */
class SceneRenderer(context: Context) {
    private val appContext = context.applicationContext
    private val boldFont: Typeface =
        runCatching { ResourcesCompat.getFont(appContext, R.font.vazirmatn_extrabold) }.getOrNull()
            ?: Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    private val mediumFont: Typeface =
        runCatching { ResourcesCompat.getFont(appContext, R.font.vazirmatn_medium) }.getOrNull()
            ?: Typeface.DEFAULT
    private val regularFont: Typeface =
        runCatching { ResourcesCompat.getFont(appContext, R.font.vazirmatn_regular) }.getOrNull()
            ?: Typeface.DEFAULT

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val path = Path()
    private val rectF = RectF()

    // Pre-seeded deterministic stars/particles so there are zero allocations in the draw loop
    private val starsX = FloatArray(64) { i -> ((i * 37 + 17) % 100) / 100f }
    private val starsY = FloatArray(64) { i -> ((i * 53 + 11) % 100) / 100f }
    private val starsZ = FloatArray(64) { i -> 0.25f + ((i * 29) % 75) / 100f }

    private var cachedAgslShader: Any? = null // RuntimeShader on API 33+

    fun draw(canvas: Canvas, width: Float, height: Float, state: SceneRenderState): ResolvedScenePalette {
        if (width <= 1f || height <= 1f) {
            return ScenePaletteEngine.resolve(state.config, LocalTime.now(PersianDateUtil.tehranZone), null)
        }
        val cfg = state.config
        val today = LocalDate.now(PersianDateUtil.tehranZone)
        val nowTime = LocalTime.now(PersianDateUtil.tehranZone)
        val prayerTimes = PrayerTimeCalculator.calculate(today, state.cityLat, state.cityLon, state.adhanOffsetMinutes)
        val pal = ScenePaletteEngine.resolve(cfg, nowTime, prayerTimes)

        val depth = cfg.depthIntensity.coerceIn(0f, 1f)
        val px = (state.tiltX * 0.7f + (state.pageOffsetX - 0.5f) * 0.9f) * depth
        val py = state.tiltY * 0.7f * depth
        val t = state.timeSec * (0.25f + cfg.animSpeed * 1.15f)

        // 1. Base Sky / Shader Backdrop
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            cfg.sceneStyle == "liquid_orbs" &&
            canvas.isHardwareAccelerated
        ) {
            drawAgslLiquidBackdrop(canvas, width, height, pal, t, px, py)
        } else {
            bgPaint.shader = LinearGradient(
                0f, 0f, width * 0.3f, height,
                pal.bgTop, pal.bgBottom,
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(0f, 0f, width, height, bgPaint)
        }

        // 2. Scene-specific 3D Parallax Layers
        when (cfg.sceneStyle) {
            "horizon_layers" -> drawHorizonLayers(canvas, width, height, pal, t, px, py, nowTime, prayerTimes)
            "starfield_geometry" -> drawStarfieldGeometry(canvas, width, height, pal, t, px, py)
            else -> drawLiquidOrbs(canvas, width, height, pal, t, px, py)
        }

        // 3. Touch Ripple Glass Wave
        if (state.rippleProgress in 0f..0.99f && state.rippleX >= 0f && state.rippleY >= 0f) {
            val r = min(width, height) * (0.06f + state.rippleProgress * 0.42f)
            val a = (1f - state.rippleProgress) * 0.45f
            strokePaint.shader = null
            strokePaint.color = ScenePaletteEngine.withAlpha(Color.WHITE, a)
            strokePaint.strokeWidth = 3f * (1f - state.rippleProgress * 0.6f)
            canvas.drawCircle(state.rippleX, state.rippleY, r, strokePaint)
            strokePaint.color = ScenePaletteEngine.withAlpha(pal.primary, a * 0.8f)
            strokePaint.strokeWidth = 6f * (1f - state.rippleProgress * 0.5f)
            canvas.drawCircle(state.rippleX, state.rippleY, r * 0.86f, strokePaint)
        }

        // 4. Built-in 3D Glass Clock & Info Overlay
        val drawBigClock = when (cfg.clockMode) {
            "always" -> true
            "none" -> false
            else -> !state.isLockScreen // "smart": full 3D clock on Home Screen, halo + info pill on Lock Screen
        }
        if (cfg.clockMode == "smart" && state.isLockScreen) {
            drawLockScreenHaloAndPill(canvas, width, height, pal, cfg, today, nowTime, prayerTimes, state, px, py)
        } else if (drawBigClock) {
            drawBuiltInClock(canvas, width, height, pal, cfg, today, nowTime, prayerTimes, state, px, py)
        }

        return pal
    }

    private fun drawAgslLiquidBackdrop(
        canvas: Canvas, w: Float, h: Float,
        pal: ResolvedScenePalette, t: Float, px: Float, py: Float
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        val shader = (cachedAgslShader as? RuntimeShader) ?: runCatching {
            RuntimeShader(LIQUID_GLASS_AGSL)
        }.getOrNull().also { cachedAgslShader = it }

        if (shader == null) {
            bgPaint.shader = LinearGradient(0f, 0f, 0f, h, pal.bgTop, pal.bgBottom, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w, h, bgPaint)
            return
        }

        shader.setFloatUniform("uRes", w, h)
        shader.setFloatUniform("uTime", t)
        shader.setFloatUniform("uTilt", px, py)
        shader.setColorUniform("uBgTop", pal.bgTop)
        shader.setColorUniform("uBgBot", pal.bgBottom)
        shader.setColorUniform("uPrimary", pal.primary)
        shader.setColorUniform("uSecondary", pal.secondary)
        bgPaint.shader = shader
        canvas.drawRect(0f, 0f, w, h, bgPaint)
    }

    private fun drawLiquidOrbs(
        canvas: Canvas, w: Float, h: Float,
        pal: ResolvedScenePalette, t: Float, px: Float, py: Float
    ) {
        val base = min(w, h)
        // Far ambient bloom
        drawOrb(canvas, w * (0.20f + sin(t * 0.25f) * 0.08f) + px * 26f, h * (0.18f + cos(t * 0.21f) * 0.05f) + py * 20f, base * 0.52f, pal.primary, 0.34f, false)
        drawOrb(canvas, w * (0.84f + cos(t * 0.22f) * 0.07f) - px * 32f, h * (0.56f + sin(t * 0.28f) * 0.06f) + py * 26f, base * 0.46f, pal.secondary, 0.30f, false)
        drawOrb(canvas, w * (0.42f + sin(t * 0.19f) * 0.10f) + px * 18f, h * (0.84f + cos(t * 0.24f) * 0.05f) - py * 18f, base * 0.48f, pal.tertiary, 0.26f, false)

        // Foreground 3D frosted glass spheres (react stronger to phone tilt!)
        drawOrb(canvas, w * 0.16f + px * 58f, h * 0.72f + py * 46f + sin(t * 0.5f) * 14f, base * 0.16f, pal.primary, 0.52f, true)
        drawOrb(canvas, w * 0.85f + px * 70f, h * 0.26f + py * 52f + cos(t * 0.42f) * 16f, base * 0.12f, pal.secondary, 0.56f, true)
        drawOrb(canvas, w * 0.56f + px * 42f, h * 0.64f + py * 38f + sin(t * 0.38f + 1.4f) * 10f, base * 0.08f, Color.WHITE, 0.32f, true)
    }

    private fun drawOrb(
        canvas: Canvas, cx: Float, cy: Float, r: Float,
        color: Int, alpha: Float, glassy: Boolean
    ) {
        shapePaint.shader = RadialGradient(
            if (glassy) cx - r * 0.32f else cx,
            if (glassy) cy - r * 0.34f else cy,
            r * if (glassy) 1.15f else 1.0f,
            if (glassy) intArrayOf(
                ScenePaletteEngine.withAlpha(Color.WHITE, alpha * 0.75f),
                ScenePaletteEngine.withAlpha(color, alpha * 0.55f),
                ScenePaletteEngine.withAlpha(color, alpha * 0.12f)
            ) else intArrayOf(
                ScenePaletteEngine.withAlpha(color, alpha),
                Color.TRANSPARENT
            ),
            if (glassy) floatArrayOf(0f, 0.45f, 1f) else null,
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, r, shapePaint)
        if (glassy) {
            strokePaint.strokeWidth = 1.6f
            strokePaint.shader = LinearGradient(
                cx - r, cy - r, cx + r, cy + r,
                ScenePaletteEngine.withAlpha(Color.WHITE, 0.62f),
                ScenePaletteEngine.withAlpha(color, 0.18f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, strokePaint)
        }
    }

    private fun drawHorizonLayers(
        canvas: Canvas, w: Float, h: Float,
        pal: ResolvedScenePalette, t: Float, px: Float, py: Float,
        now: LocalTime, times: DailyPrayerTimes
    ) {
        // Compute subtle sun/moon arc progress across the day
        val minutesNow = now.hour * 60 + now.minute
        val sunStart = times.sunrise.hour * 60 + times.sunrise.minute
        val sunEnd = times.maghrib.hour * 60 + times.maghrib.minute
        val dayFrac = ((minutesNow - sunStart).toFloat() / (sunEnd - sunStart).coerceAtLeast(1)).coerceIn(0f, 1f)
        val orbX = w * (0.18f + dayFrac * 0.64f) + px * 22f
        val orbY = h * (0.48f - sin(dayFrac * PI.toFloat()) * 0.24f) + py * 18f
        val orbR = min(w, h) * 0.16f

        // Celestial glow + disc
        drawOrb(canvas, orbX, orbY, orbR * 2.4f, pal.primary, 0.35f, false)
        drawOrb(canvas, orbX, orbY, orbR * 0.62f, Color.WHITE, 0.80f, true)

        // Subtle high stars
        drawStars(canvas, w, h * 0.56f, t, px * 16f, py * 12f, 0.55f)

        // 4 Layered Parallax Ridges (back to front = increasing depth shift)
        val layers = floatArrayOf(0.58f, 0.66f, 0.75f, 0.85f)
        layers.forEachIndexed { idx, baseYFrac ->
            val depthMul = (idx + 1) * 18f
            val baseY = h * baseYFrac + py * (idx + 1) * 9f
            val amp = h * (0.045f - idx * 0.005f)
            val tint = ScenePaletteEngine.blendColors(
                pal.bgBottom,
                if (idx % 2 == 0) pal.primary else pal.secondary,
                0.28f - idx * 0.06f
            )
            path.reset()
            path.moveTo(-40f, h + 40f)
            val steps = 8
            for (s in 0..steps) {
                val frac = s.toFloat() / steps
                val x = -40f + (w + 80f) * frac + px * depthMul
                val wave = sin(frac * PI.toFloat() * (1.8f + idx * 0.5f) + t * (0.18f + idx * 0.05f) + idx * 1.4f)
                path.lineTo(x, baseY + wave * amp)
            }
            path.lineTo(w + 40f, h + 40f)
            path.close()
            shapePaint.shader = LinearGradient(
                0f, baseY - amp, 0f, h,
                ScenePaletteEngine.withAlpha(tint, 0.65f + idx * 0.09f),
                ScenePaletteEngine.withAlpha(pal.bgTop, 0.96f),
                Shader.TileMode.CLAMP
            )
            canvas.drawPath(path, shapePaint)

            // Specular mist rim on ridge crest
            strokePaint.shader = null
            strokePaint.strokeWidth = 1.4f
            strokePaint.color = ScenePaletteEngine.withAlpha(pal.primary, 0.25f - idx * 0.03f)
            canvas.drawPath(path, strokePaint)
        }
    }

    private fun drawStarfieldGeometry(
        canvas: Canvas, w: Float, h: Float,
        pal: ResolvedScenePalette, t: Float, px: Float, py: Float
    ) {
        drawOrb(canvas, w * 0.5f + px * 22f, h * 0.44f + py * 18f, min(w, h) * 0.60f, pal.primary, 0.26f, false)
        drawStars(canvas, w, h, t, px * 32f, py * 24f, 0.85f)

        // Centered rotating Islamic 8-point octagram glass rings with 3D depth separation
        val cx = w * 0.5f + px * 42f
        val cy = h * 0.48f + py * 32f
        val base = min(w, h)
        for (ring in 0..2) {
            val side = base * (0.44f + ring * 0.14f)
            val rotDeg = t * (4.5f - ring * 1.3f) * (if (ring % 2 == 0) 1f else -1f)
            val rColor = if (ring == 1) pal.secondary else pal.primary
            val rx = cx + px * (ring - 1) * 16f
            val ry = cy + py * (ring - 1) * 12f
            canvas.save()
            canvas.translate(rx, ry)
            canvas.rotate(rotDeg)
            strokePaint.shader = null
            strokePaint.strokeWidth = if (ring == 0) 2.2f else 1.4f
            strokePaint.color = ScenePaletteEngine.withAlpha(rColor, 0.42f - ring * 0.09f)
            rectF.set(-side / 2f, -side / 2f, side / 2f, side / 2f)
            canvas.drawRoundRect(rectF, side * 0.07f, side * 0.07f, strokePaint)
            canvas.rotate(45f)
            strokePaint.color = ScenePaletteEngine.withAlpha(Color.WHITE, 0.26f - ring * 0.05f)
            canvas.drawRoundRect(rectF, side * 0.07f, side * 0.07f, strokePaint)
            canvas.restore()
        }
    }

    private fun drawStars(
        canvas: Canvas, w: Float, h: Float, t: Float,
        offsetX: Float, offsetY: Float, maxAlpha: Float
    ) {
        shapePaint.shader = null
        for (i in starsX.indices) {
            val z = starsZ[i]
            val sx = ((starsX[i] * w + offsetX * z) % w + w) % w
            val sy = ((starsY[i] * h + offsetY * z) % h + h) % h
            val twinkle = 0.35f + 0.65f * ((sin(t * (1.2f + z * 1.6f) + i) + 1f) * 0.5f)
            shapePaint.color = ScenePaletteEngine.withAlpha(Color.WHITE, twinkle * z * maxAlpha)
            canvas.drawCircle(sx, sy, 1.1f + z * 2.1f, shapePaint)
        }
    }

    private fun drawLockScreenHaloAndPill(
        canvas: Canvas, w: Float, h: Float,
        pal: ResolvedScenePalette, cfg: StudioSceneConfig,
        today: LocalDate, now: LocalTime, times: DailyPrayerTimes,
        state: SceneRenderState, px: Float, py: Float
    ) {
        // Subtle glowing glass halo behind stock Android Lock Screen clock (so NO two clocks overlap!)
        val haloCx = w * 0.5f + px * 16f
        val haloCy = h * 0.24f + py * 12f
        val haloR = min(w, h) * 0.30f
        strokePaint.shader = LinearGradient(
            haloCx - haloR, haloCy - haloR, haloCx + haloR, haloCy + haloR,
            ScenePaletteEngine.withAlpha(pal.primary, 0.38f),
            ScenePaletteEngine.withAlpha(Color.WHITE, 0.08f),
            Shader.TileMode.CLAMP
        )
        strokePaint.strokeWidth = 2f
        canvas.drawCircle(haloCx, haloCy, haloR, strokePaint)

        // Place Jalali/Hijri + Next Prayer glass pill cleanly below the system clock
        if (cfg.showDatesBelowClock || cfg.showNextPrayerChip) {
            drawInfoPill(canvas, w, h * 0.48f + py * 14f, px * 14f, pal, cfg, today, now, times, state)
        }
    }

    private fun drawBuiltInClock(
        canvas: Canvas, w: Float, h: Float,
        pal: ResolvedScenePalette, cfg: StudioSceneConfig,
        today: LocalDate, now: LocalTime, times: DailyPrayerTimes,
        state: SceneRenderState, px: Float, py: Float
    ) {
        val cx = w * 0.5f + px * 26f
        val cy = h * cfg.clockVerticalBias.coerceIn(0.16f, 0.72f) + py * 18f
        val scale = cfg.clockScale.coerceIn(0.7f, 1.35f)
        val baseSize = min(w, h) * 0.19f * scale

        val displayHour = if (cfg.use24Hour) now.hour else {
            val h12 = now.hour % 12
            if (h12 == 0) 12 else h12
        }
        val hh = "%02d".format(displayHour)
        val mm = "%02d".format(now.minute)
        val timeText = if (cfg.showPersianDigits) PersianDateUtil.toFaDigits("$hh:$mm") else "$hh:$mm"

        if (cfg.clockStyle == "vertical_split") {
            val hText = if (cfg.showPersianDigits) PersianDateUtil.toFaDigits(hh) else hh
            val mText = if (cfg.showPersianDigits) PersianDateUtil.toFaDigits(mm) else mm
            val sz = baseSize * 1.12f
            draw3DText(canvas, hText, cx, cy - sz * 0.14f, sz, boldFont, Color.WHITE, pal.primary)
            draw3DText(canvas, mText, cx, cy + sz * 0.72f, sz, boldFont, ScenePaletteEngine.blendColors(Color.WHITE, pal.primary, 0.45f), pal.secondary)
            if (cfg.showDatesBelowClock || cfg.showNextPrayerChip) {
                drawInfoPill(canvas, w, cy + sz * 1.04f, px * 16f, pal, cfg, today, now, times, state)
            }
            return
        }

        val clockFont = when (cfg.clockStyle) {
            "minimal_thin" -> regularFont
            "persian_classic" -> mediumFont
            else -> boldFont
        }

        if (cfg.clockStyle == "persian_classic") {
            val boxW = w * 0.72f * scale.coerceAtMost(1.18f)
            val boxH = baseSize * 1.48f
            rectF.set(cx - boxW / 2f, cy - boxH * 0.66f, cx + boxW / 2f, cy + boxH * 0.34f)
            shapePaint.shader = LinearGradient(
                rectF.left, rectF.top, rectF.right, rectF.bottom,
                ScenePaletteEngine.withAlpha(Color.WHITE, 0.13f),
                ScenePaletteEngine.withAlpha(pal.primary, 0.08f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rectF, boxH * 0.28f, boxH * 0.28f, shapePaint)
            strokePaint.strokeWidth = 1.6f
            strokePaint.shader = LinearGradient(
                rectF.left, rectF.top, rectF.right, rectF.bottom,
                ScenePaletteEngine.withAlpha(Color.WHITE, 0.55f),
                ScenePaletteEngine.withAlpha(pal.primary, 0.25f),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rectF, boxH * 0.28f, boxH * 0.28f, strokePaint)
        }

        draw3DText(
            canvas = canvas,
            text = timeText,
            x = cx,
            y = cy,
            size = baseSize,
            font = clockFont,
            fillColor = Color.WHITE,
            glowColor = pal.primary
        )

        if (cfg.showDatesBelowClock || cfg.showNextPrayerChip) {
            drawInfoPill(canvas, w, cy + baseSize * 0.56f, px * 16f, pal, cfg, today, now, times, state)
        }
    }

    private fun draw3DText(
        canvas: Canvas, text: String, x: Float, y: Float,
        size: Float, font: Typeface, fillColor: Int, glowColor: Int
    ) {
        textPaint.typeface = font
        textPaint.textSize = size
        textPaint.shader = null
        // Deep subtle drop shadow for floating 3D pop
        textPaint.color = ScenePaletteEngine.withAlpha(Color.BLACK, 0.38f)
        canvas.drawText(text, x + 2.5f, y + 6f, textPaint)
        // Soft colored back glow
        textPaint.setShadowLayer(22f, 0f, 4f, ScenePaletteEngine.withAlpha(glowColor, 0.55f))
        textPaint.shader = LinearGradient(
            x, y - size * 0.85f, x, y + size * 0.12f,
            fillColor,
            ScenePaletteEngine.blendColors(fillColor, glowColor, 0.28f),
            Shader.TileMode.CLAMP
        )
        canvas.drawText(text, x, y, textPaint)
        textPaint.clearShadowLayer()
        textPaint.shader = null
    }

    private fun drawInfoPill(
        canvas: Canvas, w: Float, topY: Float, offsetX: Float,
        pal: ResolvedScenePalette, cfg: StudioSceneConfig,
        today: LocalDate, now: LocalTime, times: DailyPrayerTimes,
        state: SceneRenderState
    ) {
        val triple = PersianDateUtil.tripleFor(today, state.hijriOffsetDays)
        val lines = buildList {
            if (cfg.showDatesBelowClock) {
                add("${triple.jalali.weekdayName} ${triple.jalali.formattedShort()}  •  ${triple.hijri.formattedShort()}")
            }
            if (cfg.showNextPrayerChip) {
                val (slot, pTime) = times.nextPrayer(now)
                add("اذان بعدی: ${slot.labelFa} ${DailyPrayerTimes.formatFa(pTime)} (${state.cityNameFa})")
            }
        }
        if (lines.isEmpty()) return

        val fontSize = (min(w, 1080f) * 0.032f).coerceIn(13f, 34f)
        textPaint.typeface = mediumFont
        textPaint.textSize = fontSize
        val maxTextW = lines.maxOf { textPaint.measureText(it) }
        val pillW = (maxTextW + fontSize * 2.6f).coerceAtMost(w * 0.88f)
        val pillH = fontSize * (lines.size * 1.55f + 1.0f)
        val cx = w * 0.5f + offsetX

        rectF.set(cx - pillW / 2f, topY, cx + pillW / 2f, topY + pillH)
        shapePaint.shader = LinearGradient(
            rectF.left, rectF.top, rectF.right, rectF.bottom,
            ScenePaletteEngine.withAlpha(Color.BLACK, 0.34f),
            ScenePaletteEngine.withAlpha(pal.bgTop, 0.52f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rectF, pillH * 0.42f, pillH * 0.42f, shapePaint)
        strokePaint.strokeWidth = 1.4f
        strokePaint.shader = LinearGradient(
            rectF.left, rectF.top, rectF.right, rectF.bottom,
            ScenePaletteEngine.withAlpha(Color.WHITE, 0.42f),
            ScenePaletteEngine.withAlpha(pal.primary, 0.25f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRoundRect(rectF, pillH * 0.42f, pillH * 0.42f, strokePaint)

        lines.forEachIndexed { i, line ->
            textPaint.color = if (i == 0) Color.WHITE else ScenePaletteEngine.blendColors(Color.WHITE, pal.primary, 0.55f)
            val baseline = topY + fontSize * (1.42f + i * 1.52f)
            canvas.drawText(line, cx, baseline, textPaint)
        }
    }

    companion object {
        private const val LIQUID_GLASS_AGSL = """
            uniform float2 uRes;
            uniform float uTime;
            uniform float2 uTilt;
            layout(color) uniform half4 uBgTop;
            layout(color) uniform half4 uBgBot;
            layout(color) uniform half4 uPrimary;
            layout(color) uniform half4 uSecondary;

            half4 main(float2 fragCoord) {
                float2 uv = fragCoord / max(uRes, float2(1.0));
                float2 centered = uv - 0.5 + uTilt * 0.08;
                half4 col = mix(uBgTop, uBgBot, uv.y);

                float2 p1 = float2(0.28 + 0.14 * sin(uTime * 0.28), 0.26 + 0.10 * cos(uTime * 0.22));
                float d1 = length((uv - p1) * float2(1.0, uRes.y / max(uRes.x, 1.0)));
                col += uPrimary * (0.34 * exp(-d1 * d1 * 6.5));

                float2 p2 = float2(0.76 + 0.12 * cos(uTime * 0.24), 0.64 + 0.11 * sin(uTime * 0.30));
                float d2 = length((uv - p2) * float2(1.0, uRes.y / max(uRes.x, 1.0)));
                col += uSecondary * (0.28 * exp(-d2 * d2 * 6.0));

                float wave = 0.03 * sin(centered.x * 7.0 + uTime * 0.6) * cos(centered.y * 5.0 - uTime * 0.5);
                col.rgb += half3(wave * 0.45);
                return half4(clamp(col.rgb, half3(0.0), half3(1.0)), 1.0);
            }
        """
    }
}
