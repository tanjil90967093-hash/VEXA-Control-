package com.example.service

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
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
        private const val IDLE_TUCK_DELAY_MS = 2_800L
        private const val TUCK_ANIM_DURATION_MS = 220L
        private const val DOCKED_ALPHA = 0.56f
        private const val PEEK_VISIBLE_FRACTION = 0.35f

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
    private val mainHandler = Handler(Looper.getMainLooper())

    private lateinit var windowManager: WindowManager
    private lateinit var settingsRepository: SettingsRepository
    private lateinit var volumeController: VolumeController
    private lateinit var wakeSensorManager: ScreenWakeSensorManager
    private var touchSlopPx: Int = 12

    // Volume group floating window
    private var volumeRoot: FrameLayout? = null
    private var volumeContainer: DraggableOverlayContainer? = null
    private var volumePeekShield: View? = null
    private var dragHandle: ImageView? = null
    private var volumeUpButton: ImageButton? = null
    private var volumeDownButton: ImageButton? = null
    private var muteButton: ImageButton? = null
    private var volumeProgressBar: ProgressBar? = null
    private var volumeLevelBadge: TextView? = null
    private var disabledNoticeText: TextView? = null
    private var volumeParams: WindowManager.LayoutParams? = null

    // Standalone circular Power Orb floating window
    private var powerRoot: FrameLayout? = null
    private var powerButton: ImageButton? = null
    private var powerPeekShield: View? = null
    private var powerParams: WindowManager.LayoutParams? = null

    private var currentSettings: VexaSettings = VexaSettings()
    private var observingStarted = false

    // Drag, dock, and animation state for Volume group
    private var isVolumeDragging = false
    private var isVolumeDocked = false
    private var isVolumeAnimating = false
    private var volumePreDockX: Int = 24
    private var volumeAnimator: ValueAnimator? = null

    // Drag, dock, and animation state for Power Orb
    private var isPowerDragging = false
    private var isPowerDocked = false
    private var isPowerAnimating = false
    private var powerPreDockX: Int = -1
    private var powerAnimator: ValueAnimator? = null

    private val volumeIdleRunnable = Runnable { dockOverlayToEdge(isPower = false) }
    private val powerIdleRunnable = Runnable { dockOverlayToEdge(isPower = true) }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        settingsRepository = SettingsRepository(applicationContext)
        volumeController = VolumeController(applicationContext)
        touchSlopPx = ViewConfiguration.get(this).scaledTouchSlop.coerceAtLeast(10)

        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeSensorManager = ScreenWakeSensorManager(
            context = this,
            powerManager = powerManager,
            settingsProvider = { currentSettings }
        )
        createNotificationChannel()
        wakeSensorManager.register()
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

        if (!startAsForeground()) {
            stopSelf()
            return START_NOT_STICKY
        }

        FloatingServiceStateHolder.update(isServiceRunning = true, lastError = null)
        ensureOverlaysCreated()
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

    private fun createWindowParams(xPos: Int, yPos: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = xPos
            y = yPos
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureOverlaysCreated() {
        if (volumeRoot == null) {
            createVolumeOverlayWindow()
        }
        if (powerRoot == null) {
            createPowerOverlayWindow()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createVolumeOverlayWindow() {
        val params = createWindowParams(currentSettings.overlayX, currentSettings.overlayY)
        val root = FrameLayout(this)

        val container = DraggableOverlayContainer(
            context = this,
            touchSlop = touchSlopPx,
            onDragStart = {
                isVolumeDragging = true
                isVolumeDocked = false
                volumeAnimator?.cancel()
                mainHandler.removeCallbacks(volumeIdleRunnable)
                volumeRoot?.alpha = currentSettings.opacity
            },
            onDragDelta = { dx, dy ->
                val (maxW, maxH) = getScreenBounds()
                val viewW = root.width.takeIf { it > 0 } ?: dpToPx(72)
                val viewH = root.height.takeIf { it > 0 } ?: dpToPx(180)
                params.x = (params.x + dx).coerceIn(0, (maxW - viewW).coerceAtLeast(0))
                params.y = (params.y + dy).coerceIn(dpToPx(24), (maxH - viewH - dpToPx(16)).coerceAtLeast(0))
                updateWindowLayoutSafe(root, params)
            },
            onDragEnd = {
                isVolumeDragging = false
                if (currentSettings.snapToEdge) {
                    val (maxW, _) = getScreenBounds()
                    val viewW = root.width.takeIf { it > 0 } ?: dpToPx(72)
                    val margin = dpToPx(12)
                    params.x = if (params.x + viewW / 2 < maxW / 2) margin else (maxW - viewW - margin).coerceAtLeast(0)
                    updateWindowLayoutSafe(root, params)
                }
                volumePreDockX = params.x
                val finalX = params.x
                val finalY = params.y
                serviceScope.launch {
                    settingsRepository.updateOverlayPosition(finalX, finalY, OverlayPositionPreset.CUSTOM)
                }
                scheduleIdleDock(isPower = false)
            }
        ).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val pad = dpToPx(8)
            setPadding(pad, pad, pad, pad)
            elevation = dpToPx(12).toFloat()
        }

        val handle = ImageView(this).apply {
            setImageResource(R.drawable.ic_overlay_drag)
            contentDescription = getString(R.string.cd_drag_handle)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setPadding(dpToPx(6), dpToPx(2), dpToPx(6), dpToPx(4))
        }

        val upBtn = ImageButton(this).apply {
            contentDescription = getString(R.string.cd_volume_up)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            setOnClickListener { view ->
                animatePress(view)
                scheduleIdleDock(isPower = false)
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
                scheduleIdleDock(isPower = false)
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
                scheduleIdleDock(isPower = false)
                volumeController.toggleMute(
                    showSystemUi = currentSettings.showSystemVolumeUi,
                    vibrate = currentSettings.hapticFeedbackEnabled
                )
            }
        }

        val disabledText = TextView(this).apply {
            text = "Vol Off"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
            visibility = View.GONE
            setPadding(dpToPx(4), dpToPx(4), dpToPx(4), dpToPx(4))
        }

        container.addView(handle)
        container.addView(upBtn)
        container.addView(progress)
        container.addView(badge)
        container.addView(downBtn)
        container.addView(muteBtn)
        container.addView(disabledText)

        // Intercepts taps while tucked at the screen edge so tapping pops the capsule out without accidental volume change
        val peekShield = View(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = "Expand floating volume controls"
            setOnClickListener { expandOverlayFromEdge(isPower = false) }
        }

        root.addView(container, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        root.addView(peekShield, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        try {
            windowManager.addView(root, params)
            volumeRoot = root
            volumeContainer = container
            volumePeekShield = peekShield
            dragHandle = handle
            volumeUpButton = upBtn
            volumeDownButton = downBtn
            muteButton = muteBtn
            volumeProgressBar = progress
            volumeLevelBadge = badge
            disabledNoticeText = disabledText
            volumeParams = params
            volumePreDockX = params.x
            FloatingServiceStateHolder.update(isServiceRunning = true, isOverlayAttached = true, lastError = null)
        } catch (e: Exception) {
            FloatingServiceStateHolder.update(
                isServiceRunning = false,
                isOverlayAttached = false,
                lastError = "Failed to attach volume overlay: ${e.localizedMessage ?: "Permission denied"}"
            )
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun createPowerOverlayWindow() {
        val (initX, initY) = resolveInitialPowerPosition(currentSettings)
        val params = createWindowParams(initX, initY)
        val root = FrameLayout(this)

        val powerBtn = ImageButton(this).apply {
            setImageResource(R.drawable.ic_overlay_power)
            contentDescription = getString(R.string.cd_power_button)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            elevation = dpToPx(10).toFloat()
        }

        attachStandalonePowerTouch(powerBtn, root, params)

        val peekShield = View(this).apply {
            visibility = View.GONE
            setBackgroundColor(Color.TRANSPARENT)
            contentDescription = "Expand floating power orb"
            setOnClickListener { expandOverlayFromEdge(isPower = true) }
        }

        val orbPx = dpToPx(currentSettings.buttonSizeDp + 4)
        root.addView(powerBtn, FrameLayout.LayoutParams(orbPx, orbPx))
        root.addView(peekShield, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))

        try {
            windowManager.addView(root, params)
            powerRoot = root
            powerButton = powerBtn
            powerPeekShield = peekShield
            powerParams = params
            powerPreDockX = params.x
        } catch (_: Exception) {
            // Non-fatal fallback; volume window tracks overlay attachment
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachStandalonePowerTouch(
        btn: ImageButton,
        root: FrameLayout,
        params: WindowManager.LayoutParams
    ) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var longPressTriggered = false

        val longPressRunnable = Runnable {
            longPressTriggered = true
            animatePress(btn)
            openSystemPowerMenu()
            scheduleIdleDock(isPower = true)
        }

        btn.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isPowerDragging = false
                    longPressTriggered = false
                    isPowerDocked = false
                    powerAnimator?.cancel()
                    mainHandler.removeCallbacks(powerIdleRunnable)
                    root.alpha = currentSettings.opacity
                    mainHandler.postDelayed(longPressRunnable, 520L)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - initialTouchX).roundToInt()
                    val dy = (event.rawY - initialTouchY).roundToInt()
                    if (!isPowerDragging && (abs(dx) > touchSlopPx || abs(dy) > touchSlopPx)) {
                        isPowerDragging = true
                        mainHandler.removeCallbacks(longPressRunnable)
                    }
                    if (isPowerDragging) {
                        val (maxW, maxH) = getScreenBounds()
                        val viewW = root.width.takeIf { it > 0 } ?: dpToPx(56)
                        val viewH = root.height.takeIf { it > 0 } ?: dpToPx(56)
                        params.x = (initialX + dx).coerceIn(0, (maxW - viewW).coerceAtLeast(0))
                        params.y = (initialY + dy).coerceIn(dpToPx(24), (maxH - viewH - dpToPx(16)).coerceAtLeast(0))
                        updateWindowLayoutSafe(root, params)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    if (isPowerDragging) {
                        isPowerDragging = false
                        if (currentSettings.snapToEdge) {
                            val (maxW, _) = getScreenBounds()
                            val viewW = root.width.takeIf { it > 0 } ?: dpToPx(56)
                            val margin = dpToPx(12)
                            params.x = if (params.x + viewW / 2 < maxW / 2) margin else (maxW - viewW - margin).coerceAtLeast(0)
                            updateWindowLayoutSafe(root, params)
                        }
                        powerPreDockX = params.x
                        val finalX = params.x
                        val finalY = params.y
                        serviceScope.launch {
                            settingsRepository.updatePowerOverlayPosition(finalX, finalY)
                        }
                        scheduleIdleDock(isPower = true)
                    } else if (!longPressTriggered) {
                        animatePress(btn)
                        performPowerTapAction()
                        scheduleIdleDock(isPower = true)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    mainHandler.removeCallbacks(longPressRunnable)
                    isPowerDragging = false
                    scheduleIdleDock(isPower = true)
                    true
                }
                else -> false
            }
        }
    }

    private fun performPowerTapAction() {
        when (currentSettings.powerActionMode) {
            PowerActionMode.WAKE_ORB -> VexaWakePadActivity.launch(this)
            PowerActionMode.LOCK_SCREEN -> {
                if (!VexaAccessibilityService.lockScreen()) {
                    Toast.makeText(
                        this,
                        "Enable 'VEXA Power & Lock Action' in Accessibility (allow Restricted Settings in App Info first).",
                        Toast.LENGTH_LONG
                    ).show()
                    PermissionManager.openAccessibilitySettings(this)
                }
            }
        }
    }

    private fun openSystemPowerMenu() {
        if (!VexaAccessibilityService.openPowerMenu()) {
            Toast.makeText(
                this,
                "Enable 'VEXA Power & Lock Action' in Accessibility settings to open the Power Menu.",
                Toast.LENGTH_LONG
            ).show()
            PermissionManager.openAccessibilitySettings(this)
        }
    }

    private fun scheduleIdleDock(isPower: Boolean) {
        val runnable = if (isPower) powerIdleRunnable else volumeIdleRunnable
        mainHandler.removeCallbacks(runnable)
        if (!currentSettings.autoDockToEdge || !currentSettings.floatingVisible) return
        mainHandler.postDelayed(runnable, IDLE_TUCK_DELAY_MS)
    }

    private fun dockOverlayToEdge(isPower: Boolean) {
        if (!currentSettings.autoDockToEdge) return
        val root = (if (isPower) powerRoot else volumeRoot) ?: return
        val params = (if (isPower) powerParams else volumeParams) ?: return
        val shield = (if (isPower) powerPeekShield else volumePeekShield) ?: return

        if (root.visibility != View.VISIBLE) return
        if ((isPower && isPowerDragging) || (!isPower && isVolumeDragging)) return

        val (screenW, _) = getScreenBounds()
        val viewW = root.width.takeIf { it > 0 } ?: dpToPx(if (isPower) 56 else 72)

        val currentClampedX = params.x.coerceIn(0, (screenW - viewW).coerceAtLeast(0))
        if (isPower) {
            powerPreDockX = currentClampedX
            isPowerDocked = true
        } else {
            volumePreDockX = currentClampedX
            isVolumeDocked = true
        }

        val onLeftHalf = (currentClampedX + viewW / 2) < (screenW / 2)
        val tuckedX = if (onLeftHalf) {
            -(viewW * (1f - PEEK_VISIBLE_FRACTION)).roundToInt()
        } else {
            screenW - (viewW * PEEK_VISIBLE_FRACTION).roundToInt()
        }

        shield.visibility = View.VISIBLE
        animateWindowX(
            isPower = isPower,
            root = root,
            params = params,
            fromX = params.x,
            toX = tuckedX,
            targetAlpha = DOCKED_ALPHA
        )
    }

    private fun expandOverlayFromEdge(isPower: Boolean) {
        val root = (if (isPower) powerRoot else volumeRoot) ?: return
        val params = (if (isPower) powerParams else volumeParams) ?: return
        val shield = (if (isPower) powerPeekShield else volumePeekShield) ?: return

        val (screenW, _) = getScreenBounds()
        val viewW = root.width.takeIf { it > 0 } ?: dpToPx(if (isPower) 56 else 72)
        val margin = dpToPx(12)

        val savedPreDock = if (isPower) powerPreDockX else volumePreDockX
        val targetX = if (savedPreDock in 0..(screenW - viewW)) {
            savedPreDock
        } else {
            if (params.x < screenW / 2) margin else (screenW - viewW - margin).coerceAtLeast(0)
        }

        if (isPower) isPowerDocked = false else isVolumeDocked = false
        shield.visibility = View.GONE

        animateWindowX(
            isPower = isPower,
            root = root,
            params = params,
            fromX = params.x,
            toX = targetX,
            targetAlpha = currentSettings.opacity
        )
        scheduleIdleDock(isPower = isPower)
    }

    private fun animateWindowX(
        isPower: Boolean,
        root: View,
        params: WindowManager.LayoutParams,
        fromX: Int,
        toX: Int,
        targetAlpha: Float
    ) {
        if (isPower) {
            powerAnimator?.cancel()
            isPowerAnimating = true
        } else {
            volumeAnimator?.cancel()
            isVolumeAnimating = true
        }

        val startAlpha = root.alpha
        val animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (currentSettings.animationsEnabled) TUCK_ANIM_DURATION_MS else 0L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val frac = anim.animatedValue as Float
                params.x = (fromX + (toX - fromX) * frac).roundToInt()
                root.alpha = startAlpha + (targetAlpha - startAlpha) * frac
                updateWindowLayoutSafe(root, params)
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (isPower) isPowerAnimating = false else isVolumeAnimating = false
                }

                override fun onAnimationCancel(animation: Animator) {
                    if (isPower) isPowerAnimating = false else isVolumeAnimating = false
                }
            })
        }

        if (isPower) powerAnimator = animator else volumeAnimator = animator
        animator.start()
    }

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
                val previousAutoDock = currentSettings.autoDockToEdge
                currentSettings = settings
                applySettingsToOverlays(settings, volume, wakePadVisible, previousAutoDock)
                wakeSensorManager.refreshForSettings()
            }
        }
    }

    private fun applySettingsToOverlays(
        settings: VexaSettings,
        volume: VolumeState,
        wakePadVisible: Boolean,
        previousAutoDock: Boolean
    ) {
        applyVolumeOverlayAppearance(settings, volume, wakePadVisible)
        applyPowerOverlayAppearance(settings, wakePadVisible)

        if (!settings.autoDockToEdge && previousAutoDock) {
            mainHandler.removeCallbacks(volumeIdleRunnable)
            mainHandler.removeCallbacks(powerIdleRunnable)
            if (isVolumeDocked) expandOverlayFromEdge(isPower = false)
            if (isPowerDocked) expandOverlayFromEdge(isPower = true)
        } else if (settings.autoDockToEdge && settings.floatingVisible && !wakePadVisible) {
            if (!isVolumeDocked && !isVolumeDragging && !isVolumeAnimating) {
                scheduleIdleDock(isPower = false)
            }
            if (!isPowerDocked && !isPowerDragging && !isPowerAnimating && settings.powerButtonEnabled) {
                scheduleIdleDock(isPower = true)
            }
        }
    }

    private fun applyVolumeOverlayAppearance(
        settings: VexaSettings,
        volume: VolumeState,
        wakePadVisible: Boolean
    ) {
        val root = volumeRoot ?: return
        val container = volumeContainer ?: return
        val params = volumeParams ?: return
        val upBtn = volumeUpButton ?: return
        val downBtn = volumeDownButton ?: return
        val muteBtn = muteButton ?: return
        val progressBar = volumeProgressBar ?: return
        val handle = dragHandle ?: return
        val badge = volumeLevelBadge ?: return
        val disabledNotice = disabledNoticeText ?: return

        val shouldShow = settings.floatingVisible && !wakePadVisible &&
            (settings.volumeUpEnabled || settings.volumeDownEnabled || settings.muteButtonEnabled)
        root.visibility = if (shouldShow) View.VISIBLE else View.GONE
        if (!isVolumeDocked && !isVolumeAnimating) {
            root.alpha = settings.opacity
        }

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

        container.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(bgColor)
            cornerRadius = containerRadiusPx
            setStroke(dpToPx(1) + 1, ColorUtils.setAlphaComponent(accentColor, 130))
        }

        val btnSizePx = dpToPx(settings.buttonSizeDp)
        val btnRadiusPx = when (settings.buttonShape) {
            OverlayButtonShape.CIRCLE, OverlayButtonShape.PILL -> btnSizePx / 2f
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
        }
        muteBtn.visibility = if (settings.muteButtonEnabled) View.VISIBLE else View.GONE

        handle.imageTintList = ColorStateList.valueOf(ColorUtils.setAlphaComponent(onBgColor, 180))
        badge.setTextColor(onBgColor)
        badge.text = if (volume.isMuted) "MUTE" else "${volume.percentage}%"

        val anyVolVisible = settings.volumeUpEnabled || settings.volumeDownEnabled || settings.muteButtonEnabled
        disabledNotice.setTextColor(onBgColor)
        disabledNotice.visibility = if (anyVolVisible) View.GONE else View.VISIBLE

        if (!isVolumeDragging && !isVolumeDocked && !isVolumeAnimating) {
            val (targetX, targetY) = resolveVolumePosition(settings, btnSizePx)
            params.x = targetX
            params.y = targetY
            volumePreDockX = targetX
        }
        updateWindowLayoutSafe(root, params)
    }

    private fun applyPowerOverlayAppearance(settings: VexaSettings, wakePadVisible: Boolean) {
        val root = powerRoot ?: return
        val pwrBtn = powerButton ?: return
        val params = powerParams ?: return

        val shouldShow = settings.powerButtonEnabled && settings.floatingVisible && !wakePadVisible
        root.visibility = if (shouldShow) View.VISIBLE else View.GONE
        if (!isPowerDocked && !isPowerAnimating) {
            root.alpha = settings.opacity
        }

        val orbPx = dpToPx((settings.buttonSizeDp + 4).coerceAtLeast(52))
        val bgColor = settings.backgroundColorArgb.toInt()
        val powerAccent = Color.parseColor("#EF4444")

        pwrBtn.setImageResource(R.drawable.ic_overlay_power)
        pwrBtn.imageTintList = ColorStateList.valueOf(powerAccent)
        pwrBtn.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(ColorUtils.setAlphaComponent(bgColor, 232))
            setStroke(dpToPx(2), ColorUtils.setAlphaComponent(powerAccent, 210))
        }
        pwrBtn.layoutParams = FrameLayout.LayoutParams(orbPx, orbPx)

        if (!isPowerDragging && !isPowerDocked && !isPowerAnimating) {
            val (targetX, targetY) = resolveInitialPowerPosition(settings, orbPx)
            params.x = targetX
            params.y = targetY
            powerPreDockX = targetX
        }
        updateWindowLayoutSafe(root, params)
    }

    private fun resolveVolumePosition(settings: VexaSettings, btnSizePx: Int): Pair<Int, Int> {
        val (screenW, screenH) = getScreenBounds()
        val estWidth = btnSizePx + dpToPx(20)
        val estHeight = btnSizePx * 2 + dpToPx(110)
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
                val y = settings.overlayY.coerceIn(dpToPx(24), (screenH - estHeight).coerceAtLeast(0))
                x to y
            }
        }
    }

    private fun resolveInitialPowerPosition(
        settings: VexaSettings,
        orbPx: Int = dpToPx(settings.buttonSizeDp + 4)
    ): Pair<Int, Int> {
        val (screenW, screenH) = getScreenBounds()
        val margin = dpToPx(16)
        return if (settings.powerOverlayX >= 0 && settings.powerOverlayY >= 0) {
            settings.powerOverlayX.coerceIn(0, (screenW - orbPx).coerceAtLeast(0)) to
                settings.powerOverlayY.coerceIn(dpToPx(24), (screenH - orbPx - dpToPx(16)).coerceAtLeast(0))
        } else {
            (screenW - orbPx - margin).coerceAtLeast(0) to (screenH * 0.68f).roundToInt()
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

    private fun updateWindowLayoutSafe(view: View, params: WindowManager.LayoutParams) {
        if (view.isAttachedToWindow) {
            runCatching { windowManager.updateViewLayout(view, params) }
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
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val toggleIntent = PendingIntent.getService(
            this, 1,
            Intent(this, FloatingVolumeService::class.java).apply { action = ACTION_TOGGLE_VISIBILITY },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this, 2,
            Intent(this, FloatingVolumeService::class.java).apply { action = ACTION_STOP },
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
        removeOverlayViews()
        FloatingServiceStateHolder.update(isServiceRunning = false, isOverlayAttached = false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun removeOverlayViews() {
        mainHandler.removeCallbacks(volumeIdleRunnable)
        mainHandler.removeCallbacks(powerIdleRunnable)
        volumeAnimator?.cancel()
        powerAnimator?.cancel()

        volumeRoot?.let { root ->
            runCatching { if (root.isAttachedToWindow) windowManager.removeViewImmediate(root) }
        }
        powerRoot?.let { root ->
            runCatching { if (root.isAttachedToWindow) windowManager.removeViewImmediate(root) }
        }
        volumeRoot = null
        volumeParams = null
        powerRoot = null
        powerParams = null
        FloatingServiceStateHolder.update(isOverlayAttached = false)
    }

    private fun dpToPx(dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            resources.displayMetrics
        ).roundToInt()
    }

    override fun onDestroy() {
        wakeSensorManager.unregister()
        removeOverlayViews()
        serviceScope.cancel()
        FloatingServiceStateHolder.update(
            isServiceRunning = false,
            isOverlayAttached = false,
            isWakePadVisible = false
        )
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private class DraggableOverlayContainer(
        context: Context,
        private val touchSlop: Int,
        private val onDragStart: () -> Unit,
        private val onDragDelta: (Int, Int) -> Unit,
        private val onDragEnd: () -> Unit
    ) : LinearLayout(context) {

        private var downRawX = 0f
        private var downRawY = 0f
        private var lastRawX = 0f
        private var lastRawY = 0f
        private var dragging = false

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = ev.rawX
                    downRawY = ev.rawY
                    lastRawX = ev.rawX
                    lastRawY = ev.rawY
                    dragging = false
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging && (abs(ev.rawX - downRawX) > touchSlop || abs(ev.rawY - downRawY) > touchSlop)) {
                        dragging = true
                        onDragStart()
                        return true
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    dragging = false
                }
            }
            return super.onInterceptTouchEvent(ev)
        }

        @SuppressLint("ClickableViewAccessibility")
        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    lastRawX = event.rawX
                    lastRawY = event.rawY
                    dragging = false
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!dragging && (abs(event.rawX - downRawX) > touchSlop || abs(event.rawY - downRawY) > touchSlop)) {
                        dragging = true
                        onDragStart()
                    }
                    if (dragging) {
                        val dx = (event.rawX - lastRawX).roundToInt()
                        val dy = (event.rawY - lastRawY).roundToInt()
                        lastRawX = event.rawX
                        lastRawY = event.rawY
                        onDragDelta(dx, dy)
                    }
                    return true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (dragging) {
                        dragging = false
                        onDragEnd()
                    }
                    return true
                }
            }
            return super.onTouchEvent(event)
        }
    }
}
