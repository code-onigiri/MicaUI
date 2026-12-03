package io.github.micaui.core;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.ToIntFunction;
import org.junit.jupiter.api.Test;

class DynamicRootTest {
    @Test
    void replacementWaitsForSlotGestureAndKeepsRetainedWidgetMounted() {
        var calls = new ArrayList<String>();
        var retained = widget("retained", calls);
        var removed = widget("removed", calls);
        var added = widget("added", calls);
        var start = UI.row("row").children(UI.custom("retained", retained),
                UI.slot("slot", 42), UI.custom("removed", removed)).build();
        var session = new UiSession(List.of(new UiSession.Window("main", "", start, 0, 0, false)), String::length);
        session.resize(200, 100);
        var before = session.frame();

        session.beginExternalGesture();
        session.replaceRoot("main", UI.row("row").children(UI.custom("added", added),
                UI.custom("retained", retained), UI.slot("slot", 42)).build());
        assertFalse(session.applyPendingLayout());
        assertSame(before, session.frame());
        session.endExternalGesture();
        assertTrue(session.applyPendingLayout());

        var updated = session.frame();
        assertNull(updated.view("removed"));
        Rect slot = updated.view("slot").bounds();
        assertNotEquals(before.view("slot").bounds(), slot);
        assertEquals(42, updated.slotAt(slot.x(), slot.y()).node().slotId());
        assertEquals(List.of("retained mount", "removed mount", "removed unmount", "removed dispose", "added mount"), calls);
    }

    @Test
    void invalidReplacementLeavesTheFrameAndLifecycleIntact() {
        var calls = new ArrayList<String>();
        var widget = widget("original", calls);
        var initial = UI.panel("root").children(UI.custom("original", widget), UI.slot("slot", 5)).build();
        var session = new UiSession(List.of(new UiSession.Window("main", "", initial, 0, 0, false)), String::length);
        session.resize(200, 100);
        var before = session.frame();
        session.replaceRoot("main", UI.row("root").children(UI.slot("slot", 5), UI.slot("duplicate", 5)).build());
        assertThrows(IllegalArgumentException.class, session::applyPendingLayout);
        assertSame(before, session.frame());
        assertEquals(List.of("original mount"), calls);
        session.replaceRoot("main", initial);
        assertTrue(session.applyPendingLayout());
    }

    private static CustomWidget widget(String name, List<String> calls) {
        return new CustomWidget() {
            @Override public Size measure(ToIntFunction<String> textWidth) { return new Size(16, 18); }
            @Override public void render(Painter painter, Rect bounds) {}
            @Override public void mount() { calls.add(name + " mount"); }
            @Override public void unmount() { calls.add(name + " unmount"); }
            @Override public void dispose() { calls.add(name + " dispose"); }
        };
    }
}
