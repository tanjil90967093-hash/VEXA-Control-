package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.example.data.VexaSettings
import kotlin.math.sqrt

class ScreenWakeSensorManager(
    private val context: Context,
    private val powerManager: PowerManager,
    private val settingsProvider: () -> VexaSettings
) {
    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private var screenReceiverRegistered = false
    private var sensorListenersRegistered = false
    private var proximityNearTimestampMs = 0L
    private var lastShakeSpikeTimestampMs = 0L
    private var lastWakeTriggerTimestampMs = 0L

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> updateSensors(screenIsOff = true)
                Intent.ACTION_SCREEN_ON -> updateSensors(screenIsOff = false)
            }
        }
    }

    private val wakeSensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            event ?: return
            if (powerManager.isInteractive) return
            val now = System.currentTimeMillis()
            if (now - lastWakeTriggerTimestampMs < 2_000L) return

            when (event.sensor.type) {
                Sensor.TYPE_PROXIMITY -> {
                    val maxRange = event.sensor.maximumRange
                    val isNear = event.values[0] < maxRange.coerceAtMost(4f)
                    if (isNear) {
                        proximityNearTimestampMs = now
                    } else if (proximityNearTimestampMs > 0L && (now - proximityNearTimestampMs) in 60L..1_100L) {
                        proximityNearTimestampMs = 0L
                        triggerHardwareWakeScreen()
                    } else {
                        proximityNearTimestampMs = 0L
                    }
                }
                Sensor.TYPE_ACCELEROMETER -> {
                    val ax = event.values[0]
                    val ay = event.values[1]
                    val az = event.values[2]
                    val magnitude = sqrt(ax * ax + ay * ay + az * az)
                    if (magnitude > 18.5f) {
                        if (lastShakeSpikeTimestampMs > 0L && (now - lastShakeSpikeTimestampMs) in 120L..900L) {
                            lastShakeSpikeTimestampMs = 0L
                            triggerHardwareWakeScreen()
                        } else {
                            lastShakeSpikeTimestampMs = now
                        }
                    }
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun register() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            context,
            screenStateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenReceiverRegistered = true
        if (!powerManager.isInteractive) {
            updateSensors(screenIsOff = true)
        }
    }

    fun refreshForSettings() {
        updateSensors(screenIsOff = !powerManager.isInteractive)
    }

    fun unregister() {
        updateSensors(screenIsOff = false)
        if (!screenReceiverRegistered) return
        runCatching { context.unregisterReceiver(screenStateReceiver) }
        screenReceiverRegistered = false
    }

    private fun updateSensors(screenIsOff: Boolean) {
        val sm = sensorManager ?: return
        if (sensorListenersRegistered) {
            sm.unregisterListener(wakeSensorListener)
            sensorListenersRegistered = false
        }
        if (!screenIsOff) return

        val settings = settingsProvider()
        if (!settings.waveToWakeEnabled && !settings.liftShakeToWakeEnabled) return

        if (settings.waveToWakeEnabled) {
            sm.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let { sensor ->
                sm.registerListener(wakeSensorListener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                sensorListenersRegistered = true
            }
        }
        if (settings.liftShakeToWakeEnabled) {
            sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sensor ->
                sm.registerListener(wakeSensorListener, sensor, SensorManager.SENSOR_DELAY_UI)
                sensorListenersRegistered = true
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerHardwareWakeScreen() {
        lastWakeTriggerTimestampMs = System.currentTimeMillis()
        runCatching {
            val wakeLock = powerManager.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "com.tanjil.developer:SensorWakeScreen"
            )
            wakeLock.acquire(3_500L)
        }
    }
}
