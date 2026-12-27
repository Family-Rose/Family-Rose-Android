package ir.familyrose.app.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.launcher.model.InstalledAppItem

private val iconBitmapCache = HashMap<String, ImageBitmap>()

fun rememberAppIconBitmap(item: InstalledAppItem, sizePx: Int = 128): ImageBitmap? {
    val cached = iconBitmapCache[item.componentKey]
    if (cached != null) return cached
    val drawable = item.icon ?: return null
    return runCatching {
        val bmp = drawableToBitmap(drawable, sizePx)
        bmp.asImageBitmap().also { iconBitmapCache[item.componentKey] = it }
    }.getOrNull()
}

private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
        return drawable.bitmap
    }
    val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: sizePx
    val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: sizePx
    val targetW = w.coerceIn(64, sizePx)
    val targetH = h.coerceIn(64, sizePx)
    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bmp
}

fun clearIconBitmapCache() {
    iconBitmapCache.clear()
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassAppTile(
    item: InstalledAppItem,
    accentColor: Color,
    iconSize: Dp = 46.dp,
    showLabel: Boolean = true,
    isSelfPackage: Boolean = false,
    onLaunch: (InstalledAppItem) -> Unit,
    onTogglePin: (InstalledAppItem) -> Unit,
    onAppInfo: (InstalledAppItem) -> Unit,
    onUninstall: (InstalledAppItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var menuOpen by remember { mutableStateOf(false) }
    val bitmap = remember(item.componentKey) { rememberAppIconBitmap(item) }

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .combinedClickable(
                    onClick = { onLaunch(item) },
                    onLongClick = { menuOpen = true }
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(iconSize + 10.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = 0.16f),
                                Color.White.copy(alpha = 0.05f)
                            )
                        )
                    )
                    .border(
                        width = if (item.isPinned) 1.2.dp else 0.7.dp,
                        color = if (item.isPinned) accentColor.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = item.label,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .size(iconSize)
                            .clip(RoundedCornerShape(12.dp))
                    )
                } else {
                    Text(
                        item.label.take(1),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                }
            }
            if (showLabel) {
                Text(
                    text = item.label,
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.92f),
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 70.dp)
                )
            }
        }

        DropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            containerColor = Color(0xFF171C2B)
        ) {
            DropdownMenuItem(
                text = { Text("باز کردن", color = Color.White, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Rounded.OpenInNew, null, tint = accentColor, modifier = Modifier.size(16.dp)) },
                onClick = { menuOpen = false; onLaunch(item) }
            )
            DropdownMenuItem(
                text = { Text(if (item.isPinned) "حذف از داک / برگزیده" else "سنجاق به داک / برگزیده", color = Color.White, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Rounded.PushPin, null, tint = accentColor, modifier = Modifier.size(16.dp)) },
                onClick = { menuOpen = false; onTogglePin(item) }
            )
            DropdownMenuItem(
                text = { Text("اطلاعات برنامه", color = Color.White, fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Rounded.Info, null, tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp)) },
                onClick = { menuOpen = false; onAppInfo(item) }
            )
            if (!isSelfPackage) {
                DropdownMenuItem(
                    text = { Text("حذف نصب", color = Color(0xFFF87171), fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFF87171), modifier = Modifier.size(16.dp)) },
                    onClick = { menuOpen = false; onUninstall(item) }
                )
            }
        }
    }
}
