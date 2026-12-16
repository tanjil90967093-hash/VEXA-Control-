package com.example.ui.wake

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.biometric.BiometricAuthManager
import com.example.biometric.BiometricAuthResult
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.data.VexaSettings
import com.example.permissions.PermissionManager
import com.example.service.FloatingServiceStateHolder
import com.example.service.VexaAccessibilityService
import com.example.ui.theme.VexaControlTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
        enableEdgeToEdge()
        configureLockscreenWindow(dimmed = true)

        settingsRepository = SettingsRepository(applicationContext)

        setContent {
            val settings by settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = VexaSettings()
            )
            var statusNote by remember { mutableStateOf<String?>(null) }

            BackHandler(enabled = true) {
                if (settings.requireBiometricOnWakeOrb) {
                    statusNote = "Tap the glowing Power Orb to authenticate & wake"
                } else {
                    wakeAndFinish(settings.hapticFeedbackEnabled)
                }
            }

            VexaControlTheme(themeMode = ThemeMode.DARK) {
                WakePadScreen(
                    settings = settings,
                    statusNote = statusNote,
                    onTapWakeOrb = {
                        handleWakeTap(
                            settings = settings,
                            onStatusMessage = { statusNote = it }
                        )
                    },
                    onLongPressWakeOrb = {
                        if (!VexaAccessibilityService.openPowerMenu()) {
                            Toast.makeText(
                                this,
                                "Enable 'VEXA Power & Lock Action' in Accessibility to open the Power Menu.",
                                Toast.LENGTH_LONG
                            ).show()
                            PermissionManager.openAccessibilitySettings(this)
                        }
                    },
                    onDeepSleep = {
                        if (VexaAccessibilityService.lockScreen()) {
                            finish()
                        } else {
                            Toast.makeText(
                                this,
                                "Enable 'VEXA Power & Lock Action' in Accessibility for hardware Deep Sleep.",
                                Toast.LENGTH_LONG
                            ).show()
                            PermissionManager.openAccessibilitySettings(this)
                        }
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        FloatingServiceStateHolder.update(isWakePadVisible = true)
        configureLockscreenWindow(dimmed = true)
    }

    override fun onPause() {
        FloatingServiceStateHolder.update(isWakePadVisible = false)
        super.onPause()
    }

    override fun onDestroy() {
        FloatingServiceStateHolder.update(isWakePadVisible = false)
        super.onDestroy()
    }

    private fun configureLockscreenWindow(dimmed: Boolean) {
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

        if (dimmed) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }

        val params = window.attributes
        params.screenBrightness = if (dimmed) {
            0.01f
        } else {
            WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
        window.attributes = params

        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun handleWakeTap(
        settings: VexaSettings,
        onStatusMessage: (String?) -> Unit
    ) {
        if (settings.hapticFeedbackEnabled) {
            triggerHapticPulse()
        }

        val caps = BiometricAuthManager.inspectCapabilities(this)
        val canBiometric = settings.requireBiometricOnWakeOrb &&
            (caps.hasEnrolledBiometrics || caps.supportsDeviceCredentialFallback)

        if (canBiometric) {
            configureLockscreenWindow(dimmed = false)
            BiometricAuthManager.authenticate(
                activity = this,
                allowDeviceCredentialFallback = true,
                previousFailedCount = 0
            ) { result ->
                when (result) {
                    is BiometricAuthResult.Succeeded -> finish()
                    is BiometricAuthResult.Cancelled -> {
                        configureLockscreenWindow(dimmed = true)
                        onStatusMessage("Verification cancelled — tap orb to retry")
                    }
                    is BiometricAuthResult.Lockout -> {
                        configureLockscreenWindow(dimmed = true)
                        onStatusMessage(result.message)
                    }
                    is BiometricAuthResult.Error -> {
                        configureLockscreenWindow(dimmed = true)
                        onStatusMessage(result.message)
                    }
                    is BiometricAuthResult.FailedAttempt -> {
                        onStatusMessage("Biometric mismatch — try again")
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

    private fun wakeAndFinish(vibrate: Boolean) {
        if (vibrate) {
            triggerHapticPulse()
        }
        configureLockscreenWindow(dimmed = false)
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
private fun WakePadScreen(
    settings: VexaSettings,
    statusNote: String?,
    onTapWakeOrb: () -> Unit,
    onLongPressWakeOrb: () -> Unit,
    onDeepSleep: () -> Unit
) {
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    var burnInStep by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())
        val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault())
        while (true) {
            val now = Date()
            timeText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            burnInStep = (burnInStep + 1) % 4
            delay(30_000L)
        }
    }

    val burnInOffsetX = when (burnInStep) {
        1 -> 2.dp
        3 -> (-2).dp
        else -> 0.dp
    }
    val burnInOffsetY = when (burnInStep) {
        2 -> 2.dp
        else -> 0.dp
    }

    val accentColor = Color(settings.buttonColorArgb)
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
        initialValue = 0.42f,
        targetValue = 0.88f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_alpha"
    )

    val cdWakeOrb = stringResource(R.string.cd_wake_orb)
    val orbHint = if (settings.requireBiometricOnWakeOrb) {
        stringResource(R.string.wake_pad_orb_biometric_label)
    } else {
        stringResource(R.string.wake_pad_orb_label)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("wake_pad_root")
    ) {
        val orbTopOffset = (maxHeight * (settings.wakeOrbPositionPercent / 100f)) - (orbSize / 2)

        // Subtle Always-On Display clock at the top
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
                .offset(x = burnInOffsetX, y = burnInOffsetY),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = timeText,
                fontSize = 52.sp,
                fontWeight = FontWeight.Light,
                color = Color(0xFF94A3B8).copy(alpha = 0.72f)
            )
            Text(
                text = dateText,
                style = MaterialTheme.typography.titleSmall,
                color = Color(0xFF64748B).copy(alpha = 0.8f)
            )
            if (!statusNote.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = statusNote,
                    style = MaterialTheme.typography.labelMedium,
                    color = accentColor.copy(alpha = 0.9f)
                )
            }
        }

        // In-Display Fingerprint-style floating Power Orb
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(x = burnInOffsetX, y = orbTopOffset.coerceAtLeast(180.dp) + burnInOffsetY),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(orbSize + 26.dp)
                    .semantics { contentDescription = cdWakeOrb }
                    .testTag("wake_pad_orb_button")
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = onTapWakeOrb,
                        onLongClick = onLongPressWakeOrb
                    )
            ) {
                // Outer optical fingerprint glow halo
                Box(
                    modifier = Modifier
                        .size(orbSize + 18.dp)
                        .scale(pulseScale)
                        .alpha(pulseAlpha)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accentColor.copy(alpha = 0.30f),
                                    accentColor.copy(alpha = 0.08f),
                                    Color.Transparent
                                )
                            )
                        )
                )

                // Fingerprint-style power ring & orb
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(orbSize)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f))
                        .border(
                            width = 2.dp,
                            color = accentColor.copy(alpha = 0.85f),
                            shape = CircleShape
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(orbSize * 0.44f)
                    )
                }
            }

            Text(
                text = orbHint,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF64748B)
            )
        }

        // Subtle bottom-right hardware Deep Sleep action
        Surface(
            onClick = onDeepSleep,
            shape = CircleShape,
            color = Color(0xFF0F172A).copy(alpha = 0.55f),
            border = BorderStroke(1.dp, Color(0xFF1E293B)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .height(48.dp)
                .testTag("wake_pad_deep_sleep_button")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bedtime,
                    contentDescription = null,
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.wake_pad_deep_sleep),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8)
                )
            }
        }
    }
}
