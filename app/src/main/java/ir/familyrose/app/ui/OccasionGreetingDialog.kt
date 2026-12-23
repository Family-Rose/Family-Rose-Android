package ir.familyrose.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.familyrose.app.R
import ir.familyrose.app.data.local.PersonalEventEntity
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.TripleDateInfo

data class GreetingCardData(
    val title: String,
    val subtitle: String,
    val message: String,
    val accentHex: String,
    @DrawableRes val bgRes: Int
)

fun resolveTodayGreeting(triple: TripleDateInfo, personalEvents: List<PersonalEventEntity>): GreetingCardData? {
    val personal = CalendarStatusService.matchingPersonalEvents(triple, personalEvents)
        .firstOrNull { it.category in listOf("birthday", "marriage", "acquaintance", "custom") }
    if (personal != null) {
        val catLabel = when (personal.category) {
            "birthday" -> "تولدت مبارک! 🎂"
            "marriage" -> "سالگرد ازدواجتان مبارک! 💍"
            "acquaintance" -> "سالگرد آشنایی‌تان مبارک! 🌹"
            else -> personal.title
        }
        return GreetingCardData(
            title = catLabel,
            subtitle = personal.title,
            message = "یک سال تازه پر از سلامتی، لبخند، برکت و خاطره‌های شیرین در کنار هم براتون آرزو می‌کنیم ✨",
            accentHex = personal.colorHex,
            bgRes = R.drawable.occasion_birthday
        )
    }

    val official = PersianDateUtil.occasionsFor(triple)
    val festive = official.firstOrNull {
        it.title.contains("یلدا") || it.title.contains("نوروز") ||
            it.title.contains("عید") || it.title.contains("ولادت") ||
            it.title.contains("مبعث") || it.title.contains("سال نو")
    } ?: return null

    return when {
        festive.title.contains("یلدا") -> GreetingCardData(
            title = "شب یلداتون مبارک! 🍉",
            subtitle = "بلندترین شب سال در کنار خانواده",
            message = "دلتون مثل دونهٔ انار گرم و روشن، خنده‌هاتون به بلندی شب یلدا و عمرتون پر از برکت و آرامش باد.",
            accentHex = "#FB7185",
            bgRes = R.drawable.occasion_yalda
        )
        festive.title.contains("نوروز") || festive.title.contains("سال نو") -> GreetingCardData(
            title = festive.title + " مبارک! 🌸",
            subtitle = "آغاز فصلی تازه از امید و برکت",
            message = "بهاری‌ترین حال و دلِ آرام را برای شما و خانوادهٔ عزیزتان آرزو می‌کنیم. سالی سرشار از رشد و خیر پیش رو داشته باشید.",
            accentHex = "#34D399",
            bgRes = R.drawable.occasion_nowruz
        )
        else -> GreetingCardData(
            title = festive.title + " مبارک! 🌙",
            subtitle = "${triple.hijri.formattedFull()} • ${triple.jalali.formattedShort()}",
            message = "این روز فرخنده سرشار از نور، دعاهای مستجاب، شادی و آرامش برای خانه و خانوادهٔ شما باد.",
            accentHex = "#FBBF24",
            bgRes = R.drawable.occasion_eid
        )
    }
}

fun previewGreeting(kind: String): GreetingCardData = when (kind) {
    "yalda" -> GreetingCardData(
        title = "شب یلداتون مبارک! 🍉",
        subtitle = "پیش‌نمایش کارت تبریک یلدا",
        message = "دلتون مثل دونهٔ انار گرم و روشن، خنده‌هاتون به بلندی شب یلدا و عمرتون پر از برکت و آرامش باد.",
        accentHex = "#FB7185",
        bgRes = R.drawable.occasion_yalda
    )
    "nowruz" -> GreetingCardData(
        title = "نوروزتان پیروز! 🌸",
        subtitle = "پیش‌نمایش کارت تبریک نوروز",
        message = "بهاری‌ترین حال و دلِ آرام را برای شما و خانوادهٔ عزیزتان آرزو می‌کنیم.",
        accentHex = "#34D399",
        bgRes = R.drawable.occasion_nowruz
    )
    else -> GreetingCardData(
        title = "عیدتون مبارک! 🌙",
        subtitle = "پیش‌نمایش کارت تبریک اعیاد",
        message = "این روز فرخنده سرشار از نور، دعاهای مستجاب، شادی و آرامش برای خانهٔ شما باد.",
        accentHex = "#FBBF24",
        bgRes = R.drawable.occasion_eid
    )
}

@Composable
fun OccasionGreetingDialog(
    data: GreetingCardData,
    onDismiss: () -> Unit
) {
    val accent = parseHexColor(data.accentHex)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .aspectRatio(0.75f)
                .clip(RoundedCornerShape(30.dp))
                .border(1.5.dp, specularRimBrush(true, 0.9f), RoundedCornerShape(30.dp))
        ) {
            Image(
                painter = painterResource(data.bgRes),
                contentDescription = data.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Soft readability scrim so Persian text pops cleanly on bright or dark artwork
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.56f),
                                Color.Black.copy(alpha = 0.72f)
                            )
                        )
                    )
            )

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(14.dp)
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.35f))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = Color.White)
            }

            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.24f))
                        .border(1.dp, accent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent, modifier = Modifier.size(28.dp))
                }
                Text(
                    data.title,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    data.subtitle,
                    fontSize = 12.sp,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.Black.copy(alpha = 0.28f))
                        .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(18.dp))
                        .padding(14.dp)
                ) {
                    Text(
                        data.message,
                        fontSize = 13.sp,
                        lineHeight = 22.sp,
                        color = Color.White.copy(alpha = 0.95f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = accent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 20.dp)
                    .fillMaxWidth()
                    .height(46.dp)
            ) {
                Text("ممنون، روز قشنگی باشه!", color = Color(0xFF0F172A), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
            }
        }
    }
}
