package com.example.ui.wake

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.biometric.BiometricAuthManager
import com.example.biometric.BiometricAuthResult
import com.example.data.SettingsRepository
import com.example.data.VexaSettings
import com.example.permissions.PermissionManager
import com.example.service.FloatingServiceStateHolder
import com.example.service.VexaAccessibilityService
import kotlin.math.roundToInt

class VexaWakePadActivity : FragmentActivity() {

    companion object {
        fun launch(context: Context) {
            val intent = Intent(context, VexaWakePadActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            }
            context.startActivity(intent)
        }
    }

    private lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsRepository = SettingsRepository(applicationContext)
        configureFloatingOrbWindow(positionPercent = VexaSettings().wakeOrbPositionPercent)

        setContent {
            val settings by settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = VexaSettings()
            )

            LaunchedEffect(settings.wakeOrbPositionPercent) {
                configureFloatingOrbWindow(positionPercent = settings.wakeOrbPositionPercent)
            }

            BackHandler(enabled = true) {
                if (settings.requireBiometricOnWakeOrb) {
                    Toast.makeText(
                        this,
                        getString(R.string.wake_pad_orb_biometric_label),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    wakeAndFinish(vibrate = settings.hapticFeedbackEnabled)
                }
            }

            CompactPowerOrbOnly(
                settings = settings,
                onTapWakeOrb = { handleWakeTap(settings) },
                onLongPressWakeOrb = {
                    if (!VexaAccessibilityService.openPowerMenu()) {
                        Toast.makeText(
                            this,
                            "Enable 'VEXA Power & Lock Action' in Accessibility to open the Power Menu.",
                            Toast.LENGTH_LONG
                        ).show()
                        PermissionManager.openAccessibilitySettings(this)
                    }
                }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        FloatingServiceStateHolder.update(isWakePadVisible = true)
    }

    override fun onPause() {
        FloatingServiceStateHolder.update(isWakePadVisible = false)
        super.onPause()
    }

    override fun onDestroy() {
        FloatingServiceStateHolder.update(isWakePadVisible = false)
        super.onDestroy()
    }

    private fun configureFloatingOrbWindow(positionPercent: Int) {
        window.setBackgroundDrawable(ColorDrawable(AndroidColor.TRANSPARENT))
        window.decorView.setBackgroundColor(AndroidColor.TRANSPARENT)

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

        window.addFlags(
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)

        val screenHeight = getScreenHeightPx()
        val bottomMarginPx = ((100 - positionPercent.coerceIn(65, 90)) / 100f * screenHeight)
            .roundToInt()
            .coerceAtLeast(dpToPx(36))

        window.setLayout(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT
        )

        val params = window.attributes
        params.gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
        params.x = 0
        params.y = bottomMarginPx
        params.dimAmount = 0f
        params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        window.attributes = params
    }

    private fun getScreenHeightPx(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            windowManager.currentWindowMetrics.bounds.height()
        } else {
            resources.displayMetrics.heightPixels
        }
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).roundToInt()
    }

    private fun handleWakeTap(settings: VexaSettings) {
        if (settings.hapticFeedbackEnabled) {
            triggerHapticPulse()
        }
        pulseScreenWakeLock()

        val caps = BiometricAuthManager.inspectCapabilities(this)
        val canBiometric = settings.requireBiometricOnWakeOrb &&
            (caps.hasEnrolledBiometrics || caps.supportsDeviceCredentialFallback)

        if (canBiometric) {
            BiometricAuthManager.authenticate(
                activity = this,
                allowDeviceCredentialFallback = true,
                previousFailedCount = 0
            ) { result ->
                when (result) {
                    is BiometricAuthResult.Succeeded -> finish()
                    is BiometricAuthResult.Cancelled -> {
                        Toast.makeText(this, "Verification cancelled", Toast.LENGTH_SHORT).show()
                    }
                    is BiometricAuthResult.Lockout -> {
                        Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                    }
                    is BiometricAuthResult.Error -> {
                        Toast.makeText(this, result.message, Toast.LENGTH_SHORT).show()
                    }
                    is BiometricAuthResult.FailedAttempt -> {
                        Toast.makeText(this, "Biometric mismatch — try again", Toast.LENGTH_SHORT).show()
                    }
                    is BiometricAuthResult.NotEnrolled -> {
                        wakeAndFinish(vibrate = false)
                    }
                    else -> Unit
                }
            }
        } else {
            wakeAndFinish(vibrate = false)
        }
    }

    @Suppress("DEPRECATION")
    private fun pulseScreenWakeLock() {
        runCatching {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            val wl = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "com.tanjil.developer:WakeOrbTap"
            )
            wl.acquire(2_500L)
        }
    }

    private fun wakeAndFinish(vibrate: Boolean) {
        if (vibrate) {
            triggerHapticPulse()
        }
        pulseScreenWakeLock()
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun triggerHapticPulse() {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator.vibrate(VibrationEffect.createOneShot(24L, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CompactPowerOrbOnly(
    settings: VexaSettings,
    onTapWakeOrb: () -> Unit,
    onLongPressWakeOrb: () -> Unit
) {
    val accentColor = Color(settings.buttonColorArgb)
    val surfaceBg = Color(settings.backgroundColorArgb)
    val orbSize = settings.wakeOrbSizeDp.dp
    val infiniteTransition = rememberInfiniteTransition(label = "wake_orb_pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.07f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_scale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_alpha"
    )

    val cdWakeOrb = stringResource(R.string.cd_wake_orb)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(4.dp)
            .size(orbSize + 22.dp)
            .semantics { contentDescription = cdWakeOrb }
            .testTag("wake_pad_orb_button")
            .clip(CircleShape)
            .combinedClickable(
                onClick = onTapWakeOrb,
                onLongClick = onLongPressWakeOrb
            )
    ) {
        // Outer glowing optical halo
        Box(
            modifier = Modifier
                .size(orbSize + 18.dp)
                .scale(pulseScale)
                .alpha(pulseAlpha)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.34f),
                            accentColor.copy(alpha = 0.10f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Compact standalone circular Power Orb — nothing else rendered around it
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(orbSize)
                .clip(CircleShape)
                .background(surfaceBg.copy(alpha = 0.88f))
                .border(
                    width = 2.dp,
                    color = accentColor.copy(alpha = 0.92f),
                    shape = CircleShape
                )
        ) {
            Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(orbSize * 0.46f)
            )
        }
    }
}
