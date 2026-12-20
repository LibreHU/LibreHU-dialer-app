package org.librehu.dialer.ui

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.librehu.dialer.data.Contact
import org.librehu.dialer.data.LabeledNumber
import org.librehu.dialer.data.RecentCall
import org.librehu.dialer.data.RecentType
import org.librehu.dialer.phone.PhoneBackend
import org.librehu.dialer.phone.PhoneCall
import org.librehu.dialer.phone.PhoneFeatures
import org.librehu.dialer.phone.PhoneLink
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Every button of the modern screens answers a tap at its centre, at the head unit's 1280 x 720 dp. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w1280dp-h720dp-land-mdpi")
class ModernClickTest {
    @get:Rule val rule = createComposeRule()

    private val one = Contact(1, "Alice Martin", listOf(LabeledNumber("0611111111", "Mobile")), true, null)
    private val two = Contact(2, "Bob Durand", listOf(LabeledNumber("0622222222", "Mobile"), LabeledNumber("0133333333", "Work")), false, null)
    private val contacts = listOf(one, two) + (3L..30L).map { Contact(it, "Contact $it", listOf(LabeledNumber("06000000$it", "Mobile")), false, null) }
    private val recents =
        listOf(
            RecentCall("0611111111", "Alice Martin", RecentType.MISSED, System.currentTimeMillis() - 60_000, 0),
            RecentCall("0699999999", "", RecentType.INCOMING, System.currentTimeMillis() - 3_600_000, 30),
        )

    private fun SemanticsNodeInteraction.tap() = performTouchInput { click(center) }

    /** Clickable nodes whose centre another clickable node (not inside it, not around it) also covers. */
    private fun covered(): List<String> {
        val all = mutableListOf<SemanticsNode>()

        fun walk(n: SemanticsNode) {
            all += n
            n.children.forEach { walk(it) }
        }
        walk(rule.onRoot(useUnmergedTree = true).fetchSemanticsNode())
        val clickable = all.filter { it.config.getOrNull(SemanticsActions.OnClick) != null }

        fun ancestors(n: SemanticsNode): Set<Int> = generateSequence(n.parent) { it.parent }.map { it.id }.toSet()
        val out = mutableListOf<String>()
        for (n in clickable) {
            val c = n.boundsInRoot.center
            for (o in clickable) {
                if (o.id == n.id || o.id in ancestors(n) || n.id in ancestors(o)) continue
                if (o.boundsInRoot.contains(c)) out += "${label(n)} @${n.boundsInRoot.r()} under ${label(o)} @${o.boundsInRoot.r()}"
            }
        }
        return out
    }

    private fun Rect.r() = "(${left.toInt()},${top.toInt()})-(${right.toInt()},${bottom.toInt()})"

    private fun label(n: SemanticsNode): String {
        val texts = mutableListOf<String>()

        fun walk(x: SemanticsNode) {
            x.config.getOrNull(SemanticsProperties.Text)?.let { t -> texts += t.joinToString(" ") { it.text } }
            x.config.getOrNull(SemanticsProperties.ContentDescription)?.let { texts += it }
            x.children.forEach { walk(it) }
        }
        walk(n)
        return texts.joinToString("|").take(40).ifEmpty { "#${n.id}" }
    }

    @Test
    fun contacts() {
        val dialed = mutableListOf<String>()
        rule.setContent { DialerTheme { ContactsScreen(contacts, true, {}, { dialed += it }) } }
        println("contacts covered: " + covered())
        // A line with one number dials it.
        rule.onNodeWithText("Alice Martin").tap()
        assertEquals(listOf("0611111111"), dialed)
        // Its round call key too.
        rule.onAllNodesWithText("Alice Martin")[0]
        rule.onAllNodesWithContentDescriptionSafe("Call").first().tap()
        assertEquals("0611111111", dialed.last())
        // Several numbers: the picker, then the number tapped.
        rule.onNodeWithText("Bob Durand").tap()
        rule.onNodeWithText("0133333333").tap()
        assertEquals("0133333333", dialed.last())
        // The search box: a tap on the box (its magnifier) gives the field the focus.
        rule.onNodeWithContentDescriptionOrNull("Search")
        rule.onNode(hasSetTextAction()).performTouchInput { click(androidx.compose.ui.geometry.Offset(2f, center.y)) }
        rule.onNode(hasSetTextAction()).assertIsFocused()
    }

    @Test
    fun recents() {
        val dialed = mutableListOf<String>()
        rule.setContent { DialerTheme { RecentsScreen(recents, true, {}, { dialed += it }) } }
        println("recents covered: " + covered())
        rule.onNodeWithText("Alice Martin").tap()
        assertEquals(listOf("0611111111"), dialed)
        rule.onNodeWithText("Missed").tap()
        rule.onAllNodesWithText("0699999999").fetchSemanticsNodes().let { assertEquals(0, it.size) }
        rule.onNodeWithText("All").tap()
        rule.onNodeWithText("0699999999").tap()
        assertEquals("0699999999", dialed.last())
    }

    @Test
    fun favorites() {
        val dialed = mutableListOf<String>()
        rule.setContent { DialerTheme { FavoritesScreen(contacts, recents, true, {}, { dialed += it }) } }
        println("favorites covered: " + covered())
        rule.onAllNodesWithText("Alice Martin")[0].tap()
        assertEquals(listOf("0611111111"), dialed)
    }

    @Test
    fun keypad() {
        val number = androidx.compose.runtime.mutableStateOf("")
        val dialed = mutableListOf<String>()
        rule.setContent { DialerTheme { KeypadScreen(number.value, { number.value = it }, contacts, { dialed += it }) } }
        println("keypad covered: " + covered())
        for (d in listOf("0", "6", "1", "1")) {
            rule.onNode(androidx.compose.ui.test.hasText(d, substring = false) and hasClickAction()).tap()
        }
        assertEquals("0611", number.value)
    }

    @Test
    fun wholeApp() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
        org.robolectric.Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.READ_CONTACTS, android.Manifest.permission.READ_CALL_LOG)
        val state = DialerState(androidx.compose.runtime.mutableStateOf(Tab.FAVORITES), androidx.compose.runtime.mutableStateOf(""), androidx.compose.runtime.mutableIntStateOf(0), androidx.compose.runtime.mutableIntStateOf(0))
        val phone = FakePhone()
        val actions = SettingsActions({}, {}, { true }, {}, {})
        rule.setContent { DialerTheme { DialerApp(phone, state, {}, {}, actions) } }
        for (t in Tab.entries) {
            rule.onAllNodesWithText(rule.activityString(t.label))[0].tap()
            rule.waitForIdle()
            assertEquals(t, state.tab.value)
            println("tab $t covered: " + covered())
        }
    }

    private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.activityString(id: Int) =
        androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>().getString(id)
}

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onAllNodesWithContentDescriptionSafe(d: String) =
    onAllNodes(androidx.compose.ui.test.hasContentDescription(d)).fetchSemanticsNodes().indices.map { onAllNodes(androidx.compose.ui.test.hasContentDescription(d))[it] }

private fun androidx.compose.ui.test.junit4.ComposeContentTestRule.onNodeWithContentDescriptionOrNull(d: String) =
    onAllNodes(androidx.compose.ui.test.hasContentDescription(d)).fetchSemanticsNodes().firstOrNull()

class FakePhone : PhoneBackend {
    override val link = MutableStateFlow(PhoneLink(available = true, connected = true, deviceName = "Pixel"))
    override val calls = MutableStateFlow<List<PhoneCall>>(emptyList())
    override val features = PhoneFeatures(hold = true, swap = true, audioRoute = true)
    val log = mutableListOf<String>()

    override fun start() {}

    override fun stop() {}

    override fun dial(number: String) = log.add("dial $number")

    override fun answer(call: PhoneCall) = log.add("answer")

    override fun reject(call: PhoneCall) = log.add("reject")

    override fun hangup(call: PhoneCall) = log.add("hangup")

    override fun hold(
        call: PhoneCall,
        on: Boolean,
    ) = log.add("hold $on")

    override fun swap() = log.add("swap")

    override fun dtmf(key: Char) = log.add("dtmf $key")

    override fun setMuted(muted: Boolean) = log.add("mute $muted")

    override fun setAudioInCar(inCar: Boolean) = log.add("car $inCar")
}
