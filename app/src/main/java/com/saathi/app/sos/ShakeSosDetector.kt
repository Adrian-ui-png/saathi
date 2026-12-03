package com.saathi.app.sos

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.math.sqrt

/**
 * Pure-Kotlin state machine for deliberate multi-peak emergency shake detection.
 * Ignores normal gravity (~1g), gentle walking (~1.2–1.6g), and single accidental bumps.
 */
class ShakeDetectorState(
    private val gForceThreshold: Float = 2.6f,
    private val minPeakIntervalMs: Long = 130L,
    private val windowMs: Long = 1_100L,
    private val requiredPeaks: Int = 3,
    private val cooldownMs: Long = 4_000L
) {
    private val peakTimestamps = ArrayDeque<Long>()
    private var lastPeakMs = 0L
    private var lastTriggeredMs = Long.MIN_VALUE

    fun onAccelerationSample(x: Float, y: Float, z: Float, timestampMs: Long): Boolean {
        if (lastTriggeredMs != Long.MIN_VALUE && (timestampMs - lastTriggeredMs) < cooldownMs) {
            return false
        }
        val gForce = sqrt((x * x + y * y + z * z).toDouble()).toFloat() / SensorManager.GRAVITY_EARTH
        if (gForce < gForceThreshold) return false

        if (lastPeakMs > 0L && (timestampMs - lastPeakMs) < minPeakIntervalMs) {
            return false
        }
        lastPeakMs = timestampMs
        peakTimestamps.addLast(timestampMs)

        while (peakTimestamps.isNotEmpty() && (timestampMs - peakTimestamps.first()) > windowMs) {
            peakTimestamps.removeFirst()
        }

        if (peakTimestamps.size >= requiredPeaks) {
            peakTimestamps.clear()
            lastTriggeredMs = timestampMs
            return true
        }
        return false
    }

    fun reset() {
        peakTimestamps.clear()
        lastPeakMs = 0L
    }
}

fun triggerShakeSosVibration(context: Context) {
    runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(200L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createOneShot(200L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(200L)
            }
        }
    }
}

@Composable
fun ShakeSosSensorMonitor(
    enabled: Boolean,
    onShakeDetected: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnShake by rememberUpdatedState(onShakeDetected)
    val detector = remember { ShakeDetectorState() }

    DisposableEffect(enabled, lifecycleOwner, context) {
        if (!enabled) {
            detector.reset()
            return@DisposableEffect onDispose {}
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensorManager == null || accelerometer == null) {
            return@DisposableEffect onDispose {}
        }

        var isRegistered = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val e = event ?: return
                if (e.values.size < 3) return
                val nowMs = System.currentTimeMillis()
                if (detector.onAccelerationSample(e.values[0], e.values[1], e.values[2], nowMs)) {
                    triggerShakeSosVibration(context)
                    currentOnShake()
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!isRegistered) {
                detector.reset()
                isRegistered = sensorManager.registerListener(
                    listener,
                    accelerometer,
                    SensorManager.SENSOR_DELAY_GAME
                )
            }
        }

        fun unregister() {
            if (isRegistered) {
                sensorManager.unregisterListener(listener)
                isRegistered = false
            }
            detector.reset()
        }

        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            unregister()
        }
    }
}
