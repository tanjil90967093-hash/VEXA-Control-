package com.example.volume

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

data class VolumeState(
    val current: Int = 0,
    val max: Int = 15,
    val min: Int = 0,
    val isVolumeFixed: Boolean = false,
    val isMuted: Boolean = false
) {
    val percentage: Int
        get() = if (max > min) (((current - min).toFloat() / (max - min)) * 100f).toInt().coerceIn(0, 100) else 0
}

class VolumeController(private val context: Context) {

    private val audioManager: AudioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    fun getVolumeState(): VolumeState {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            audioManager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
        } else {
            0
        }
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val isFixed = audioManager.isVolumeFixed
        val isMuted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC) || current == min
        return VolumeState(
            current = current,
            max = max,
            min = min,
            isVolumeFixed = isFixed,
            isMuted = isMuted
        )
    }

    fun volumeUp(showSystemUi: Boolean, vibrate: Boolean): VolumeState {
        val flags = if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, flags)
        if (vibrate) triggerTactileClick()
        return getVolumeState()
    }

    fun volumeDown(showSystemUi: Boolean, vibrate: Boolean): VolumeState {
        val flags = if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, flags)
        if (vibrate) triggerTactileClick()
        return getVolumeState()
    }

    fun toggleMute(showSystemUi: Boolean, vibrate: Boolean): VolumeState {
        val flags = if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0
        audioManager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_TOGGLE_MUTE, flags)
        if (vibrate) triggerTactileClick()
        return getVolumeState()
    }

    fun setVolumeLevel(level: Int, showSystemUi: Boolean): VolumeState {
        val state = getVolumeState()
        val clamped = level.coerceIn(state.min, state.max)
        val flags = if (showSystemUi) AudioManager.FLAG_SHOW_UI else 0
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, flags)
        return getVolumeState()
    }

    fun observeVolumeState(): Flow<VolumeState> = callbackFlow {
        trySend(getVolumeState())
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                trySend(getVolumeState())
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.System.CONTENT_URI,
            true,
            observer
        )
        awaitClose {
            context.contentResolver.unregisterContentObserver(observer)
        }
    }.distinctUntilChanged()

    private fun triggerTactileClick() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                val vibrator = vm?.defaultVibrator
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator?.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator?.vibrate(18L)
                }
            }
        }
    }
}
