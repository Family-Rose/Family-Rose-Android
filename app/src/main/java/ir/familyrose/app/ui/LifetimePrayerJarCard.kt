package ir.familyrose.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.util.PersianDateUtil
import kotlin.math.min
import kotlin.random.Random

@Composable
fun LifetimePrayerJarCard(
    totalLogged: Int,
    onTimeLogged: Int,
    baselineCount: Int,
    onUpdateBaseline: (Int) -> Unit
) {
    val palette = LocalRosePalette.current
    val haptic = LocalHapticFeedback.current
    var showEdit by remember { mutableStateOf(false) }
    var baseInput by remember(baselineCount) { mutableStateOf(baselineCount.toString()) }

    val lifetimeTotal = baselineCount + totalLogged
    val fullJars = lifetimeTotal / 100
    val currentJarBeads = lifetimeTotal % 100

    GlisseCard(isChrome = true, paddingDp = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Animated glass jar filled with prayer beads
            Box(
                modifier = Modifier
                    .size(width = 88.dp, height = 108.dp)
                    .clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val jarLeft = w * 0.14f
                    val jarRight = w * 0.86f
                    val jarTop = h * 0.22f
                    val jarBottom = h * 0.94f
                    val jarW = jarRight - jarLeft
                    val jarH = jarBottom - jarTop

                    // Jar lid
                    drawRoundRect(
                        color = Color(0xFFD97706),
                        topLeft = Offset(w * 0.28f, h * 0.08f),
                        size = Size(w * 0.44f, h * 0.11f),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    // Soft glow inside jar
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.05f), palette.accent.copy(alpha = 0.16f))
                        ),
                        topLeft = Offset(jarLeft, jarTop),
                        size = Size(jarW, jarH),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                    )

                    // Draw beads inside (up to 60 visible dots representing 0..100 fill)
                    val visibleCount = ((currentJarBeads / 100f) * 52f).toInt().coerceIn(if (currentJarBeads > 0) 2 else 0, 52)
                    val cols = 6
                    val beadR = (jarW / (cols * 2.4f))
                    val rng = Random(42)
                    for (i in 0 until visibleCount) {
                        val row = i / cols
                        val col = i % cols
                        val cx = jarLeft + beadR * 1.4f + col * (jarW - beadR * 2.8f) / (cols - 1) + (rng.nextFloat() - 0.5f) * 3f
                        val cy = jarBottom - beadR * 1.4f - row * (beadR * 1.9f)
                        if (cy > jarTop + beadR * 1.2f) {
                            val beadColor = when (i % 3) {
                                0 -> Color(0xFFFBBF24) // Golden on-time bead
                                1 -> Color(0xFFF472B6) // Rose bead
                                else -> Color(0xFF34D399) // Emerald bead
                            }
                            drawCircle(color = beadColor.copy(alpha = 0.92f), radius = beadR, center = Offset(cx, cy))
                            drawCircle(
                                color = Color.White.copy(alpha = 0.45f),
                                radius = beadR * 0.35f,
                                center = Offset(cx - beadR * 0.28f, cy - beadR * 0.28f)
                            )
                        }
                    }

                    // Glass rim outline
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.55f),
                        topLeft = Offset(jarLeft, jarTop),
                        size = Size(jarW, jarH),
                        cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    // Specular left highlight stripe
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.28f),
                        topLeft = Offset(jarLeft + 6.dp.toPx(), jarTop + 10.dp.toPx()),
                        size = Size(4.dp.toPx(), jarH * 0.58f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("کوزهٔ نمازهای عمر 🏺", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.text)
                    IconButton(onClick = { showEdit = true }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "ویرایش پایه", tint = palette.accent, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    "${PersianDateUtil.toFaDigits(lifetimeTotal)} نماز ثبت‌شده",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFFFBBF24)
                )
                Text(
                    "کوزهٔ فعلی: ${PersianDateUtil.toFaDigits(currentJarBeads)} / ۱۰۰  •  مُهر شده: ${PersianDateUtil.toFaDigits(fullJars)} کوزه",
                    fontSize = 11.sp,
                    color = palette.text.copy(alpha = 0.85f)
                )
                Text(
                    "ثبت‌شده در اپ: ${PersianDateUtil.toFaDigits(totalLogged)} (اول‌وقت: ${PersianDateUtil.toFaDigits(onTimeLogged)})",
                    fontSize = 10.sp,
                    color = palette.muted
                )
                LinearProgressIndicator(
                    progress = { (currentJarBeads / 100f).coerceIn(0f, 1f) },
                    color = Color(0xFFFBBF24),
                    trackColor = palette.border,
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }

    if (showEdit) {
        AlertDialog(
            onDismissRequest = { showEdit = false },
            containerColor = if (palette.isDark) Color(0xFF141824) else Color(0xFFF9FAFD),
            title = { Text("تخمین نمازهای قبل از نصب اپ", fontWeight = FontWeight.Bold, color = palette.text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "اگر می‌خواهید نمازهایی که تا امروز قبل از نصب اپ خوانده‌اید هم توی کوزه جمع شوند، عدد تقریبی‌اش را وارد کنید (مثلاً ۳۶۵ × ۵ × سال‌ها).",
                        fontSize = 12.sp,
                        color = palette.muted
                    )
                    OutlinedTextField(
                        value = baseInput,
                        onValueChange = { baseInput = it.filter { ch -> ch.isDigit() } },
                        label = { Text("تعداد تقریبی قبلی") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateBaseline(baseInput.toIntOrNull() ?: 0)
                        showEdit = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) { Text("ذخیره", color = Color(0xFF111318), fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { showEdit = false }) { Text("لغو") } }
        )
    }
}

@Composable
fun QadaEmptyingVesselCard(
    remainingTotal: Int,
    initialTotal: Int,
    onUpdateInitial: (Int) -> Unit
) {
    val palette = LocalRosePalette.current
    var showEdit by remember { mutableStateOf(false) }
    val effectiveInitial = maxOf(initialTotal, remainingTotal, 1)
    var initInput by remember(effectiveInitial) { mutableStateOf(effectiveInitial.toString()) }
    val cleared = (effectiveInitial - remainingTotal).coerceAtLeast(0)
    val fillFraction = if (remainingTotal <= 0) 0f else (remainingTotal.toFloat() / effectiveInitial.toFloat()).coerceIn(0.04f, 1f)
    val clearedPct = if (initialTotal <= 0 && remainingTotal == 0) 100 else ((cleared.toFloat() / effectiveInitial.toFloat()) * 100f).toInt().coerceIn(0, 100)

    GlisseCard(paddingDp = 14.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(width = 76.dp, height = 98.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val left = w * 0.14f
                    val right = w * 0.86f
                    val top = h * 0.14f
                    val bottom = h * 0.92f
                    val vW = right - left
                    val vH = bottom - top

                    // Liquid fill draining downward as Qada is repaid
                    val liquidH = vH * fillFraction
                    if (liquidH > 1f) {
                        val liquidTop = bottom - liquidH
                        val path = Path().apply {
                            moveTo(left + 4f, liquidTop)
                            lineTo(right - 4f, liquidTop)
                            lineTo(right - 4f, bottom - 10f)
                            lineTo(left + 4f, bottom - 10f)
                            close()
                        }
                        drawPath(
                            path = path,
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF38BDF8).copy(alpha = 0.8f), Color(0xFF6366F1).copy(alpha = 0.9f))
                            )
                        )
                    }

                    // Glass vessel outline
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.6f),
                        topLeft = Offset(left, top),
                        size = Size(vW, vH),
                        cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                        style = Stroke(width = 2.dp.toPx())
                    )
                    // Level lines
                    for (step in listOf(0.25f, 0.5f, 0.75f)) {
                        val ly = top + vH * step
                        drawLine(
                            color = Color.White.copy(alpha = 0.25f),
                            start = Offset(left + 6f, ly),
                            end = Offset(left + vW * 0.28f, ly),
                            strokeWidth = 1.5.dp.toPx()
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("ظرف خالی‌کردنی قضاها 💧", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, color = palette.text)
                    IconButton(onClick = { showEdit = true }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.Edit, contentDescription = "تنظیم هدف", tint = palette.sky, modifier = Modifier.size(16.dp))
                    }
                }
                Text(
                    if (remainingTotal == 0) "آفرین! ظرف کاملاً خالی شد 🎉"
                    else "${PersianDateUtil.toFaDigits(remainingTotal)} نماز باقی‌مانده",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (remainingTotal == 0) palette.green else palette.sky
                )
                Text(
                    "تصفیه‌شده: ${PersianDateUtil.toFaDigits(cleared)} از ${PersianDateUtil.toFaDigits(effectiveInitial)} (${PersianDateUtil.toFaDigits(clearedPct)}٪)",
                    fontSize = 11.sp,
                    color = palette.text.copy(alpha = 0.85f)
                )
                if (remainingTotal > 0) {
                    val estDays = min(remainingTotal, 36500)
                    Text(
                        "با روزی ۱ نماز قضا: حدود ${PersianDateUtil.toFaDigits(estDays)} روز دیگه صاف می‌شه",
                        fontSize = 10.sp,
                        color = palette.muted
                    )
                }
                LinearProgressIndicator(
                    progress = { (clearedPct / 100f).coerceIn(0f, 1f) },
                    color = palette.green,
                    trackColor = palette.border,
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(4.dp))
                )
            }
        }
    }

    if (showEdit) {
        AlertDialog(
            onDismissRequest = { showEdit = false },
            containerColor = if (palette.isDark) Color(0xFF141824) else Color(0xFFF9FAFD),
            title = { Text("ظرفیت کل ظرف قضا", fontWeight = FontWeight.Bold, color = palette.text) },
            text = {
                OutlinedTextField(
                    value = initInput,
                    onValueChange = { initInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("مجموع کل اولیه برای خالی کردن") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateInitial(initInput.toIntOrNull() ?: remainingTotal)
                    showEdit = false
                }) { Text("ذخیره") }
            },
            dismissButton = { TextButton(onClick = { showEdit = false }) { Text("لغو") } }
        )
    }
}
