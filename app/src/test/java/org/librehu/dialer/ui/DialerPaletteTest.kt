package org.librehu.dialer.ui

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The text on the launcher's colour is readable, whatever that colour and the mode. */
class DialerPaletteTest {
    @Test
    fun textOnTheAccentIsReadable() {
        val colours =
            listOf(0xFFB71C1C, 0xFF1A237E, 0xFF000000, 0xFFFFFFFF, 0xFFFFFF00, 0xFFFDD663, 0xFFE8710A, 0xFF188038, 0xFF9334E6, 0xFF808080)
        for (dark in listOf(true, false)) {
            for (argb in colours) {
                val p = DialerPalette.fromLauncher(dark, argb.toInt())
                val c = contrast(p.onAccent, p.accent)
                assertTrue("${"%08X".format(argb)} dark=$dark: $c", c >= 4f)
            }
        }
    }

    @Test
    fun theDefaultColoursDoNotChange() {
        assertEquals(Color(0xFF202124), DialerPalette.fromLauncher(true, 0).onAccent)
        assertEquals(Color.White, DialerPalette.fromLauncher(false, 0).onAccent)
    }
}
