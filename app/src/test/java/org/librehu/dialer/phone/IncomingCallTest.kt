package org.librehu.dialer.phone

import android.app.Application
import android.app.KeyguardManager
import android.content.Intent
import android.os.Looper
import android.os.PowerManager
import android.telecom.Call
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.librehu.dialer.CallBubbleService
import org.librehu.dialer.DialerPreferences
import org.librehu.dialer.MainActivity
import org.librehu.dialer.ui.PanelLayer
import org.librehu.dialer.ui.PanelLayerService
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadow.api.Shadow
import org.robolectric.shadows.ShadowPowerManager
import org.robolectric.shadows.ShadowSettings
import org.robolectric.util.ReflectionHelpers
import java.util.concurrent.CopyOnWriteArrayList

/** What an incoming call brings on screen: over the apps, on the lock screen, with the screen off. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class IncomingCallTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val backend = FakeBackend()
    private val watcher = Robolectric.buildService(CallWatcherService::class.java)

    @Before
    fun start() {
        ShadowSettings.setCanDrawOverlays(true)
        ReflectionHelpers.setStaticField(Phone::class.java, "instance", backend)
        watcher.create()
        idle()
    }

    @After
    fun stop() {
        watcher.destroy()
        PanelLayer.disconnected()
        TelecomCalls.clear()
        ReflectionHelpers.setStaticField(Phone::class.java, "instance", null)
    }

    @Test
    fun `over the apps the card shows`() {
        ring()
        assertEquals(CARD, shown())
    }

    @Test
    fun `on the lock screen the call screen opens`() {
        lock()
        ring()
        assertEquals(SCREEN, shown())
    }

    @Test
    fun `on the lock screen the call screen opens even when calls do not open it`() {
        DialerPreferences.setOpenOnCall(app, false)
        lock()
        ring()
        assertEquals(SCREEN, shown())
    }

    @Test
    fun `above the lock screen the card shows`() {
        PanelLayer.connected(Robolectric.setupService(PanelLayerService::class.java))
        lock()
        ring()
        assertEquals(CARD, shown())
    }

    @Test
    fun `with every way to show a call off, nothing shows and the screen stays off`() {
        DialerPreferences.setOpenOnCall(app, false)
        DialerPreferences.setIncomingOverlay(app, false)
        DialerPreferences.setCallBubble(app, false)
        lock()
        ring()
        assertEquals(NOTHING, shown())
        assertNull(ShadowPowerManager.getLatestWakeLock())
    }

    @Test
    fun `an incoming call lights the screen, once`() {
        ring()
        assertLit()
        ShadowPowerManager.clearWakeLocks()
        backend.calls.value = listOf(PhoneCall("1", "0100000000", name = "Name found", status = CallStatus.RINGING))
        idle()
        assertNull(ShadowPowerManager.getLatestWakeLock())
    }

    @Test
    fun `an outgoing call leaves the screen as it is`() {
        backend.calls.value = listOf(PhoneCall("1", "0100000000", status = CallStatus.DIALING))
        idle()
        assertNull(ShadowPowerManager.getLatestWakeLock())
    }

    @Test
    fun `a Telecom call lights the screen when it rings, not when it is dialled`() {
        val service = Robolectric.buildService(DialerInCallService::class.java).create().get()
        service.onCallAdded(telecomCall(Call.STATE_DIALING))
        assertNull(ShadowPowerManager.getLatestWakeLock())
        service.onCallAdded(telecomCall(Call.STATE_RINGING))
        assertLit()
    }

    private fun lock() = shadowOf(app.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(true)

    private fun ring() {
        backend.calls.value = listOf(PhoneCall("1", "0100000000", status = CallStatus.RINGING))
        idle()
    }

    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    /** The first thing the watcher started for the call. */
    private fun shown(): String {
        val activity: Intent? = shadowOf(app).nextStartedActivity
        val service: Intent? = shadowOf(app).nextStartedService
        if (activity != null) {
            assertNull("card as well as the call screen", service)
            assertEquals(MainActivity::class.java.name, activity.component?.className)
            assertTrue(activity.getBooleanExtra(MainActivity.EXTRA_SHOW_CALL, false))
            return SCREEN
        }
        return if (service?.component?.className == CallBubbleService::class.java.name) CARD else NOTHING
    }

    /** A lock that turns the screen on, and that Android releases by itself. */
    private fun assertLit() {
        val lock = ShadowPowerManager.getLatestWakeLock()
        assertNotNull("the screen stays off", lock)
        val flags = ReflectionHelpers.getField<Int>(lock, "mFlags")
        @Suppress("DEPRECATION")
        assertTrue(flags and PowerManager.ACQUIRE_CAUSES_WAKEUP != 0)
        assertTrue(lock.isHeld)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMinutes(2))
        assertTrue("held for ever", !lock.isHeld)
    }

    private fun telecomCall(state: Int): Call =
        Shadow.newInstanceOf(Call::class.java).also {
            ReflectionHelpers.setField(it, "mState", state)
            ReflectionHelpers.setField(it, "mCallbackRecords", CopyOnWriteArrayList<Any>())
        }

    private class FakeBackend : PhoneBackend {
        override val link = MutableStateFlow(PhoneLink(available = true, connected = true))
        override val calls = MutableStateFlow<List<PhoneCall>>(emptyList())
        override val features = PhoneFeatures()

        override fun start() = Unit

        override fun stop() = Unit

        override fun dial(number: String) = false

        override fun answer(call: PhoneCall) = false

        override fun reject(call: PhoneCall) = false

        override fun hangup(call: PhoneCall) = false

        override fun dtmf(key: Char) = false

        override fun setMuted(muted: Boolean) = false
    }

    private companion object {
        const val CARD = "card"
        const val SCREEN = "call screen"
        const val NOTHING = "nothing"
    }
}
