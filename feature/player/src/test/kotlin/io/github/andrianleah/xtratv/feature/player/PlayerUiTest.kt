package io.github.andrianleah.xtratv.feature.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerUiTest {
    @Test
    fun okShowsControls() {
        val (ui, leave) = PlayerUi().on(UiEvent.Ok)
        assertEquals(true, ui.controlsVisible)
        assertEquals(false, leave)
    }

    @Test
    fun controlsHideAfterFiveSecondsWithoutInput() {
        val shown = PlayerUi().on(UiEvent.Ok).first
        assertEquals(true, shown.on(UiEvent.Tick(4_999)).first.controlsVisible)
        assertEquals(false, shown.on(UiEvent.Tick(5_000)).first.controlsVisible)
    }

    @Test
    fun backClosesThePanelThenLeaves() {
        val withPanel = PlayerUi().on(UiEvent.Open(Panel.Quality)).first
        assertEquals(Panel.Quality, withPanel.panel)

        val (closed, leaveFirst) = withPanel.on(UiEvent.Back)
        assertEquals(Panel.None, closed.panel)
        assertEquals(false, leaveFirst)

        assertEquals(true, closed.on(UiEvent.Back).second)
    }

    @Test
    fun chatPanelOpensAndCloses() {
        val opened = PlayerUi().on(UiEvent.Open(Panel.Chat)).first
        assertEquals(Panel.Chat, opened.panel)
        assertEquals(Panel.None, opened.on(UiEvent.Back).first.panel)
    }
}
