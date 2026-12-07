package ir.familyrose.app.ui

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

fun specularRimBrush(isDark: Boolean, intensity: Float = 0.72f): Brush {
    val strong = if (isDark) 0.42f * intensity else 0.90f * intensity
    val mid = if (isDark) 0.08f * intensity else 0.25f * intensity
    val tail = if (isDark) 0.24f * intensity else 0.55f * intensity
    return Brush.linearGradient(
        0f to Color.White.copy(alpha = strong.coerceIn(0.08f, 0.92f)),
        0.45f to Color.White.copy(alpha = mid.coerceIn(0.03f, 0.35f)),
        1f to Color.White.copy(alpha = tail.coerceIn(0.05f, 0.65f))
    )
}

@Composable
fun LiquidBackground(
    palette: RosePalette,
    activeSlide: Int,
    modifier: Modifier = Modifier
) {
    val slideTint1 by animateColorAsState(
        targetValue = when (activeSlide) {
            1 -> palette.secondary
            2 -> palette.accent
            3 -> Color(0xFF14B8A6) // Calm study teal
            else -> palette.orb1
        },
        animationSpec = tween(700),
        label = "orb1"
    )
    val slideTint2 by animateColorAsState(
        targetValue = when (activeSlide) {
            1 -> palette.orb3
            2 -> palette.orb2
            3 -> Color(0xFF0EA5E9) // Focus cyan
            else -> palette.orb2
        },
        animationSpec = tween(700),
        label = "orb2"
    )

    val drift = if (palette.animateBackground) {
        val inf = rememberInfiniteTransition(label = "liquid_bg")
        val p by inf.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 12000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "drift"
        )
        p
    } else {
        0.5f
    }

    val orbAlpha = if (palette.isDark) 0.28f else 0.36f

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(palette.bg)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height

            val c1 = Offset(w * (0.18f + 0.14f * drift), h * (0.14f + 0.08f * drift))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(slideTint1.copy(alpha = orbAlpha), Color.Transparent),
                    center = c1,
                    radius = w * 0.72f
                ),
                radius = w * 0.72f,
                center = c1
            )

            val c2 = Offset(w * (0.86f - 0.14f * drift), h * (0.46f + 0.10f * (1f - drift)))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(slideTint2.copy(alpha = orbAlpha * 0.9f), Color.Transparent),
                    center = c2,
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
                center = c2
            )

            val c3 = Offset(w * (0.35f + 0.16f * (1f - drift)), h * (0.86f - 0.08f * drift))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.orb3.copy(alpha = orbAlpha * 0.85f), Color.Transparent),
                    center = c3,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = c3
            )
        }
    }
}

@Composable
fun Modifier.glisseGlassSurface(
    shape: Shape,
    isChrome: Boolean = false,
    customTint: Color? = null
): Modifier {
    val palette = LocalRosePalette.current
    val hazeState = LocalHazeState.current
    val baseTint = customTint ?: if (isChrome) palette.glassVeil else palette.card
    val rim = specularRimBrush(palette.isDark, palette.glassIntensity)

    val clipped = this.clip(shape)
    val glassMod = if (hazeState != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && palette.glassIntensity > 0.30f) {
        val blur = ((if (isChrome) 22f else 14f) * palette.glassIntensity).dp
        clipped.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = palette.bg,
                tints = listOf(HazeTint(baseTint)),
                blurRadius = blur,
                noiseFactor = if (isChrome) 0.04f else 0.02f
            )
        )
    } else {
        val sheen = Brush.verticalGradient(
            listOf(
                baseTint.copy(alpha = (baseTint.alpha + 0.10f).coerceAtMost(0.95f)),
                baseTint
            )
        )
        clipped.background(sheen)
    }

    return glassMod.border(
        width = if (isChrome) 1.1.dp else 0.9.dp,
        brush = rim,
        shape = shape
    )
}

@Composable
fun GlisseCard(
    modifier: Modifier = Modifier,
    cornerDp: Dp? = null,
    paddingDp: Dp = 14.dp,
    isChrome: Boolean = false,
    customTint: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalRosePalette.current
    val shape = RoundedCornerShape(cornerDp ?: palette.cornerBaseDp.dp)
    Column(
        modifier = modifier
            .glisseGlassSurface(shape = shape, isChrome = isChrome, customTint = customTint)
            .padding(paddingDp),
        content = content
    )
}

@Composable
fun GlissePill(
    modifier: Modifier = Modifier,
    isChrome: Boolean = true,
    customTint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalRosePalette.current
    val shape = RoundedCornerShape((palette.cornerBaseDp + 6).dp)
    Box(
        modifier = modifier.glisseGlassSurface(shape = shape, isChrome = isChrome, customTint = customTint),
        content = content
    )
}
