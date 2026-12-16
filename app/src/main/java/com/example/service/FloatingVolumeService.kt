package com.example.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.example.MainActivity
import com.example.R
import com.example.data.OverlayButtonShape
import com.example.data.OverlayIconStyle
import com.example.data.OverlayPositionPreset
import com.example.data.PowerActionMode
import com.example.data.SettingsRepository
import com.example.data.VexaSettings
import com.example.permissions.PermissionManager
import com.example.ui.wake.VexaWakePadActivity
import com.example.volume.VolumeController
import com.example.volume.VolumeState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class FloatingVolumeService : Service() {

    companion object {
        const val ACTION_START = "com.tanjil.developer.ACTION_START_FLOATING"
        const val ACTION_STOP = "com.tanjil.developer.ACTION_STOP_FLOATING"
        const val ACTION_TOGGLE_VISIBILITY = "com.tanjil.developer.ACTION_TOGGLE_VISIBILITY"
        private const val NOTIFICATION_ID = 4109

        fun start(context: Context) {
            val intent = Intent(context, FloatingVolumeService::class.java).apply {
                action = ACTION_START
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, FloatingVolumeService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var windowManager: WindowManager
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var volumeController: VolumeController
    private lateinit var powerManager: PowerManager
    private var sensorManager: SensorManager? = null

    private var overlayRoot: LinearLayout? = null
    private var dragHandle: ImageView? = null
    private var volumeUpButton: ImageButton? = null
    private var volumeDownButton: ImageButton? = null
    private var muteButton: ImageButton? = null
    private var powerButton: ImageButton? = null
    private var volumeProgressBar: ProgressBar? = null
    private var volumeLevelBadge: TextView? = null
    private var disabledNoticeText: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private var currentSettings: VexaSettings = VexaSettings()
    private var isDragging = false
    private var screenReceiverRegistered = false
    private var sensorListenersRegistered = false

    private var proximityNearTimestampMs = 0L
    private var lastShakeSpikeTimestampMs = 0L
    private var lastWakeTriggerTimestampMs = 0L

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> updateDeepSleepSensors(screenIsOff = true)
                Intent.ACTION_SCREEN_ON -> updateDeepSleepSensors(screenIsOff = false)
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
                    val magnitude = kotlin.math.sqrt(ax * ax + ay * ay + az * az)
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

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        settingsRepository = SettingsRepository(applicationContext)
        volumeController = VolumeController(applicationContext)
        powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        createNotificationChannel()
        registerScreenStateReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopFloatingAndSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_VISIBILITY -> {
                serviceScope.launch {
                    settingsRepository.updateFloatingVisible(!currentSettings.floatingVisible)
                }
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            FloatingServiceStateHolder.update(
                isServiceRunning = false,
                isOverlayAttached = false,
                lastError = "Overlay permission (SYSTEM_ALERT_WINDOW) is required before starting."
            )
            stopSelf()
            return START_NOT_STICKY
        }

        val startedForeground = startAsForeground()
        if (!startedForeground) {
            stopSelf()
            return START_NOT_STICKY
        }

        FloatingServiceStateHolder.update(
            isServiceRunning = true,
            lastError = null
        )

        ensureOverlayCreated()
        observeSettingsAndVolume()

        return START_STICKY
    }

    private fun startAsForeground(): Boolean {
        val notification = buildNotification()
        return try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            } else {
                0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
            true
        } catch (e: Exception) {
            FloatingServiceStateHolder.update(
                isServiceRunning = false,
                isOverlayAttached = false,
                lastError = "Unable to start foreground service: ${e.localizedMessage ?: "OS restriction"}"
            )
            false
        }
    }

    private fun ensureOverlayCreated() {
        if (overlayRoot != null) return

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = currentSettings.overlayX
            y = currentSettings.overlayY
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val pad = dpToPx(9)
            setPadding(pad, pad, pad, pad)
            elevation = dpToPx(12).toFloat()
        }

        val handle = ImageView(this).apply {
            setImageResource(R.drawable.ic_overlay_drag)
            contentDescription = getString(R.string.cd_drag_handle)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            val hPad = dpToPx(6)
            setPadding(hPad, dpToPx(2), hPad, dpToPx(4))
        }

        val upBtn = ImageButton(this).apply {
            contentDescription = getString(R.string.cd_volume_up)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener { view ->
                animatePress(view)
                volumeController.volumeUp(
                    showSystemUi = currentSettings.showSystemVolumeUi,
                    vibrate = currentSettings.hapticFeedbackEnabled
                )
            }
        }

        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            isIndeterminate = false
        }

        val badge = TextView(this).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            setPadding(0, dpToPx(2), 0, dpToPx(3))
        }

        val downBtn = ImageButton(this).apply {
            contentDescription = getString(R.string.cd_volume_down)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener { view ->
                animatePress(view)
                volumeController.volumeDown(
                    showSystemUi = currentSettings.showSystemVolumeUi,
                    vibrate = currentSettings.hapticFeedbackEnabled
                )
            }
        }

        val muteBtn = ImageButton(this).apply {
            contentDescription = "Mute or unmute media volume"
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener { view ->
                animatePress(view)
                volumeController.toggleMute(
                    showSystemUi = currentSettings.showSystemVolumeUi,
                    vibrate = currentSettings.hapticFeedbackEnabled
                )
            }
        }

        val powerBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ic_overlay_power)
            contentDescription = getString(R.string.cd_power_button)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener { view ->
                animatePress(view)
                when (currentSettings.powerActionMode) {
                    PowerActionMode.WAKE_ORB -> {
                        VexaWakePadActivity.launch(this@FloatingVolumeService)
                    }
                    PowerActionMode.LOCK_SCREEN -> {
                        if (!VexaAccessibilityService.lockScreen()) {
                            Toast.makeText(
                                this@FloatingVolumeService,
                                "Enable 'VEXA Power & Lock Action' in Accessibility settings for Deep Sleep lock, or switch Power mode to AOD Wake Orb.",
                                Toast.LENGTH_LONG
                            ).show()
                            PermissionManager.openAccessibilitySettings(this@FloatingVolumeService)
                        }
                    }
                }
            }
            setOnLongClickListener { view ->
                animatePress(view)
                if (!VexaAccessibilityService.openPowerMenu()) {
                    Toast.makeText(
                        this@FloatingVolumeService,
                        "Enable 'VEXA Power & Lock Action' in Accessibility settings to open the Power Menu.",
                        Toast.LENGTH_LONG
                    ).show()
                    PermissionManager.openAccessibilitySettings(this@FloatingVolumeService)
                }
                true
            }
        }

        val disabledText = TextView(this).apply {
            text = "Controls Off"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            visibility = View.GONE
            setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
        }

        root.addView(handle)
        root.addView(upBtn)
        root.addView(progress)
        root.addView(badge)
        root.addView(downBtn)
        root.addView(muteBtn)
        root.addView(powerBtn)
        root.addView(disabledText)

        attachDragListener(root, params)
        attachDragListener(handle, params)

        try {
            windowManager.addView(root, params)
            overlayRoot = root
            dragHandle = handle
            volumeUpButton = upBtn
            volumeDownButton = downBtn
            muteButton = muteBtn
            powerButton = powerBtn
            volumeProgressBar = progress
            volumeLevelBadge = badge
            disabledNoticeText = disabledText
            layoutParams = params
            FloatingServiceStateHolder.update(isServiceRunning = true, isOverlayAttached = true, lastError = null)
        } catch (e: Exception) {
            FloatingServiceStateHolder.update(
                isServiceRunning = false,
                isOverlayAttached = false,
                lastError = "Failed to attach overlay window: ${e.localizedMessage ?: "Permission denied"}"
            )
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragListener(target: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        target.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    target == dragHandle
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).roundToInt()
                    val dy = (event.rawY - initialTouchY).roundToInt()
                    if (abs(dx) > 8 || abs(dy) > 8) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val (maxW, maxH) = getScreenBounds()
                        val viewW = overlayRoot?.width?.takeIf { it > 0 } ?: dpToPx(72)
                        val viewH = overlayRoot?.height?.takeIf { it > 0 } ?: dpToPx(180)
                        params.x = (initialX + dx).coerceIn(0, (maxW - viewW).coerceAtLeast(0))
                        params.y = (initialY + dy).coerceIn(0, (maxH - viewH).coerceAtLeast(0))
                        overlayRoot?.let { root ->
                            if (root.isAttachedToWindow) {
                                windowManager.updateViewLayout(root, params)
                            }
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (isDragging) {
                        isDragging = false
                        if (currentSettings.snapToEdge) {
                            val (maxW, _) = getScreenBounds()
                            val viewW = overlayRoot?.width?.takeIf { it > 0 } ?: dpToPx(72)
                            val margin = dpToPx(12)
                            params.x = if (params.x + viewW / 2 < maxW / 2) {
                                margin
                            } else {
                                (maxW - viewW - margin).coerceAtLeast(0)
                            }
                            overlayRoot?.let { root ->
                                if (root.isAttachedToWindow) {
                                    windowManager.updateViewLayout(root, params)
                                }
                            }
                        }
                        val finalX = params.x
                        val finalY = params.y
                        serviceScope.launch {
                            settingsRepository.updateOverlayPosition(
                                x = finalX,
                                y = finalY,
                                preset = OverlayPositionPreset.CUSTOM
                            )
                        }
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }

    private var observingStarted = false

    private fun observeSettingsAndVolume() {
        if (observingStarted) return
        observingStarted = true

        serviceScope.launch {
            combine(
                settingsRepository.settingsFlow,
                volumeController.observeVolumeState(),
                FloatingServiceStateHolder.state
            ) { settings, volume, runtimeState ->
                Triple(settings, volume, runtimeState.isWakePadVisible)
            }.collectLatest { (settings, volume, wakePadVisible) ->
                currentSettings = settings
                applySettingsToOverlay(settings, volume, wakePadVisible)
                if (!powerManager.isInteractive) {
                    updateDeepSleepSensors(screenIsOff = true)
                }
            }
        }
    }

    private fun applySettingsToOverlay(
        settings: VexaSettings,
        volume: VolumeState,
        wakePadVisible: Boolean
    ) {
        val root = overlayRoot ?: return
        val params = layoutParams ?: return
        val upBtn = volumeUpButton ?: return
        val downBtn = volumeDownButton ?: return
        val muteBtn = muteButton ?: return
        val pwrBtn = powerButton ?: return
        val progressBar = volumeProgressBar ?: return
        val handle = dragHandle ?: return
        val badge = volumeLevelBadge ?: return
        val disabledNotice = disabledNoticeText ?: return

        root.visibility = if (settings.floatingVisible && !wakePadVisible) View.VISIBLE else View.GONE
        root.alpha = settings.opacity

        val bgColor = settings.backgroundColorArgb.toInt()
        val accentColor = settings.buttonColorArgb.toInt()
        val onBgColor = if (ColorUtils.calculateLuminance(bgColor) > 0.5) Color.parseColor("#0F172A") else Color.parseColor("#F1F5F9")
        val onAccentColor = if (ColorUtils.calculateLuminance(accentColor) > 0.45) Color.parseColor("#06131A") else Color.WHITE

        val containerRadiusPx = when (settings.buttonShape) {
            OverlayButtonShape.CIRCLE -> dpToPx(44).toFloat()
            OverlayButtonShape.PILL -> dpToPx(36).toFloat()
            OverlayButtonShape.SHARP -> dpToPx(6).toFloat()
            OverlayButtonShape.ROUNDED_SQUARE -> dpToPx(settings.borderRadiusDp).toFloat()
        }

        val containerDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(bgColor)
            cornerRadius = containerRadiusPx
            setStroke(dpToPx(1) + 1, ColorUtils.setAlphaComponent(accentColor, 130))
        }
        root.background = containerDrawable

        val btnSizePx = dpToPx(settings.buttonSizeDp)
        val btnRadiusPx = when (settings.buttonShape) {
            OverlayButtonShape.CIRCLE -> btnSizePx / 2f
            OverlayButtonShape.PILL -> btnSizePx / 2f
            OverlayButtonShape.SHARP -> dpToPx(4).toFloat()
            OverlayButtonShape.ROUNDED_SQUARE -> dpToPx(settings.borderRadiusDp.coerceAtMost(24)).toFloat()
        }

        val buttonBg = { alphaVal: Int ->
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(ColorUtils.setAlphaComponent(accentColor, alphaVal))
                cornerRadius = btnRadiusPx
            }
        }

        val (upIconRes, downIconRes) = when (settings.iconStyle) {
            OverlayIconStyle.ROUNDED -> R.drawable.ic_overlay_volume_up to R.drawable.ic_overlay_volume_down
            OverlayIconStyle.OUTLINED -> R.drawable.ic_overlay_plus to R.drawable.ic_overlay_minus
            OverlayIconStyle.CHEVRON -> R.drawable.ic_overlay_chevron_up to R.drawable.ic_overlay_chevron_down
            OverlayIconStyle.MINIMAL -> R.drawable.ic_overlay_plus to R.drawable.ic_overlay_minus
        }

        upBtn.setImageResource(upIconRes)
        upBtn.imageTintList = ColorStateList.valueOf(onAccentColor)
        upBtn.background = buttonBg(255)
        upBtn.layoutParams = LinearLayout.LayoutParams(btnSizePx, btnSizePx).apply {
            topMargin = dpToPx(2)
            bottomMargin = dpToPx(4)
        }
        upBtn.visibility = if (settings.volumeUpEnabled) View.VISIBLE else View.GONE

        progressBar.layoutParams = LinearLayout.LayoutParams(btnSizePx, dpToPx(4)).apply {
            topMargin = dpToPx(2)
            bottomMargin = dpToPx(2)
        }
        val trackBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dpToPx(2).toFloat()
            setColor(ColorUtils.setAlphaComponent(onBgColor, 38))
        }
        val fillDrawable = ClipDrawable(
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dpToPx(2).toFloat()
                setColor(accentColor)
            },
            Gravity.START,
            ClipDrawable.HORIZONTAL
        )
        progressBar.progressDrawable = LayerDrawable(arrayOf(trackBg, fillDrawable)).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
        }
        progressBar.progress = volume.percentage

        downBtn.setImageResource(downIconRes)
        downBtn.imageTintList = ColorStateList.valueOf(onAccentColor)
        downBtn.background = buttonBg(255)
        downBtn.layoutParams = LinearLayout.LayoutParams(btnSizePx, btnSizePx).apply {
            topMargin = dpToPx(2)
            bottomMargin = dpToPx(4)
        }
        downBtn.visibility = if (settings.volumeDownEnabled) View.VISIBLE else View.GONE

        muteBtn.setImageResource(if (volume.isMuted) R.drawable.ic_overlay_mute else R.drawable.ic_overlay_volume_down)
        muteBtn.imageTintList = ColorStateList.valueOf(if (volume.isMuted) onAccentColor else onBgColor)
        muteBtn.background = if (volume.isMuted) buttonBg(255) else GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = btnRadiusPx
            setColor(ColorUtils.setAlphaComponent(onBgColor, 24))
            setStroke(dpToPx(1), ColorUtils.setAlphaComponent(accentColor, 90))
        }
        muteBtn.layoutParams = LinearLayout.LayoutParams(btnSizePx, dpToPx(38)).apply {
            topMargin = dpToPx(2)
            bottomMargin = dpToPx(4)
        }
        muteBtn.visibility = if (settings.muteButtonEnabled) View.VISIBLE else View.GONE

        val powerAccent = Color.parseColor("#EF4444")
        pwrBtn.setImageResource(R.drawable.ic_overlay_power)
        pwrBtn.imageTintList = ColorStateList.valueOf(powerAccent)
        pwrBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = btnRadiusPx
            setColor(ColorUtils.setAlphaComponent(powerAccent, 36))
            setStroke(dpToPx(1), ColorUtils.setAlphaComponent(powerAccent, 150))
        }
        pwrBtn.layoutParams = LinearLayout.LayoutParams(btnSizePx, btnSizePx).apply {
            topMargin = dpToPx(2)
        }
        pwrBtn.visibility = if (settings.powerButtonEnabled) View.VISIBLE else View.GONE

        handle.imageTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(onBgColor, 180))
        badge.setTextColor(onBgColor)
        badge.text = if (volume.isMuted) "MUTE" else "${volume.percentage}%"

        val anyControlVisible = settings.volumeUpEnabled ||
            settings.volumeDownEnabled ||
            settings.muteButtonEnabled ||
            settings.powerButtonEnabled
        disabledNotice.setTextColor(onBgColor)
        disabledNotice.visibility = if (anyControlVisible) View.GONE else View.VISIBLE

        val (targetX, targetY) = resolvePosition(settings, btnSizePx)
        if (!isDragging && (params.x != targetX || params.y != targetY)) {
            params.x = targetX
            params.y = targetY
        }

        if (root.isAttachedToWindow) {
            windowManager.updateViewLayout(root, params)
        }
    }

    private fun resolvePosition(settings: VexaSettings, btnSizePx: Int): Pair<Int, Int> {
        val (screenW, screenH) = getScreenBounds()
        val estWidth = btnSizePx + dpToPx(22)
        val estHeight = btnSizePx * 2 + dpToPx(120)
        val margin = dpToPx(14)

        return when (settings.positionPreset) {
            OverlayPositionPreset.TOP_LEFT -> margin to dpToPx(88)
            OverlayPositionPreset.TOP_RIGHT -> (screenW - estWidth - margin).coerceAtLeast(0) to dpToPx(88)
            OverlayPositionPreset.CENTER_LEFT -> margin to ((screenH - estHeight) / 2).coerceAtLeast(0)
            OverlayPositionPreset.CENTER_RIGHT -> (screenW - estWidth - margin).coerceAtLeast(0) to ((screenH - estHeight) / 2).coerceAtLeast(0)
            OverlayPositionPreset.BOTTOM_LEFT -> margin to (screenH - estHeight - dpToPx(96)).coerceAtLeast(0)
            OverlayPositionPreset.BOTTOM_RIGHT -> (screenW - estWidth - margin).coerceAtLeast(0) to (screenH - estHeight - dpToPx(96)).coerceAtLeast(0)
            OverlayPositionPreset.CUSTOM -> {
                val x = settings.overlayX.coerceIn(0, (screenW - estWidth).coerceAtLeast(0))
                val y = settings.overlayY.coerceIn(0, (screenH - estHeight).coerceAtLeast(0))
                x to y
            }
        }
    }

    private fun getScreenBounds(): Pair<Int, Int> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = windowManager.currentWindowMetrics.bounds
            bounds.width() to bounds.height()
        } else {
            val metrics = resources.displayMetrics
            metrics.widthPixels to metrics.heightPixels
        }
    }

    private fun animatePress(view: View) {
        if (!currentSettings.animationsEnabled) return
        view.animate().cancel()
        view.scaleX = 0.88f
        view.scaleY = 0.88f
        view.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(140L)
            .start()
    }

    private fun buildNotification(): Notification {
        val channelId = getString(R.string.notification_channel_id)
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, FloatingVolumeService::class.java).apply {
                action = ACTION_TOGGLE_VISIBILITY
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, FloatingVolumeService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_overlay_volume_up)
            .setContentTitle(getString(R.string.notification_title_active))
            .setContentText(getString(R.string.notification_text_active))
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(0, getString(R.string.notification_action_toggle_visibility), toggleIntent)
            .addAction(0, getString(R.string.notification_action_stop), stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                getString(R.string.notification_channel_id),
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_description)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun stopFloatingAndSelf() {
        removeOverlayView()
        FloatingServiceStateHolder.update(isServiceRunning = false, isOverlayAttached = false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun removeOverlayView() {
        val root = overlayRoot ?: return
        runCatching {
            if (root.isAttachedToWindow) {
                windowManager.removeViewImmediate(root)
            }
        }
        overlayRoot = null
        layoutParams = null
        FloatingServiceStateHolder.update(isOverlayAttached = false)
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).roundToInt()
    }

    private fun registerScreenStateReceiver() {
        if (screenReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(
            this,
            screenStateReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenReceiverRegistered = true
    }

    private fun unregisterScreenStateReceiver() {
        if (!screenReceiverRegistered) return
        runCatching { unregisterReceiver(screenStateReceiver) }
        screenReceiverRegistered = false
    }

    private fun updateDeepSleepSensors(screenIsOff: Boolean) {
        val sm = sensorManager ?: return
        if (sensorListenersRegistered) {
            sm.unregisterListener(wakeSensorListener)
            sensorListenersRegistered = false
        }
        if (!screenIsOff) return

        val wantWave = currentSettings.waveToWakeEnabled
        val wantShake = currentSettings.liftShakeToWakeEnabled
        if (!wantWave && !wantShake) return

        if (wantWave) {
            sm.getDefaultSensor(Sensor.TYPE_PROXIMITY)?.let { sensor ->
                sm.registerListener(wakeSensorListener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                sensorListenersRegistered = true
            }
        }
        if (wantShake) {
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

    override fun onDestroy() {
        updateDeepSleepSensors(screenIsOff = false)
        unregisterScreenStateReceiver()
        removeOverlayView()
        serviceScope.cancel()
        FloatingServiceStateHolder.update(
            isServiceRunning = false,
            isOverlayAttached = false,
            isWakePadVisible = false
        )
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
