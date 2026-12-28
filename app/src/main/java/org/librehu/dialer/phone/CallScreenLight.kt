package org.librehu.dialer.phone

import android.content.Context
import android.os.PowerManager

/**
 * Turns the screen on, and ends the screen saver, for an incoming call: the card and the call screen both show nothing
 * otherwise, and Telecom only rings.
 *
 * A wake lock, as Android's own SIM Toolkit app does from its service, and not `Activity.setTurnScreenOn`: that one does
 * nothing for the card, and nothing for a call screen that already exists in the background (Android's phone app has to
 * recreate its own for that).
 */
internal object CallScreenLight {
    /** About as long as a phone rings. The lock does not keep on a screen that is switched off by hand. */
    private const val RING_MS = 30_000L

    @Suppress("DEPRECATION")
    fun on(context: Context) {
        context
            .getSystemService(PowerManager::class.java)
            .newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP or PowerManager.ON_AFTER_RELEASE,
                "LibreHU:incoming-call",
            ).acquire(RING_MS)
    }
}
