package ir.familyrose.app.studio.engine

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager

/**
 * Lightweight, low-pass filtered tilt sensor hub for 3D parallax live wallpapers.
 * Always call [stop] when the wallpaper surface is hidden or screen turns off.
 */
class ParallaxSensorHub(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val rotMat = FloatArray(9)
    private val orient = FloatArray(3)
    private var active = false

    @Volatile var tiltX: Float = 0f
        private set
    @Volatile var tiltY: Float = 0f
        private set

    fun start() {
        if (active) return
        val sm = sensorManager ?: return
        val sensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
            ?: sm.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            ?: return
        active = true
        runCatching {
            sm.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stop() {
        if (!active) return
        active = false
        runCatching { sensorManager?.unregisterListener(this) }
    }

    override fun onSensorChanged(event: SensorEvent) {
        val rawX: Float
        val rawY: Float
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotMat, event.values)
                SensorManager.getOrientation(rotMat, orient)
                rawX = (orient[2] * 1.4f).coerceIn(-1f, 1f) // roll
                rawY = ((orient[1] + 0.55f) * 1.2f).coerceIn(-1f, 1f) // pitch centered around natural hold angle
            }
            else -> {
                rawX = (-event.values[0] / 6.5f).coerceIn(-1f, 1f)
                rawY = ((event.values[1] - 4.5f) / 6.5f).coerceIn(-1f, 1f)
            }
        }
        val alpha = 0.14f
        tiltX += (rawX - tiltX) * alpha
        tiltY += (rawY - tiltY) * alpha
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}
