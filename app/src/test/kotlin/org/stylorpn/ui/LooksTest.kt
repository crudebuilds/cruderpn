package org.stylorpn.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import org.robolectric.annotation.Config
import org.stylorpn.NEWEST
import org.stylorpn.OLDEST
import org.stylorpn.PHONE
import org.stylorpn.PHONE_AT_NIGHT
import org.stylorpn.UiTest
import org.stylorpn.core.Spec
import org.stylorpn.state.Action
import org.stylorpn.state.Board
import org.stylorpn.state.Dragged
import org.stylorpn.state.KeyLayout

/** What it looks like on all kinds of screens. */
class LooksTest : UiTest() {
    @Spec("SHOW-1", "SHOW-3")
    @Test
    fun phone() {
        example()
        shoot("phone")
        on(Action.SwitchFunctions)
        shoot("functions")
    }

    @Spec("SHOW-2")
    @Test
    @Config(qualifiers = PHONE_AT_NIGHT, sdk = [NEWEST])
    fun night() {
        example()
        shoot("night")
    }

    @Spec("SHOW-2", "GEN-6")
    @Test
    @Config(qualifiers = PHONE, sdk = [OLDEST])
    fun ownColours() {
        example()
        shoot("own")
        drop(Dragged.Level(1), level(3, .3f)) { shoot("drag") }
    }

    @Spec("SHOW-2")
    @Test
    @Config(qualifiers = PHONE_AT_NIGHT, sdk = [OLDEST])
    fun ownColoursAtNight() {
        example()
        shoot("ownnight")
    }

    @Spec("SHOW-3")
    @Test
    @Config(qualifiers = "w320dp-h568dp-xhdpi", sdk = [NEWEST])
    fun smallPhone() {
        example()
        shoot("small")
        modern()
        shoot("smallmodern")
    }

    @Spec("SHOW-3")
    @Test
    @Config(qualifiers = "w891dp-h411dp-land-xhdpi", sdk = [NEWEST])
    fun landscape() {
        example()
        shoot("landscape")
        modern()
        shoot("landscapemodern")
    }

    @Spec("SHOW-3")
    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi", sdk = [NEWEST])
    fun tablet() {
        example()
        shoot("tablet")
    }

    @Spec("SHOW-3")
    @Test
    fun empty() {
        shoot("empty")
    }

    @Spec("GEN-1")
    @Test
    fun stackAboveKeys() {
        fill()
        for (k in state.settings.layout[state.board]) {
            assertTrue(box("stack").bottom <= box("key $k").top)
        }
    }

    private fun modern() = on(Action.Change(state.settings.copy(layout = KeyLayout(Board.MODERN))))
}
