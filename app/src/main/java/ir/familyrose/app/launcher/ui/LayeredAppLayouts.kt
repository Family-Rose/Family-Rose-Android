package ir.familyrose.app.launcher.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import ir.familyrose.app.launcher.model.AppCategoryBucket
import ir.familyrose.app.launcher.model.InstalledAppItem
import ir.familyrose.app.launcher.model.LauncherConfig
import ir.familyrose.app.launcher.model.LauncherScrollAxis
import ir.familyrose.app.util.PersianDateUtil
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private data class AppShelf(
    val title: String,
    val subtitle: String,
    val apps: List<InstalledAppItem>
)

private fun buildShelves(apps: List<InstalledAppItem>): List<AppShelf> {
    if (apps.isEmpty()) return emptyList()
    val grouped = apps.groupBy { it.category }.toSortedMap(compareBy { it.sortOrder })
    val shelves = mutableListOf<AppShelf>()
    for ((cat, list) in grouped) {
        if (list.size <= 8) {
            shelves.add(
                AppShelf(
                    title = cat.labelFa,
                    subtitle = "${PersianDateUtil.toFaDigits(list.size)} برنامه",
                    apps = list
                )
            )
        } else {
            val chunks = list.chunked(8)
            chunks.forEachIndexed { idx, part ->
                shelves.add(
                    AppShelf(
                        title = "${cat.labelFa} (${PersianDateUtil.toFaDigits(idx + 1)})",
                        subtitle = "${PersianDateUtil.toFaDigits(part.size)} برنامه",
                        apps = part
                    )
                )
            }
        }
    }
    return shelves
}

/**
 * STYLE 1: Stacked Floating 3D Glass Shelves
 * Shelves scale, fade, tilt in 3D, and slide with depth elevation as you scroll
 * vertically or horizontally.
 */
@Composable
fun StackedCardsLayout(
    apps: List<InstalledAppItem>,
    config: LauncherConfig,
    accentColor: Color,
    secondaryColor: Color,
    tiltX: Float,
    tiltY: Float,
    selfPackage: String,
    onLaunch: (InstalledAppItem) -> Unit,
    onTogglePin: (InstalledAppItem) -> Unit,
    onAppInfo: (InstalledAppItem) -> Unit,
    onUninstall: (InstalledAppItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val shelves = remember(apps) { buildShelves(apps) }
    val isHorizontal = config.scrollAxisEnum() == LauncherScrollAxis.HORIZONTAL
    val listState = rememberLazyListState()
    val densityPx = LocalDensity.current.density
    val depth = config.depthBlurIntensity.coerceIn(0f, 1f)
    val parallax = config.parallaxIntensity.coerceIn(0f, 1f)

    if (isHorizontal) {
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            itemsIndexed(shelves, key = { idx, s -> "${s.title}_$idx" }) { index, shelf ->
                val metrics by remember(index) {
                    derivedStateOf {
                        val info = listState.layoutInfo
                        val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == index }
                        if (itemInfo == null || info.viewportSize.width == 0) 0f
                        else {
                            val center = info.viewportStartOffset + info.viewportSize.width / 2f
                            val itemCenter = itemInfo.offset + itemInfo.size / 2f
                            ((itemCenter - center) / (info.viewportSize.width * 0.72f)).coerceIn(-1.2f, 1.2f)
                        }
                    }
                }
                val absD = abs(metrics).coerceIn(0f, 1f)
                val smoothScale by animateFloatAsState(
                    targetValue = 1f - absD * (0.12f + 0.06f * depth),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "h_scale"
                )
                GlassShelfCard(
                    shelf = shelf,
                    accentColor = accentColor,
                    secondaryColor = secondaryColor,
                    depthBlur = depth,
                    selfPackage = selfPackage,
                    onLaunch = onLaunch,
                    onTogglePin = onTogglePin,
                    onAppInfo = onAppInfo,
                    onUninstall = onUninstall,
                    modifier = Modifier
                        .width(308.dp)
                        .graphicsLayer {
                            scaleX = smoothScale
                            scaleY = smoothScale
                            alpha = (1f - absD * 0.34f).coerceIn(0.45f, 1f)
                            rotationY = (-metrics * (14f * depth) + tiltX * 6f * parallax)
                            rotationX = (-tiltY * 5f * parallax)
                            translationY = (absD * 22f * depth) + (tiltY * 14f * parallax)
                            translationX = tiltX * 12f * parallax
                            cameraDistance = 14f * densityPx
                        }
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            itemsIndexed(shelves, key = { idx, s -> "${s.title}_$idx" }) { index, shelf ->
                val normOffset by remember(index) {
                    derivedStateOf {
                        val info = listState.layoutInfo
                        val itemInfo = info.visibleItemsInfo.firstOrNull { it.index == index }
                        if (itemInfo == null || info.viewportSize.height == 0) 0f
                        else {
                            val center = info.viewportStartOffset + info.viewportSize.height * 0.44f
                            val itemCenter = itemInfo.offset + itemInfo.size / 2f
                            ((itemCenter - center) / (info.viewportSize.height * 0.65f)).coerceIn(-1.2f, 1.2f)
                        }
                    }
                }
                val absD = abs(normOffset).coerceIn(0f, 1f)
                val smoothScale by animateFloatAsState(
                    targetValue = 1f - absD * (0.09f + 0.06f * depth),
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "v_scale"
                )
                GlassShelfCard(
                    shelf = shelf,
                    accentColor = accentColor,
                    secondaryColor = secondaryColor,
                    depthBlur = depth,
                    selfPackage = selfPackage,
                    onLaunch = onLaunch,
                    onTogglePin = onTogglePin,
                    onAppInfo = onAppInfo,
                    onUninstall = onUninstall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = smoothScale
                            scaleY = smoothScale
                            alpha = (1f - absD * 0.30f).coerceIn(0.48f, 1f)
                            rotationX = (normOffset * (11f * depth) - tiltY * 5f * parallax)
                            rotationY = (tiltX * 5.5f * parallax)
                            translationX = tiltX * 14f * parallax
                            translationY = (-normOffset * 14f * depth) + (tiltY * 10f * parallax)
                            cameraDistance = 15f * densityPx
                        }
                )
            }
        }
    }
}

@Composable
private fun GlassShelfCard(
    shelf: AppShelf,
    accentColor: Color,
    secondaryColor: Color,
    depthBlur: Float,
    selfPackage: String,
    onLaunch: (InstalledAppItem) -> Unit,
    onTogglePin: (InstalledAppItem) -> Unit,
    onAppInfo: (InstalledAppItem) -> Unit,
    onUninstall: (InstalledAppItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val veilAlpha = (0.14f + depthBlur * 0.14f).coerceIn(0.10f, 0.32f)
    Column(
        modifier = modifier
            .shadow(elevation = (10 + depthBlur * 14).dp, shape = RoundedCornerShape(26.dp), ambientColor = accentColor.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.55f))
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        Color(0xFF141A2E).copy(alpha = 0.62f + veilAlpha * 0.55f),
                        Color(0xFF0B0F1D).copy(alpha = 0.72f + veilAlpha * 0.45f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.38f),
                        accentColor.copy(alpha = 0.26f),
                        secondaryColor.copy(alpha = 0.14f)
                    )
                ),
                shape = RoundedCornerShape(26.dp)
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Text(shelf.title, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            }
            Text(shelf.subtitle, fontSize = 10.sp, color = Color.White.copy(alpha = 0.65f))
        }

        // Clean 4-per-row floating plate layout inside each shelf card
        shelf.apps.chunked(4).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                rowItems.forEach { item ->
                    GlassAppTile(
                        item = item,
                        accentColor = accentColor,
                        iconSize = 44.dp,
                        isSelfPackage = item.packageName == selfPackage,
                        onLaunch = onLaunch,
                        onTogglePin = onTogglePin,
                        onAppInfo = onAppInfo,
                        onUninstall = onUninstall,
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(4 - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * STYLE 2: Minimal Hero + Scrollable Ribbon Rail
 * Clean breathing room for clock & sky with a tactile spring-scaled app ribbon rail.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MinimalRailLayout(
    apps: List<InstalledAppItem>,
    config: LauncherConfig,
    accentColor: Color,
    tiltX: Float,
    tiltY: Float,
    selfPackage: String,
    onLaunch: (InstalledAppItem) -> Unit,
    onTogglePin: (InstalledAppItem) -> Unit,
    onAppInfo: (InstalledAppItem) -> Unit,
    onUninstall: (InstalledAppItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val isHorizontal = config.scrollAxisEnum() == LauncherScrollAxis.HORIZONTAL
    val listState = rememberLazyListState()
    val parallax = config.parallaxIntensity.coerceIn(0f, 1f)
    val depth = config.depthBlurIntensity.coerceIn(0f, 1f)

    if (isHorizontal) {
        LazyRow(
            state = listState,
            flingBehavior = rememberSnapFlingBehavior(lazyListState = listState),
            contentPadding = PaddingValues(horizontal = 36.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = modifier.fillMaxWidth()
        ) {
            itemsIndexed(apps, key = { _, a -> a.componentKey }) { index, item ->
                val norm by remember(index) {
                    derivedStateOf {
                        val info = listState.layoutInfo
                        val ii = info.visibleItemsInfo.firstOrNull { it.index == index }
                        if (ii == null || info.viewportSize.width == 0) 0f
                        else {
                            val c = info.viewportStartOffset + info.viewportSize.width / 2f
                            ((ii.offset + ii.size / 2f - c) / (info.viewportSize.width * 0.5f)).coerceIn(-1f, 1f)
                        }
                    }
                }
                val dist = abs(norm)
                val scale by animateFloatAsState(
                    targetValue = 1.08f - dist * (0.24f + 0.08f * depth),
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMedium),
                    label = "rail_h_scale"
                )
                RailPillCard(
                    item = item,
                    accentColor = accentColor,
                    focused = dist < 0.28f,
                    selfPackage = selfPackage,
                    vertical = true,
                    onLaunch = onLaunch,
                    onTogglePin = onTogglePin,
                    onAppInfo = onAppInfo,
                    onUninstall = onUninstall,
                    modifier = Modifier
                        .width(126.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = (1f - dist * 0.42f).coerceIn(0.42f, 1f)
                            translationY = (dist * 24f * depth) + (tiltY * 14f * parallax)
                            translationX = tiltX * 12f * parallax
                        }
                )
            }
        }
    } else {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
            modifier = modifier.fillMaxWidth()
        ) {
            itemsIndexed(apps, key = { _, a -> a.componentKey }) { index, item ->
                val norm by remember(index) {
                    derivedStateOf {
                        val info = listState.layoutInfo
                        val ii = info.visibleItemsInfo.firstOrNull { it.index == index }
                        if (ii == null || info.viewportSize.height == 0) 0f
                        else {
                            val c = info.viewportStartOffset + info.viewportSize.height * 0.42f
                            ((ii.offset + ii.size / 2f - c) / (info.viewportSize.height * 0.56f)).coerceIn(-1f, 1f)
                        }
                    }
                }
                val dist = abs(norm)
                val scale by animateFloatAsState(
                    targetValue = 1.03f - dist * (0.14f + 0.06f * depth),
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
                    label = "rail_v_scale"
                )
                RailPillCard(
                    item = item,
                    accentColor = accentColor,
                    focused = dist < 0.24f,
                    selfPackage = selfPackage,
                    vertical = false,
                    onLaunch = onLaunch,
                    onTogglePin = onTogglePin,
                    onAppInfo = onAppInfo,
                    onUninstall = onUninstall,
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            alpha = (1f - dist * 0.38f).coerceIn(0.45f, 1f)
                            translationX = (tiltX * 16f * parallax) - (dist * 10f * depth)
                            translationY = tiltY * 8f * parallax
                        }
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RailPillCard(
    item: InstalledAppItem,
    accentColor: Color,
    focused: Boolean,
    selfPackage: String,
    vertical: Boolean,
    onLaunch: (InstalledAppItem) -> Unit,
    onTogglePin: (InstalledAppItem) -> Unit,
    onAppInfo: (InstalledAppItem) -> Unit,
    onUninstall: (InstalledAppItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val bgAlpha = if (focused) 0.78f else 0.50f
    val borderColor = if (focused) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.18f)

    if (vertical) {
        Column(
            modifier = modifier
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF101627).copy(alpha = bgAlpha))
                .border(1.1.dp, borderColor, RoundedCornerShape(24.dp))
                .padding(horizontal = 8.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassAppTile(
                item = item,
                accentColor = accentColor,
                iconSize = 52.dp,
                showLabel = true,
                isSelfPackage = item.packageName == selfPackage,
                onLaunch = onLaunch,
                onTogglePin = onTogglePin,
                onAppInfo = onAppInfo,
                onUninstall = onUninstall
            )
            Text(item.category.labelFa, fontSize = 9.sp, color = accentColor.copy(alpha = 0.9f))
        }
    } else {
        Row(
            modifier = modifier
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF101627).copy(alpha = bgAlpha))
                .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                .combinedClickable(onClick = { onLaunch(item) }, onLongClick = { onTogglePin(item) })
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            GlassAppTile(
                item = item,
                accentColor = accentColor,
                iconSize = 38.dp,
                showLabel = false,
                isSelfPackage = item.packageName == selfPackage,
                onLaunch = onLaunch,
                onTogglePin = onTogglePin,
                onAppInfo = onAppInfo,
                onUninstall = onUninstall
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.label,
                    fontSize = 13.sp,
                    fontWeight = if (focused) FontWeight.ExtraBold else FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    item.category.labelFa,
                    fontSize = 10.sp,
                    color = if (focused) accentColor else Color.White.copy(alpha = 0.55f)
                )
            }
            if (item.isPinned) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
            }
        }
    }
}

/**
 * STYLE 3: Free Orbital 3D Canvas
 * Apps orbit in concentric depth rings around a luminous central search node,
 * responding smoothly to gyroscope tilt and drag/pan gestures.
 */
@Composable
fun OrbitalCanvasLayout(
    apps: List<InstalledAppItem>,
    config: LauncherConfig,
    accentColor: Color,
    secondaryColor: Color,
    timeSec: Float,
    tiltX: Float,
    tiltY: Float,
    selfPackage: String,
    onLaunch: (InstalledAppItem) -> Unit,
    onTogglePin: (InstalledAppItem) -> Unit,
    onAppInfo: (InstalledAppItem) -> Unit,
    onUninstall: (InstalledAppItem) -> Unit,
    onOpenSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var orbitSpin by remember { mutableFloatStateOf(0f) }

    val smoothPanX by animateFloatAsState(panX, spring(stiffness = Spring.StiffnessLow), label = "orb_px")
    val smoothPanY by animateFloatAsState(panY, spring(stiffness = Spring.StiffnessLow), label = "orb_py")
    val smoothSpin by animateFloatAsState(orbitSpin, spring(stiffness = Spring.StiffnessLow), label = "orb_spin")

    val isHorizontal = config.scrollAxisEnum() == LauncherScrollAxis.HORIZONTAL
    val parallax = config.parallaxIntensity.coerceIn(0f, 1f)
    val depth = config.depthBlurIntensity.coerceIn(0f, 1f)
    val orbitApps = remember(apps) { apps.take(18) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(isHorizontal) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    if (isHorizontal) {
                        orbitSpin += dragAmount.x * 0.006f
                        panY = (panY + dragAmount.y * 0.4f).coerceIn(-90f, 90f)
                    } else {
                        orbitSpin += dragAmount.y * 0.006f
                        panX = (panX + dragAmount.x * 0.4f).coerceIn(-90f, 90f)
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val minDim = min(wPx, hPx)
        val cx = wPx / 2f + tiltX * 26f * parallax + smoothPanX
        val cy = hPx * 0.48f + tiltY * 22f * parallax + smoothPanY

        // Subtle orbital depth ring outlines
        val ring1R = minDim * 0.28f
        val ring2R = minDim * 0.43f
        Box(
            modifier = Modifier
                .size(with(density) { (ring1R * 2f).toDp() })
                .graphicsLayer {
                    translationX = tiltX * 14f * parallax + smoothPanX * 0.5f
                    translationY = tiltY * 12f * parallax + smoothPanY * 0.5f
                }
                .border(1.dp, accentColor.copy(alpha = 0.24f), CircleShape)
        )
        Box(
            modifier = Modifier
                .size(with(density) { (ring2R * 2f).toDp() })
                .graphicsLayer {
                    translationX = tiltX * 22f * parallax + smoothPanX * 0.35f
                    translationY = tiltY * 18f * parallax + smoothPanY * 0.35f
                }
                .border(1.dp, secondaryColor.copy(alpha = 0.18f), CircleShape)
        )

        // Central luminous search node
        Column(
            modifier = Modifier
                .size(86.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(accentColor.copy(alpha = 0.45f), Color(0xFF0E1426).copy(alpha = 0.78f))
                    )
                )
                .border(1.3.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                .clickable { onOpenSearch() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(Icons.Rounded.Search, contentDescription = "جست‌وجو", tint = Color.White, modifier = Modifier.size(22.dp))
            Text("همه اپ‌ها", fontSize = 9.sp, color = Color.White, fontWeight = FontWeight.Bold)
        }

        // Orbiting app bubbles on 2 concentric 3D depth rings
        val innerCount = min(6, orbitApps.size)
        val outerApps = if (orbitApps.size > innerCount) orbitApps.drop(innerCount) else emptyList()
        val drift = if (config.animateBackground) timeSec * 0.08f else 0f

        orbitApps.take(innerCount).forEachIndexed { idx, item ->
            val baseAngle = (idx.toFloat() / innerCount.coerceAtLeast(1)) * (2f * PI.toFloat())
            val ang = baseAngle + smoothSpin + drift
            val rx = ring1R * cos(ang) + tiltX * 36f * parallax
            val ry = ring1R * 0.88f * sin(ang) + tiltY * 28f * parallax
            val depthFactor = ((sin(ang) + 1f) * 0.5f) // 0=back, 1=front
            val scale = 0.82f + depthFactor * (0.24f * depth + 0.08f)
            GlassAppTile(
                item = item,
                accentColor = accentColor,
                iconSize = 40.dp,
                showLabel = depthFactor > 0.42f,
                isSelfPackage = item.packageName == selfPackage,
                onLaunch = onLaunch,
                onTogglePin = onTogglePin,
                onAppInfo = onAppInfo,
                onUninstall = onUninstall,
                modifier = Modifier
                    .zIndex(depthFactor)
                    .offset {
                        IntOffset((cx + rx - wPx / 2f).roundToInt(), (cy + ry - hPx / 2f).roundToInt())
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = 0.62f + depthFactor * 0.38f
                    }
            )
        }

        outerApps.forEachIndexed { idx, item ->
            val baseAngle = (idx.toFloat() / outerApps.size.coerceAtLeast(1)) * (2f * PI.toFloat()) + 0.45f
            val ang = baseAngle - smoothSpin * 0.7f - drift * 0.55f
            val rx = ring2R * cos(ang) + tiltX * 52f * parallax
            val ry = ring2R * 0.92f * sin(ang) + tiltY * 38f * parallax
            val depthFactor = ((sin(ang) + 1f) * 0.5f)
            val scale = 0.70f + depthFactor * (0.24f * depth + 0.08f)
            GlassAppTile(
                item = item,
                accentColor = secondaryColor,
                iconSize = 36.dp,
                showLabel = false,
                isSelfPackage = item.packageName == selfPackage,
                onLaunch = onLaunch,
                onTogglePin = onTogglePin,
                onAppInfo = onAppInfo,
                onUninstall = onUninstall,
                modifier = Modifier
                    .zIndex(depthFactor * 0.7f)
                    .offset {
                        IntOffset((cx + rx - wPx / 2f).roundToInt(), (cy + ry - hPx / 2f).roundToInt())
                    }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        alpha = 0.48f + depthFactor * 0.46f
                    }
            )
        }
    }
}
