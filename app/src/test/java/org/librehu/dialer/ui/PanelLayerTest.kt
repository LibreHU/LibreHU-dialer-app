package org.librehu.dialer.ui

import android.app.KeyguardManager
import android.content.Context
import android.view.View
import android.view.WindowManager
import androidx.compose.material3.Text
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.librehu.dialer.CallBubble
import org.librehu.dialer.DialerPreferences
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowSettings
import org.robolectric.shadows.ShadowWindowManagerImpl

/** The call card and the call controls: which window layer they take, and what happens when the layer goes away. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w1280dp-h720dp-land-mdpi")
class PanelLayerTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val window = OverlayWindow(context, "test") { Text("call") }

    /** Windows of the panel on the screen: usual type (2038) or above the lock screen (2032). */
    private fun panels(): List<WindowManager.LayoutParams> =
        Shadow
            .extract<ShadowWindowManagerImpl>(context.getSystemService(WindowManager::class.java))
            .views
            .map { it.layoutParams as WindowManager.LayoutParams to it }
            .filter { (lp, view) -> lp.title == "LibreHU test" && view.visibility == View.VISIBLE }
            .map { it.first }

    private fun connect() = PanelLayer.connected(Robolectric.setupService(PanelLayerService::class.java))

    @Before
    fun allowed() = ShadowSettings.setCanDrawOverlays(true)

    @After
    fun clean() {
        window.close()
        PanelLayer.disconnected()
    }

    @Test
    fun `without the accessibility service the panel keeps the usual layer`() {
        assertTrue(window.show {})
        assertEquals(listOf(USUAL), panels().map { it.type })
    }

    @Test
    fun `with the accessibility service the panel is above the lock screen`() {
        connect()
        assertTrue(window.show {})
        assertEquals(listOf(TOP), panels().map { it.type })
    }

    @Test
    fun `option off, the panel keeps the usual layer`() {
        connect()
        DialerPreferences.setOverLockScreen(context, false)
        assertTrue(window.show {})
        assertEquals(listOf(USUAL), panels().map { it.type })
    }

    @Test
    fun `a panel on screen follows the layer, at the place where it was moved`() {
        window.show {
            x = 40
            y = 90
        }
        connect()
        assertEquals(listOf(Triple(TOP, 40, 90)), panels().map { Triple(it.type, it.x, it.y) })
        PanelLayer.disconnected()
        assertEquals(listOf(Triple(USUAL, 40, 90)), panels().map { Triple(it.type, it.x, it.y) })
        assertTrue(window.visible)
    }

    @Test
    fun `a hidden panel does not come back with the layer`() {
        window.show {}
        window.hide()
        connect()
        assertEquals(emptyList<Int>(), panels().map { it.type })
        window.show {}
        assertEquals(listOf(TOP), panels().map { it.type })
    }

    @Test
    fun `a closed panel leaves no window and does not come back`() {
        connect()
        window.show {}
        window.close()
        PanelLayer.disconnected()
        connect()
        assertEquals(emptyList<Int>(), panels().map { it.type })
    }

    @Test
    fun `the accessibility service is enough to show a call`() {
        ShadowSettings.setCanDrawOverlays(false)
        assertFalse(CallBubble.wanted(context, incoming = true))
        connect()
        assertTrue(CallBubble.wanted(context, incoming = true))
    }

    @Test
    fun `a call rings on the full screen when the lock screen would hide the card`() {
        assertFalse(CallBubble.behindLockScreen(context))
        shadowOf(context.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)
        assertTrue(CallBubble.behindLockScreen(context))
        connect()
        assertFalse(CallBubble.behindLockScreen(context))
        DialerPreferences.setOverLockScreen(context, false)
        assertTrue(CallBubble.behindLockScreen(context))
    }

    private companion object {
        const val USUAL = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        const val TOP = WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
    }
}
