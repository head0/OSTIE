package ostie.app

import android.app.Activity
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlin.math.roundToInt

/**
 * Where the top of the screen points, in degrees from magnetic north (F-04). `onHeading` gets
 * `null` when the compass stops, and nothing at all on a phone without one.
 */
class Compass(
    private val activity: Activity,
    private val onHeading: (Int?) -> Unit,
) : SensorEventListener {
    private val sensors by lazy { activity.getSystemService(SensorManager::class.java) }
    private val matrix = FloatArray(9)
    private val onScreen = FloatArray(9)
    private val angles = FloatArray(3)

    /** Starts or stops listening: the sensor costs battery, so it runs only while it is shown. */
    fun run(on: Boolean) {
        sensors.unregisterListener(this)
        if (!on) {
            onHeading(null)
            return
        }
        sensors.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)?.let {
            sensors.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
    }

    // shortcut: right when the phone is held roughly flat, like a hand compass; upgrade if it
    // must also work held upright.
    override fun onSensorChanged(event: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(matrix, event.values)
        // The sensor knows the phone, not the screen: turn its axes with the display (landscape).
        val (x, y) =
            when (activity.display?.rotation) {
                Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
                Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
                Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
                else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
            }
        SensorManager.remapCoordinateSystem(matrix, x, y, onScreen)
        SensorManager.getOrientation(onScreen, angles)
        onHeading(Math.toDegrees(angles[0].toDouble()).roundToInt())
    }

    override fun onAccuracyChanged(
        sensor: Sensor?,
        accuracy: Int,
    ) = Unit
}
