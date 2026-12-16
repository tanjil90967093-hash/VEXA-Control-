package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.biometric.BiometricAuthManager
import com.example.compatibility.DeviceCompatibilityAnalyzer
import com.example.data.OverlayButtonShape
import com.example.data.PowerActionMode
import com.example.data.SettingsRepository
import com.example.data.ThemeMode
import com.example.permissions.PermissionManager
import com.example.permissions.PermissionState
import com.example.ui.VexaApp
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class VexaControlRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `settings repository persists and restores customization preferences`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = SettingsRepository(context)

        repo.updateThemeMode(ThemeMode.LIGHT)
        repo.updateButtonSize(64)
        repo.updateOpacity(0.75f)
        repo.updateButtonShape(OverlayButtonShape.PILL)
        repo.updateMuteButtonEnabled(false)
        repo.updatePowerButtonEnabled(false)
        repo.updatePowerActionMode(PowerActionMode.LOCK_SCREEN)
        repo.updateWakeOrbPositionPercent(76)
        repo.updateWakeOrbSizeDp(84)
        repo.updateWaveToWakeEnabled(true)
        repo.updateAutoDockToEdge(false)
        repo.updateSnapToEdge(true)
        repo.updateOverlayPosition(120, 480)
        repo.updatePowerOverlayPosition(210, 620)

        val updated = repo.settingsFlow.first()
        assertEquals(ThemeMode.LIGHT, updated.themeMode)
        assertEquals(64, updated.buttonSizeDp)
        assertEquals(0.75f, updated.opacity, 0.01f)
        assertEquals(OverlayButtonShape.PILL, updated.buttonShape)
        assertFalse(updated.muteButtonEnabled)
        assertFalse(updated.powerButtonEnabled)
        assertEquals(PowerActionMode.LOCK_SCREEN, updated.powerActionMode)
        assertEquals(76, updated.wakeOrbPositionPercent)
        assertEquals(84, updated.wakeOrbSizeDp)
        assertTrue(updated.waveToWakeEnabled)
        assertFalse(updated.autoDockToEdge)
        assertTrue(updated.snapToEdge)
        assertEquals(120, updated.overlayX)
        assertEquals(480, updated.overlayY)
        assertEquals(210, updated.powerOverlayX)
        assertEquals(620, updated.powerOverlayY)

        repo.resetToDefaults()
        val reset = repo.settingsFlow.first()
        assertEquals(ThemeMode.DARK, reset.themeMode)
        assertEquals(52, reset.buttonSizeDp)
        assertTrue(reset.muteButtonEnabled)
        assertTrue(reset.autoDockToEdge)
    }

    @Test
    fun `permission manager reports accurate states and excluded privacy permissions`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = PermissionManager.inspect(context, hapticEnabled = false, powerButtonEnabled = true)

        val overlayItem = snapshot.items.first { it.id == "overlay" }
        assertEquals(PermissionState.DENIED, overlayItem.state)

        val accessibilityItem = snapshot.items.first { it.id == "accessibility" }
        assertEquals(PermissionState.DENIED, accessibilityItem.state)

        val vibrateItem = snapshot.items.first { it.id == "vibrate" }
        assertEquals(PermissionState.NOT_REQUIRED, vibrateItem.state)

        assertTrue(snapshot.excludedPermissions.any { it.first.contains("Contacts") })
        assertFalse(snapshot.overlayGranted)
    }

    @Test
    fun `compatibility analyzer and biometric inspector run safely on API 36`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val compat = DeviceCompatibilityAnalyzer.analyze(context)
        val bio = BiometricAuthManager.inspectCapabilities(context)

        assertTrue(compat.isAndroid12OrHigher)
        assertTrue(compat.supportedAndroidMatrix.any { it.isCurrentDevice })
        assertTrue(bio.statusSummary.isNotBlank())
    }

    @Test
    fun `compose navigation switches cleanly between core VEXA screens`() {
        composeTestRule.setContent {
            VexaApp(activity = null)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_screen_list").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("VEXA Control").onFirst().assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_permissions").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("permissions_screen").assertIsDisplayed()

        composeTestRule.onNodeWithTag("nav_appearance").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("appearance_screen").assertIsDisplayed()
    }
}
