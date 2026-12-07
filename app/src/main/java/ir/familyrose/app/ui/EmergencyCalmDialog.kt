package ir.familyrose.app.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun EmergencyCalmDialog(onDismiss: () -> Unit) {
    val palette = LocalRosePalette.current
    val inf = rememberInfiniteTransition(label = "breath")
    val scale by inf.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breath_scale"
    )
    val isInhale = scale > 0.92f

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1B24),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = Color(0xFF34D399))
                Text("توقف لحظه‌ای و حفظ زنجیره", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 15.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    "چند ثانیه مکث کن؛ این موج فقط چند لحظه است و عبور می‌کند.",
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .size(132.dp)
                        .scale(scale)
                        .clip(CircleShape)
                        .background(Color(0xFF10B981).copy(alpha = 0.22f))
                        .border(2.dp, Color(0xFF34D399), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        if (isInhale) "دم عمیق..." else "بازدم آرام...",
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 13.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .padding(12.dp)
                ) {
                    Text(
                        "أَعوذُ بِاللهِ مِنَ الشَّیْطانِ الرَّجیم\nخدایا برای رضای تو و آرامش دلم از این لحظه عبور می‌کنم.",
                        fontSize = 12.sp,
                        color = Color(0xFFA7F3D0),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF34D399))
            ) {
                Text("آرام شدم و ادامه می‌دهم", color = Color(0xFF064E3B), fontWeight = FontWeight.Bold)
            }
        }
    )
}
