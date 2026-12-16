package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.biometric.BiometricAuthManager
import com.example.permissions.PermissionActionType
import com.example.permissions.PermissionManager
import com.example.ui.screens.AboutVexaScreen
import com.example.ui.screens.AppearanceScreen
import com.example.ui.screens.BiometricScreen
import com.example.ui.screens.CompatibilityScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PermissionsScreen
import com.example.ui.screens.VolumeSettingsScreen
import com.example.ui.theme.VexaControlTheme

object VexaRoutes {
    const val HOME = "home"
    const val VOLUME = "volume_settings"
    const val BIOMETRIC = "biometric"
    const val PERMISSIONS = "permissions"
    const val APPEARANCE = "appearance"
    const val COMPATIBILITY = "compatibility"
    const val ABOUT = "about"
}

private data class TopLevelNavItem(
    val route: String,
    val labelRes: Int,
    val icon: ImageVector,
    val testTag: String
)

private val primaryNavItems = listOf(
    TopLevelNavItem(VexaRoutes.HOME, R.string.nav_home, Icons.Rounded.Home, "nav_home"),
    TopLevelNavItem(VexaRoutes.VOLUME, R.string.nav_volume, Icons.AutoMirrored.Rounded.VolumeUp, "nav_volume"),
    TopLevelNavItem(VexaRoutes.BIOMETRIC, R.string.nav_biometric, Icons.Rounded.Fingerprint, "nav_biometric"),
    TopLevelNavItem(VexaRoutes.PERMISSIONS, R.string.nav_permissions, Icons.Rounded.Security, "nav_permissions"),
    TopLevelNavItem(VexaRoutes.APPEARANCE, R.string.nav_appearance, Icons.Rounded.Palette, "nav_appearance")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VexaApp(
    activity: FragmentActivity?,
    viewModel: VexaViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: VexaRoutes.HOME

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = {
            viewModel.refreshSystemDiagnostics()
        }
    )

    // Automatically recheck permissions & biometric state whenever user returns from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSystemDiagnostics()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val isSecondaryRoute = currentRoute == VexaRoutes.COMPATIBILITY || currentRoute == VexaRoutes.ABOUT
    val topBarTitle = when (currentRoute) {
        VexaRoutes.HOME -> "VEXA Control"
        VexaRoutes.VOLUME -> "Floating Volume"
        VexaRoutes.BIOMETRIC -> "Fingerprint Auth"
        VexaRoutes.PERMISSIONS -> "Permission Center"
        VexaRoutes.APPEARANCE -> "Appearance Studio"
        VexaRoutes.COMPATIBILITY -> "System Compatibility"
        VexaRoutes.ABOUT -> "About VEXA"
        else -> "VEXA Control"
    }

    VexaControlTheme(themeMode = uiState.settings.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 680.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.navigationBars,
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = topBarTitle,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            if (isSecondaryRoute) {
                                IconButton(
                                    onClick = { navController.popBackStack() },
                                    modifier = Modifier.testTag("top_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "Navigate back",
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        },
                        actions = {
                            if (currentRoute != VexaRoutes.COMPATIBILITY) {
                                IconButton(
                                    onClick = { navController.navigate(VexaRoutes.COMPATIBILITY) },
                                    modifier = Modifier.testTag("top_compatibility_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Devices,
                                        contentDescription = stringResource(R.string.nav_compatibility),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            if (currentRoute != VexaRoutes.ABOUT) {
                                IconButton(
                                    onClick = { navController.navigate(VexaRoutes.ABOUT) },
                                    modifier = Modifier.testTag("top_about_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = stringResource(R.string.nav_about),
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 4.dp
                        ) {
                            primaryNavItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = stringResource(item.labelRes),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(item.labelRes),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            primaryNavItems.forEach { item ->
                                val selected = currentRoute == item.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(item.route) },
                                    icon = {
                                        Icon(
                                            imageVector = item.icon,
                                            contentDescription = stringResource(item.labelRes),
                                            modifier = Modifier.size(22.dp)
                                        )
                                    },
                                    label = { Text(stringResource(item.labelRes)) },
                                    modifier = Modifier.testTag(item.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 840.dp)
                        ) {
                            NavHost(
                                navController = navController,
                                startDestination = VexaRoutes.HOME
                            ) {
                                composable(VexaRoutes.HOME) {
                                    HomeScreen(
                                        uiState = uiState,
                                        onStartFloating = {
                                            viewModel.startFloatingService {
                                                PermissionManager.openOverlaySettings(context)
                                            }
                                        },
                                        onStopFloating = viewModel::stopFloatingService,
                                        onToggleVisibility = viewModel::toggleFloatingVisibility,
                                        onLaunchWakePad = viewModel::launchWakePad,
                                        onVolumeUp = viewModel::volumeUp,
                                        onVolumeDown = viewModel::volumeDown,
                                        onSetVolume = viewModel::setVolumeLevel,
                                        onNavigateToVolumeSettings = { navigateTopLevel(VexaRoutes.VOLUME) },
                                        onNavigateToBiometric = { navigateTopLevel(VexaRoutes.BIOMETRIC) },
                                        onNavigateToPermissions = { navigateTopLevel(VexaRoutes.PERMISSIONS) },
                                        onNavigateToAppearance = { navigateTopLevel(VexaRoutes.APPEARANCE) },
                                        onNavigateToCompatibility = { navController.navigate(VexaRoutes.COMPATIBILITY) },
                                        onNavigateToAbout = { navController.navigate(VexaRoutes.ABOUT) },
                                        onDismissBanner = viewModel::clearBanner
                                    )
                                }

                                composable(VexaRoutes.VOLUME) {
                                    VolumeSettingsScreen(
                                        uiState = uiState,
                                        onStartService = {
                                            viewModel.startFloatingService {
                                                PermissionManager.openOverlaySettings(context)
                                            }
                                        },
                                        onStopService = viewModel::stopFloatingService,
                                        onToggleVisible = viewModel::toggleFloatingVisibility,
                                        onTestVolumeUp = viewModel::volumeUp,
                                        onTestVolumeDown = viewModel::volumeDown,
                                        onTestMute = viewModel::toggleMute,
                                        onTestPowerAction = {
                                            viewModel.triggerConfiguredPowerAction {
                                                PermissionManager.openAccessibilitySettings(context)
                                            }
                                        },
                                        onTestPowerLock = {
                                            viewModel.triggerLockScreen {
                                                PermissionManager.openAccessibilitySettings(context)
                                            }
                                        },
                                        onLaunchWakePad = viewModel::launchWakePad,
                                        onOpenPowerMenu = {
                                            viewModel.triggerPowerMenu {
                                                PermissionManager.openAccessibilitySettings(context)
                                            }
                                        },
                                        onOpenAccessibilitySettings = {
                                            PermissionManager.openAccessibilitySettings(context)
                                        },
                                        onOpenAppDetailsSettings = {
                                            PermissionManager.openAppDetailsSettings(context)
                                        },
                                        onOpenDisplayWakeSettings = {
                                            PermissionManager.openDisplayWakeSettings(context)
                                        },
                                        onPositionPresetSelected = viewModel::updatePositionPreset,
                                        onVolumeUpEnabledChange = viewModel::updateVolumeUpEnabled,
                                        onVolumeDownEnabledChange = viewModel::updateVolumeDownEnabled,
                                        onMuteButtonEnabledChange = viewModel::updateMuteButtonEnabled,
                                        onPowerButtonEnabledChange = viewModel::updatePowerButtonEnabled,
                                        onPowerActionModeChange = viewModel::updatePowerActionMode,
                                        onWakeOrbPositionChange = viewModel::updateWakeOrbPositionPercent,
                                        onWakeOrbSizeChange = viewModel::updateWakeOrbSizeDp,
                                        onRequireBiometricOnWakeOrbChange = viewModel::updateRequireBiometricOnWakeOrb,
                                        onWaveToWakeChange = viewModel::updateWaveToWakeEnabled,
                                        onLiftShakeToWakeChange = viewModel::updateLiftShakeToWakeEnabled,
                                        onAutoDockToEdgeChange = viewModel::updateAutoDockToEdge,
                                        onSnapToEdgeChange = viewModel::updateSnapToEdge,
                                        onShowSystemUiChange = viewModel::updateShowSystemVolumeUi,
                                        onHapticChange = viewModel::updateHapticFeedbackEnabled,
                                        onButtonSizeChange = viewModel::updateButtonSize,
                                        onOpacityChange = viewModel::updateOpacity
                                    )
                                }

                                composable(VexaRoutes.BIOMETRIC) {
                                    BiometricScreen(
                                        capabilities = uiState.biometricCapabilities,
                                        authResult = uiState.biometricResult,
                                        allowDeviceCredentialFallback = uiState.allowDeviceCredentialFallback,
                                        onToggleCredentialFallback = viewModel::setAllowCredentialFallback,
                                        onLaunchBiometricPrompt = {
                                            activity?.let { viewModel.launchBiometricPrompt(it) }
                                        },
                                        onOpenEnrollSettings = {
                                            context.startActivity(BiometricAuthManager.createEnrollSettingsIntent(context))
                                        },
                                        onResetResult = viewModel::resetBiometricResult
                                    )
                                }

                                composable(VexaRoutes.PERMISSIONS) {
                                    PermissionsScreen(
                                        snapshot = uiState.permissions,
                                        onRefresh = viewModel::refreshSystemDiagnostics,
                                        onPermissionAction = { action ->
                                            when (action) {
                                                PermissionActionType.OVERLAY_SETTINGS ->
                                                    PermissionManager.openOverlaySettings(context)
                                                PermissionActionType.REQUEST_NOTIFICATION_RUNTIME -> {
                                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                                    } else {
                                                        PermissionManager.openNotificationSettings(context)
                                                    }
                                                }
                                                PermissionActionType.NOTIFICATION_SETTINGS ->
                                                    PermissionManager.openNotificationSettings(context)
                                                PermissionActionType.ACCESSIBILITY_SETTINGS ->
                                                    PermissionManager.openAccessibilitySettings(context)
                                                PermissionActionType.BIOMETRIC_SETTINGS ->
                                                    context.startActivity(BiometricAuthManager.createEnrollSettingsIntent(context))
                                                PermissionActionType.APP_DETAILS_SETTINGS ->
                                                    PermissionManager.openAppDetailsSettings(context)
                                                PermissionActionType.NONE -> Unit
                                            }
                                        }
                                    )
                                }

                                composable(VexaRoutes.APPEARANCE) {
                                    AppearanceScreen(
                                        uiState = uiState,
                                        onTestVolumeUp = viewModel::volumeUp,
                                        onTestVolumeDown = viewModel::volumeDown,
                                        onTestMute = viewModel::toggleMute,
                                        onTestPower = {
                                            viewModel.triggerConfiguredPowerAction {
                                                PermissionManager.openAccessibilitySettings(context)
                                            }
                                        },
                                        onThemeModeChange = viewModel::updateThemeMode,
                                        onButtonColorChange = viewModel::updateButtonColor,
                                        onBackgroundColorChange = viewModel::updateBackgroundColor,
                                        onButtonShapeChange = viewModel::updateButtonShape,
                                        onBorderRadiusChange = viewModel::updateBorderRadius,
                                        onIconStyleChange = viewModel::updateIconStyle,
                                        onButtonSizeChange = viewModel::updateButtonSize,
                                        onOpacityChange = viewModel::updateOpacity,
                                        onAnimationsChange = viewModel::updateAnimationsEnabled,
                                        onFloatingVisibleChange = { viewModel.toggleFloatingVisibility() },
                                        onResetDefaults = viewModel::resetAppearanceDefaults
                                    )
                                }

                                composable(VexaRoutes.COMPATIBILITY) {
                                    CompatibilityScreen(
                                        report = uiState.compatibilityReport,
                                        onOpenBatterySettings = {
                                            PermissionManager.openBatteryOptimizationSettings(context)
                                        }
                                    )
                                }

                                composable(VexaRoutes.ABOUT) {
                                    AboutVexaScreen()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
