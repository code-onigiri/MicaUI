package io.github.micaui.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class UiSessionTest {
    private UiSession session;

    @BeforeEach
    void openSession() {
        session = WasherUi.open(text -> text.length() * 6);
        session.resize(427, 240);
    }

    @Test
    void rowCentersChildrenAndReusesTheLayoutUntilGeometryChanges() {
        var frame = session.frame();
        Rect input = frame.view("input").bounds();
        Rect arrow = frame.view("progress").bounds();
        Rect output = frame.view("output").bounds();
        assertEquals(input.right() + 7, arrow.x());
        assertEquals(input.y() + 1, arrow.y());
        assertEquals(arrow.right() + 7, output.x());
        assertSame(frame, session.frame());
    }

    @Test
    void openingAndClosingWindowBlocksAndRestoresCoveredSlot() {
        Rect input = session.frame().view("input").bounds();
        assertEquals(WasherUi.INPUT, session.frame().slotAt(input.x(), input.y()).node().slotId());
        session.toggle(WasherUi.SERVICE_WINDOW);
        assertFalse(session.frame().view("input").visible());
        assertNull(session.frame().slotAt(input.x(), input.y()));
        assertTrue(session.escape());
        assertNull(session.frame().view("service-slot"));
        assertEquals(WasherUi.INPUT, session.frame().slotAt(input.x(), input.y()).node().slotId());
    }

    @Test
    void capturedDragMovesDrawingAndInputTogetherWithoutChangingTheSlotId() {
        session.toggle(WasherUi.SERVICE_WINDOW);
        Rect window = session.frame().windows().getLast().bounds();
        Rect before = session.frame().view("service-slot").bounds();
        assertTrue(session.press(window.x() + 4, window.y() + 4, 0, id -> fail(id)));
        assertTrue(session.drag(window.x() + 124, window.y() + 64));
        assertTrue(session.cancelDrag());
        assertFalse(session.drag(0, 0));
        var moved = session.frame().view("service-slot");
        assertEquals(new Rect(before.x() + 120, before.y() + 60, 18, 18), moved.bounds());
        assertSame(moved, session.frame().slotAt(moved.bounds().right() - 0.1, moved.bounds().y()));
        assertNotEquals(moved, session.frame().slotAt(moved.bounds().right(), moved.bounds().y()));
        assertEquals(WasherUi.SERVICE, moved.node().slotId());
        assertNull(session.frame().slotAt(before.x(), before.y()));
    }

    @Test
    void partiallyCoveredSlotsDisableTheirEntireHitArea() {
        var root = UI.panel("main-body").children(UI.slot("slot", 0)).build();
        var top = UI.panel("floating-body").padding(4).build();
        var overlap = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false),
                new UiSession.Window("floating", "", top, 16, 0, true)), String::length);
        overlap.resize(100, 100);
        overlap.toggle("floating");
        var hidden = overlap.frame().view("slot");
        assertFalse(hidden.visible());
        assertNull(overlap.frame().slotAt(hidden.bounds().x(), hidden.bounds().y()));
    }

    @Test
    void frontmostWindowReceivesInputAndEscapeClosesInStackOrder() {
        session.toggle(WasherUi.SERVICE_WINDOW);
        session.toggle(WasherUi.INFO_WINDOW);
        Rect service = session.frame().windows().stream().filter(w -> w.id().equals(WasherUi.SERVICE_WINDOW)).findFirst().orElseThrow().bounds();
        assertTrue(session.press(service.x() + 3, service.y() + 3, 0, id -> fail(id)));
        assertEquals(WasherUi.SERVICE_WINDOW, session.frame().windows().getLast().id());
        assertTrue(session.escape());
        assertFalse(session.drag(100, 100));
        assertEquals(WasherUi.INFO_WINDOW, session.frame().windows().getLast().id());
        assertTrue(session.escape());
        assertFalse(session.escape());
    }

    @Test
    void resizeDisablesSlotsThatDoNotFitInsideTheViewport() {
        session.resize(15, 15);
        var frame = session.frame();
        assertFalse(frame.view("input").visible());
        assertNull(frame.slotAt(8, 8));
    }

    @Test
    void duplicateSlotIdsFailAtSessionCreation() {
        var root = UI.panel("body").children(UI.slot("first", 5), UI.slot("second", 5)).build();
        assertThrows(IllegalArgumentException.class, () -> new UiSession(
                List.of(new UiSession.Window("main", "", root, 0, 0, false)), String::length));
    }

    @Test
    void tabAndShiftTabWrapAndActivateTheFocusedAction() {
        assertFalse(session.activateFocused(id -> fail(id)));
        assertTrue(session.moveFocus(false));
        assertEquals("show-service", session.focusIndicatorId());
        assertTrue(session.moveFocus(false));
        assertEquals("show-info", session.focusIndicatorId());
        assertTrue(session.moveFocus(false));
        assertEquals("show-dialog", session.focusIndicatorId());
        assertTrue(session.moveFocus(false));
        assertEquals("show-popup", session.focusIndicatorId());
        assertTrue(session.moveFocus(false));
        assertEquals("side-service", session.focusIndicatorId());
        assertTrue(session.moveFocus(false));
        assertEquals("show-service", session.focusIndicatorId());
        assertTrue(session.moveFocus(true));
        assertEquals("side-service", session.focusIndicatorId());
        assertTrue(session.activateFocused(id -> WasherUi.action(session, id)));
        assertEquals(WasherUi.SERVICE_WINDOW, session.frame().windows().getLast().id());
    }

    @Test
    void occludedAndClippedButtonsLoseKeyboardFocus() {
        session.moveFocus(false);
        assertEquals("show-service", session.focusedId());
        session.toggle(WasherUi.SERVICE_WINDOW);
        assertNull(session.focusedId());
        assertFalse(session.activateFocused(id -> fail(id)));
        session.escape();
        session.moveFocus(false);
        session.resize(20, 20);
        assertNull(session.focusedId());
        assertFalse(session.moveFocus(false));
    }

    @Test
    void modalBlocksOutsideClicksSlotsAndFocusUntilEscape() {
        var main = UI.panel("body").children(UI.button("button", "Open"), UI.slot("slot", 0)).build();
        var dialog = UI.panel("dialog-body").children(UI.button("confirm", "Confirm")).build();
        var ui = new UiSession(List.of(
                new UiSession.Window("main", "", main, 0, 0, false),
                new UiSession.Window("dialog", "Confirm", dialog, 70, 0, true, true)), String::length);
        ui.resize(300, 200);
        Rect slot = ui.frame().view("slot").bounds();
        ui.toggle("dialog");
        assertNull(ui.frame().slotAt(slot.x(), slot.y()));
        assertTrue(ui.press(0, 0, 0, id -> fail(id)));
        assertTrue(ui.moveFocus(false));
        assertEquals("confirm", ui.focusedId());
        assertTrue(ui.escape());
        assertNotNull(ui.frame().slotAt(slot.x(), slot.y()));
        assertTrue(ui.moveFocus(false));
        assertEquals("button", ui.focusedId());
    }

    @Test
    void savedPositionRestoresWithoutOpeningTheWindowAndClampsToViewport() {
        session.toggle(WasherUi.SERVICE_WINDOW);
        Rect before = session.frame().windows().getLast().bounds();
        session.press(before.x() + 4, before.y() + 4, 0, id -> fail(id));
        session.drag(before.x() + 84, before.y() + 34);
        session.cancelDrag();
        Rect moved = session.frame().windows().getLast().bounds();
        var positions = session.windowPositions();
        var reopened = WasherUi.open(text -> text.length() * 6);
        reopened.restoreWindowPositions(positions);
        reopened.resize(427, 240);
        assertNull(reopened.frame().view("service-slot"));
        reopened.toggle(WasherUi.SERVICE_WINDOW);
        assertEquals(moved, reopened.frame().windows().getLast().bounds());
        reopened.restoreWindowPositions(java.util.Map.of(WasherUi.SERVICE_WINDOW,
                new UiSession.WindowPosition(Integer.MAX_VALUE, Integer.MIN_VALUE)));
        Rect clamped = reopened.frame().windows().getLast().bounds();
        assertEquals(427, clamped.right());
        assertEquals(0, clamped.y());
    }

    @Test
    void popupDismissesOnOutsideClickWithoutActivatingBackground() {
        var root = UI.panel("root").children(UI.button("background", "Background")).build();
        var popup = UI.panel("popup-body").children(UI.button("item", "Item")).build();
        var ui = new UiSession(List.of(
                new UiSession.Window("main", "", root, 0, 0, false),
                new UiSession.Window("popup", "Menu", popup, 50, 0, true, false, true)), String::length);
        ui.resize(300, 200);
        Rect button = ui.frame().view("background").bounds();
        ui.toggle("popup");
        assertTrue(ui.press(button.x() + 1, button.y() + 1, 0, id -> fail(id)));
        assertNull(ui.frame().view("item"));
        assertTrue(ui.press(button.x() + 1, button.y() + 1, 0, id -> assertEquals("background", id)));
        ui.toggle("popup");
        assertTrue(ui.escape());
        assertNull(ui.frame().view("item"));
    }

    @Test
    void popupAboveModalClosesBeforeModalAndNeverLeaksInput() {
        var ui = WasherUi.open(s -> s.length() * 6);
        ui.resize(427, 240);
        ui.toggle(WasherUi.DIALOG_WINDOW);
        ui.toggle(WasherUi.POPUP_WINDOW);
        assertEquals(WasherUi.POPUP_WINDOW, ui.frame().windows().getLast().id());
        assertTrue(ui.moveFocus(false));
        assertEquals("close-popup", ui.focusedId());
        assertTrue(ui.press(0, 0, 0, id -> fail(id)));
        assertNull(ui.frame().view("close-popup"));
        assertNotNull(ui.frame().view("dialog-label"));
        assertTrue(ui.press(0, 0, 0, id -> fail(id)));
        ui.toggle(WasherUi.POPUP_WINDOW);
        assertTrue(ui.escape());
        assertNotNull(ui.frame().view("dialog-label"));
        assertTrue(ui.escape());
        assertNull(ui.frame().view("dialog-label"));
    }

    @Test
    void openingModalDismissesExistingPopup() {
        var ui = WasherUi.open(s -> s.length() * 6);
        ui.resize(427, 240);
        ui.toggle(WasherUi.POPUP_WINDOW);
        ui.toggle(WasherUi.DIALOG_WINDOW);
        assertNull(ui.frame().view("close-popup"));
        assertEquals(WasherUi.DIALOG_WINDOW, ui.frame().windows().getLast().id());
    }

    @Test
    void sideTabTracksMainWindowAndOpensFloatingWindow() {
        var ui = WasherUi.open(s -> s.length() * 6);
        ui.resize(427, 240);
        Rect main = ui.frame().windows().getFirst().bounds();
        Rect tab = ui.frame().view("side-service").bounds();
        ui.resize(527, 300);
        assertEquals(tab.x() + 50, ui.frame().view("side-service").bounds().x());
        assertEquals(main.x() + 50, ui.frame().windows().getFirst().bounds().x());
        Rect movedTab = ui.frame().view("side-service").bounds();
        assertTrue(ui.press(movedTab.x() + 1, movedTab.y() + 1, 0, id -> WasherUi.action(ui, id)));
        assertNotNull(ui.frame().view("service-slot"));
        assertTrue(ui.escape());
        assertNotNull(ui.frame().view("side-service"));
    }
}
