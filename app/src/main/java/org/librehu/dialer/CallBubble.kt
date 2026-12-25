package org.librehu.dialer

import android.app.KeyguardManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.librehu.dialer.data.PhoneBook
import org.librehu.dialer.phone.Phone
import org.librehu.dialer.phone.PhoneCall
import org.librehu.dialer.ui.DialerColors
import org.librehu.dialer.ui.DialerPalette
import org.librehu.dialer.ui.IncomingCallCard
import org.librehu.dialer.ui.OngoingCallBar
import org.librehu.dialer.ui.OverlayTheme
import org.librehu.dialer.ui.OverlayWindow
import org.librehu.dialer.ui.PanelLayer
import org.librehu.dialer.ui.primaryCall

/**
 * Call over the other apps (navigation…) while the dialer is not on screen: a card for an incoming call (answer /
 * decline), then a small bar to drag anywhere while the call goes on. A touch elsewhere does not close them: the call
 * would ring on, or go on, with nothing on screen to answer or end it.
 */
object CallBubble {
    /** The overlay can show something for a call in this state. */
    fun wanted(
        context: Context,
        incoming: Boolean,
    ): Boolean =
        PanelLayer.canShow(context) &&
            if (incoming) DialerPreferences.incomingOverlay(context) else DialerPreferences.callBubble(context)

    /**
     * The lock screen is on and hides the overlay, whose window layer is below it ([PanelLayer]): a call has to ring on the
     * full call screen, which shows over the lock screen.
     */
    fun behindLockScreen(context: Context): Boolean =
        !PanelLayer.overLockScreen(context) && context.getSystemService(KeyguardManager::class.java).isKeyguardLocked

    fun show(
        context: Context,
        incoming: Boolean = false,
    ) {
        if (!wanted(context, incoming)) return
        runCatching { context.startService(Intent(context, CallBubbleService::class.java)) }
    }

    fun hide(context: Context) {
        runCatching { context.stopService(Intent(context, CallBubbleService::class.java)) }
    }
}

/** Follows the calls; stops by itself when no call is left or the dialer comes on screen. */
class CallBubbleService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var call by mutableStateOf<PhoneCall?>(null)
    private var name by mutableStateOf("")
    private var muted by mutableStateOf(false)

    /** What the window shows: true for the incoming call card, false for the ongoing call bar, null before both. */
    private var incoming: Boolean? = null

    // Colours of the launcher theme, even when the dialer screen never opened since boot.
    private val theme by lazy { ThemeFollower(this) { dark, accent -> DialerColors.palette = DialerPalette.fromLauncher(dark, accent) } }

    private val window by lazy {
        val phone = Phone.get(this)
        OverlayWindow(this, "call") {
            val c = call ?: return@OverlayWindow
            OverlayTheme(DialerColors.palette.dark, DialerColors.palette.accent) {
                if (c.status.incoming) {
                    IncomingCallCard(c, name, onOpen = ::openCallScreen, onDecline = { phone.reject(c) }, onAnswer = { phone.answer(c) })
                } else {
                    OngoingCallBar(c, name, muted, onOpen = ::openCallScreen, onMute = phone::setMuted, onEnd = { phone.hangup(c) })
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        theme.start()
        val phone = Phone.get(this)
        scope.launch {
            combine(phone.calls, phone.link) { calls, link -> calls to link }.collect { (calls, link) ->
                val c = primaryCall(calls)
                if (c == null || MainActivity.visible) stopSelf() else follow(c, link.micMuted)
            }
        }
    }

    private fun follow(
        c: PhoneCall,
        micMuted: Boolean,
    ) {
        if (c.number != call?.number || c.name.isNotBlank()) name = c.name
        if (name.isBlank() && c.number != call?.number) {
            scope.launch {
                val found = withContext(Dispatchers.IO) { PhoneBook.lookupName(this@CallBubbleService, c.number) }
                if (call?.number == c.number) name = found
            }
        }
        call = c
        muted = micMuted
        if (c.status.incoming == incoming) return
        incoming = c.status.incoming
        // The card and the bar have their own switch in the settings.
        if (!CallBubble.wanted(this, c.status.incoming)) return window.hide()
        window.movable = !c.status.incoming
        if (!window.show {}) stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        theme.stop()
        window.close()
        super.onDestroy()
    }

    private fun openCallScreen() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_SHOW_CALL, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
    }
}
