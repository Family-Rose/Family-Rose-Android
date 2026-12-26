package ir.familyrose.app.ui

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.familyrose.app.FamilyRoseApp
import ir.familyrose.app.service.AdhanAudioPlayer
import ir.familyrose.app.service.AdhanPlaybackService
import ir.familyrose.app.service.CalendarStatusService
import ir.familyrose.app.util.AdhanTrack
import ir.familyrose.app.util.AudioCatalog
import ir.familyrose.app.util.DailyPrayerTimes
import ir.familyrose.app.util.PersianDateUtil
import ir.familyrose.app.util.PrayerSlot
import ir.familyrose.app.util.PrayerTimeCalculator
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import kotlin.math.*

class AdhanActivity : ComponentActivity(), SensorEventListener {
    private var sensorManager: SensorManager? = null
    private var azimuthDeg by mutableFloatStateOf(0f)
    private var hasCompass by mutableStateOf(false)
    private val accel = FloatArray(3)
    private val mag = FloatArray(3)
    private var hasAccel = false
    private var hasMag = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val slotKey = intent?.getStringExtra("prayer_slot") ?: PrayerSlot.DHUHR.key
        val slot = PrayerSlot.entries.firstOrNull { it.key == slotKey } ?: PrayerSlot.DHUHR
        val isPreview = intent?.getBooleanExtra("is_preview", false) ?: false

        val app = applicationContext as FamilyRoseApp
        val session = app.sessionPrefs.current()

        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager

        if (isPreview) {
            AdhanAudioPlayer.playTrack(this, session.trackIdFor(slot), session.adhanRingtoneUri)
        }

        setContent {
            val liveSession by app.sessionPrefs.sessionFlow.collectAsState()
            ProvideRoseTheme(liveSession) {
                MaterialTheme(typography = FamilyRoseTypography) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                        AdhanScreen(
                            app = app,
                            slot = slot,
                            azimuthDeg = azimuthDeg,
                            hasCompass = hasCompass,
                            onClose = { finish() }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val sm = sensorManager ?: return
        val rot = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rot != null) {
            hasCompass = true
            sm.registerListener(this, rot, SensorManager.SENSOR_DELAY_UI)
        } else {
            val a = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val m = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            if (a != null && m != null) {
                hasCompass = true
                sm.registerListener(this, a, SensorManager.SENSOR_DELAY_UI)
                sm.registerListener(this, m, SensorManager.SENSOR_DELAY_UI)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                val rMat = FloatArray(9)
                val orient = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(rMat, event.values)
                SensorManager.getOrientation(rMat, orient)
                azimuthDeg = ((Math.toDegrees(orient[0].toDouble()).toFloat()) + 360f) % 360f
            }
            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(event.values, 0, accel, 0, 3)
                hasAccel = true
                updateFromAccelMag()
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(event.values, 0, mag, 0, 3)
                hasMag = true
                updateFromAccelMag()
            }
        }
    }

    private fun updateFromAccelMag() {
        if (!hasAccel || !hasMag) return
        val rMat = FloatArray(9)
        val orient = FloatArray(3)
        if (SensorManager.getRotationMatrix(rMat, null, accel, mag)) {
            SensorManager.getOrientation(rMat, orient)
            azimuthDeg = ((Math.toDegrees(orient[0].toDouble()).toFloat()) + 360f) % 360f
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

@Composable
private fun AdhanScreen(
    app: FamilyRoseApp,
    slot: PrayerSlot,
    azimuthDeg: Float,
    hasCompass: Boolean,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val session by app.sessionPrefs.sessionFlow.collectAsState()
    val isPlaying by AdhanAudioPlayer.isPlaying.collectAsState()
    val todayLocal = remember { PersianDateUtil.todayLocal() }
    val todayIso = remember { PersianDateUtil.todayIso() }
    val triple = remember(todayLocal, session.hijriOffsetDays) {
        PersianDateUtil.tripleFor(todayLocal, session.hijriOffsetDays)
    }
    val prayerTimes = remember(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes) {
        PrayerTimeCalculator.calculate(todayLocal, session.cityLat, session.cityLon, session.adhanTimeOffsetMinutes)
    }
    val qiblaBearing = remember(session.cityLat, session.cityLon) {
        calculateQiblaBearing(session.cityLat, session.cityLon)
    }

    val (gradTop, gradMid, gradBottom, slotAccent) = when (slot) {
        PrayerSlot.FAJR -> listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF4C1D4B), Color(0xFF38BDF8))
        PrayerSlot.DHUHR -> listOf(Color(0xFF0C1F33), Color(0xFF134E4A), Color(0xFF3F2E14), Color(0xFFFBBF24))
        PrayerSlot.ASR -> listOf(Color(0xFF1A1625), Color(0xFF4A2511), Color(0xFF2D1E2F), Color(0xFFFB923C))
        PrayerSlot.MAGHRIB -> listOf(Color(0xFF170D24), Color(0xFF581C3E), Color(0xFF7C2D12), Color(0xFFF472B6))
        PrayerSlot.ISHA -> listOf(Color(0xFF070B18), Color(0xFF172554), Color(0xFF311042), Color(0xFFA78BFA))
    }

    val nowTime = LocalTime.now(PersianDateUtil.tehranZone)
    val milestoneText = when (slot) {
        PrayerSlot.FAJR -> {
            val mins = ChronoUnit.MINUTES.between(nowTime, prayerTimes.sunrise).coerceAtLeast(0)
            "تا طلوع آفتاب: ${PersianDateUtil.toFaDigits(mins.toInt())} دقیقه (${DailyPrayerTimes.formatFa(prayerTimes.sunrise)})"
        }
        PrayerSlot.DHUHR, PrayerSlot.ASR -> {
            val mins = ChronoUnit.MINUTES.between(nowTime, prayerTimes.maghrib).coerceAtLeast(0)
            "تا غروب و مغرب: ${PersianDateUtil.toFaDigits(mins.toInt())} دقیقه"
        }
        PrayerSlot.MAGHRIB, PrayerSlot.ISHA -> {
            "فضیلت اول وقت • شهر ${session.cityNameFa}"
        }
    }

    val duaText = when (slot) {
        PrayerSlot.FAJR -> "اللّهُمَّ بارِکْ لَنا فی یَوْمِنا هٰذا — خدایا در امروزمان برکت و نور قرار ده."
        PrayerSlot.DHUHR -> "سُبْحانَ اللهِ وَ الْحَمْدُ لِلّهِ — لحظه‌ای توقف میان کارهای روز برای آرامش دل."
        PrayerSlot.ASR -> "أَسْتَغْفِرُ اللهَ رَبّی وَ أَتوبُ إِلَیْهِ — حفظ آرامش و استقامت در نیمهٔ دوم روز."
        PrayerSlot.MAGHRIB -> "الْحَمْدُ لِلّهِ الَّذی أَدَّیْتُ فَرایِضَهُ — شکرگزاری پایان روز در پناه پروردگار."
        PrayerSlot.ISHA -> "بِسْمِکَ اللّهُمَّ أَموتُ وَ أَحْیا — شب را با یاد خدا و دلی آسوده به پایان ببر."
    }

    val trackTitle = AdhanTrack.byId(session.trackIdFor(slot)).titleFa
    val relativeQibla = (qiblaBearing - azimuthDeg + 360f) % 360f
    val animatedNeedle by animateFloatAsState(
        targetValue = relativeQibla,
        animationSpec = tween(250),
        label = "qibla_needle"
    )

    val inf = rememberInfiniteTransition(label = "wave")
    val wavePhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "wave_phase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(gradTop, gradMid, gradBottom)))
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("${triple.jalali.weekdayName} ${triple.jalali.formattedFull()}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.85f))
                    Text(triple.hijri.formattedFull(), fontSize = 11.sp, color = slotAccent)
                }
                IconButton(
                    onClick = {
                        AdhanPlaybackService.stop(context)
                        onClose()
                    },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "بستن", tint = Color.White)
                }
            }

            // Hero Prayer Title + Time
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(1.dp, specularRimBrush(true, 0.85f), RoundedCornerShape(26.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("حَیَّ عَلَی الصَّلاه", fontSize = 14.sp, color = slotAccent, fontWeight = FontWeight.Bold)
                Text(
                    "وقت نماز ${slot.labelFa}",
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
                Text(
                    "${DailyPrayerTimes.formatFa(prayerTimes.timeFor(slot))} • به افق ${session.cityNameFa}",
                    fontSize = 13.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Text(milestoneText, fontSize = 11.sp, color = Color.White.copy(alpha = 0.72f))

                Spacer(Modifier.height(6.dp))

                // Animated Waveform Visualizer
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                ) {
                    val bars = 26
                    val barW = size.width / (bars * 1.8f)
                    val gap = (size.width - bars * barW) / (bars + 1)
                    for (i in 0 until bars) {
                        val amp = if (isPlaying) {
                            (0.28f + 0.65f * abs(sin(wavePhase + i * 0.45f))).coerceIn(0.15f, 1f)
                        } else {
                            0.18f
                        }
                        val barH = size.height * amp
                        val x = gap + i * (barW + gap)
                        drawLine(
                            color = slotAccent.copy(alpha = if (isPlaying) 0.9f else 0.4f),
                            start = Offset(x + barW / 2f, (size.height - barH) / 2f),
                            end = Offset(x + barW / 2f, (size.height + barH) / 2f),
                            strokeWidth = barW,
                            cap = androidx.compose.ui.graphics.StrokeCap.Round
                        )
                    }
                }

                Text(trackTitle, fontSize = 11.sp, color = Color.White.copy(alpha = 0.75f))

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                    Button(
                        onClick = {
                            if (isPlaying) AdhanAudioPlayer.stop()
                            else AdhanAudioPlayer.playTrack(context, session.trackIdFor(slot), session.adhanRingtoneUri)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = slotAccent)
                    ) {
                        Icon(if (isPlaying) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, contentDescription = null, tint = Color(0xFF0F172A))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isPlaying) "توقف اذان" else "پخش دوباره", color = Color(0xFF0F172A), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { AdhanAudioPlayer.playRaw(context, AudioCatalog.duaAfterAdhanRes) }
                    ) {
                        Text("دعای بعد از اذان", color = Color.White, fontSize = 12.sp)
                    }
                }
            }

            // Qibla Compass Card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(1.dp, specularRimBrush(true, 0.7f), RoundedCornerShape(22.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.3f))
                        .border(1.5.dp, slotAccent.copy(alpha = 0.6f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Navigation,
                        contentDescription = "جهت قبله",
                        tint = slotAccent,
                        modifier = Modifier
                            .size(36.dp)
                            .rotate(if (hasCompass) animatedNeedle else qiblaBearing)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("قبله‌نمای لحظه‌ای (${session.cityNameFa})", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                    Text(
                        "زاویه قبله: ${PersianDateUtil.toFaDigits(qiblaBearing.roundToInt())}° از شمال",
                        fontSize = 11.sp,
                        color = slotAccent
                    )
                    Text(
                        if (hasCompass) "فلش با چرخش گوشی جهت کعبه را نشان می‌دهد" else "سنسور قطب‌نما در دستگاه یافت نشد (زاویه ثابت)",
                        fontSize = 10.sp,
                        color = Color.White.copy(alpha = 0.7f)
                    )
                }
            }

            // Dua / Dhikr Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                    .padding(14.dp)
            ) {
                Text(
                    duaText,
                    fontSize = 12.sp,
                    color = Color.White.copy(alpha = 0.92f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Primary Prayer Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        AdhanPlaybackService.stop(context)
                        scope.launch {
                            app.repository.setPrayerStatus(todayIso, slot, "on_time")
                            onClose()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4ADE80)),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = Color(0xFF052E16))
                    Spacer(Modifier.width(6.dp))
                    Text("خواندم و ثبت اول‌وقت کن", color = Color(0xFF052E16), fontWeight = FontWeight.ExtraBold)
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            AdhanPlaybackService.stop(context)
                            onClose()
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("الان می‌ایستم", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            AdhanPlaybackService.stop(context)
                            CalendarStatusService.scheduleSnoozeAdhan(context, slot, 15)
                            onClose()
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("۱۵ دقیقه بعد", color = slotAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

private fun calculateQiblaBearing(latDeg: Double, lonDeg: Double): Float {
    val lat1 = Math.toRadians(latDeg)
    val lon1 = Math.toRadians(lonDeg)
    val lat2 = Math.toRadians(21.422487) // Kaaba latitude
    val lon2 = Math.toRadians(39.826206) // Kaaba longitude
    val dLon = lon2 - lon1
    val y = sin(dLon) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
    val bearing = (Math.toDegrees(atan2(y, x)) + 360.0) % 360.0
    return bearing.toFloat()
}
