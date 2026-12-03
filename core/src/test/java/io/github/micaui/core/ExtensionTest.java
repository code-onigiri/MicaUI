package io.github.micaui.core;

import static org.junit.jupiter.api.Assertions.*;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class ExtensionTest {
    @Test
    void layoutRequestsWaitUntilGesturesEndAndMoveSlotWithRendering() {
        var width = new AtomicInteger(10);
        var custom = new CustomWidget() {
            public Size measure(java.util.function.ToIntFunction<String> measure) { return new Size(width.get(), 18); }
            public void render(Painter p, Rect b) {}
            public boolean press(Rect b, double x, double y, int button, java.util.function.Consumer<String> action) { return true; }
        };
        var root = UI.row("root").children(UI.custom("custom", custom), UI.slot("slot", 0)).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), String::length);
        ui.resize(200, 100);
        var original = ui.frame();
        width.set(30);
        ui.requestLayout();
        ui.beginExternalGesture();
        assertFalse(ui.applyPendingLayout());
        assertSame(original, ui.frame());
        ui.endExternalGesture();
        assertTrue(ui.applyPendingLayout());
        var updated = ui.frame();
        assertEquals(30, updated.view("custom").bounds().width());
        Rect slot = updated.view("slot").bounds();
        assertEquals(updated.view("custom").bounds().right(), slot.x());
        assertEquals(0, updated.slotAt(slot.x() + 1, slot.y() + 1).node().slotId());
        assertFalse(ui.applyPendingLayout());

        Rect b = updated.view("custom").bounds();
        assertTrue(ui.press(b.x() + 1, b.y() + 1, 0, ignored -> {}));
        width.set(40);
        ui.requestLayout();
        assertFalse(ui.applyPendingLayout());
        ui.release(0, 0, 0);
        assertTrue(ui.applyPendingLayout());
        assertEquals(40, ui.frame().view("custom").bounds().width());
    }

    @Test
    void actionCannotRemeasureDuringPointerDispatch() {
        var root = UI.panel("root").children(UI.button("button", "Change")).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), String::length);
        ui.resize(100, 100);
        Rect button = ui.frame().view("button").bounds();
        assertTrue(ui.press(button.x() + 1, button.y() + 1, 0, id -> {
            ui.requestLayout();
            assertFalse(ui.applyPendingLayout());
        }));
        assertTrue(ui.applyPendingLayout());
    }

    @Test
    void failedRemeasureDoesNotPublishPartialWindowChanges() {
        var size = new AtomicInteger(10);
        var fail = new java.util.concurrent.atomic.AtomicBoolean(false);
        var calls = new AtomicInteger();
        var widget = new CustomWidget() {
            public Size measure(java.util.function.ToIntFunction<String> width) {
                if (fail.get() && calls.incrementAndGet() == 2) throw new IllegalStateException("measurement failed");
                return new Size(size.get(), 10);
            }
            public void render(Painter painter, Rect bounds) {}
        };
        var first = UI.panel("first-body").children(UI.custom("first-widget", widget)).build();
        var second = UI.panel("second-body").children(UI.custom("second-widget", widget)).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", first, 0, 0, false),
                new UiSession.Window("other", "Other", second, 0, 0, true)), String::length);
        ui.resize(200, 100);
        var before = ui.frame();
        size.set(30);
        fail.set(true);
        ui.requestLayout();
        assertThrows(IllegalStateException.class, ui::applyPendingLayout);
        assertSame(before, ui.frame());
        fail.set(false);
        assertTrue(ui.applyPendingLayout());
        assertEquals(30, ui.frame().view("first-widget").bounds().width());
    }
    @Test
    void customLayoutWidgetAndInputShareGeometry() {
        AtomicInteger renders = new AtomicInteger();
        CustomWidget widget = new CustomWidget() {
            public Size measure(java.util.function.ToIntFunction<String> width) { return new Size(12, 10); }
            public void render(Painter painter, Rect bounds) { renders.incrementAndGet(); painter.fill(bounds, 0xff00ff00); }
            public boolean press(Rect bounds, double x, double y, int button, java.util.function.Consumer<String> action) {
                if (button != 1) return false;
                action.accept("custom-action"); return true;
            }
        };
        CustomLayout layout = new CustomLayout() {
            public CustomWidget.Size measure(List<CustomWidget.Size> children, int gap) { return new CustomWidget.Size(60, 40); }
            public List<Rect> arrange(Rect content, List<CustomWidget.Size> children, int gap) {
                return List.of(new Rect(content.x() + 8, content.y() + 5, children.getFirst().width(), children.getFirst().height()));
            }
        };
        var root = UI.customLayout("root", layout).children(UI.custom("custom", widget)).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), String::length);
        ui.resize(100, 100);
        Rect bounds = ui.frame().view("custom").bounds();
        assertEquals(new Rect(28, 35, 12, 10), bounds);
        assertTrue(ui.press(29, 36, 1, id -> assertEquals("custom-action", id)));
        Painter.draw(ui.frame(), new Painter() {
            public void fill(Rect r, int color) {}
            public void text(String s, int x, int y, int color, boolean shadow) {}
            public void button(Rect r) {}
        }, 0);
        assertEquals(1, renders.get());
    }

    @Test
    void ownedPopupMovesWithOwnerAndClosesRecursively() {
        var root = UI.panel("root").width(30).height(30).build();
        var owner = UI.panel("owner-body").width(30).height(30).build();
        var popup = UI.panel("popup-body").width(20).height(20).build();
        var nested = UI.panel("nested-body").width(10).height(10).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false),
                new UiSession.Window("owner", "Owner", owner, 10, 10, true),
                UiSession.Window.ownedPopup("popup", "Popup", popup, "owner", 15, 20),
                UiSession.Window.ownedPopup("nested", "Nested", nested, "popup", 5, 5)), String::length);
        ui.resize(400, 300);
        assertThrows(IllegalStateException.class, () -> ui.toggle("popup"));
        ui.toggle("owner");
        ui.toggle("popup");
        ui.toggle("nested");
        Rect before = ui.frame().view("nested-body").bounds();
        ui.restoreWindowPositions(java.util.Map.of("owner", new UiSession.WindowPosition(20, 10)));
        assertEquals(before.x() + 10, ui.frame().view("nested-body").bounds().x());
        ui.toggle("owner");
        assertNull(ui.frame().view("popup-body"));
        assertNull(ui.frame().view("nested-body"));
        ui.toggle("owner");
        ui.toggle("popup");
        assertEquals(before.x() + 10, ui.frame().view("popup-body").bounds().x() + 5);
    }

    @Test
    void suppliedThemeControlsBuiltInWidgets() {
        var root = UI.panel("body").children(UI.label("label", "Hello"), UI.slot("slot", 0)).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), String::length);
        ui.resize(100, 100);
        AtomicInteger calls = new AtomicInteger();
        Theme theme = new Theme() {
            @Override public void label(Painter p, Rect b, String text) { calls.incrementAndGet(); }
            @Override public void slot(Painter p, Rect b) { calls.incrementAndGet(); }
        };
        Painter.draw(ui.frame(), new Painter() {
            public void fill(Rect r, int color) {}
            public void text(String s, int x, int y, int color, boolean shadow) {}
            public void button(Rect r) {}
        }, 0, null, theme);
        assertEquals(2, calls.get());
    }

    @Test
    void windowPinResizeAndSettingsRoundTrip() {
        var root = UI.panel("root").width(100).height(100).build();
        var body = UI.panel("body").padding(6).children(UI.slot("slot", 0)).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false),
                new UiSession.Window("floating", "Window", body, 10, 10, true)), String::length);
        ui.resize(400, 300);
        ui.configureWindow("floating", true, true);
        ui.toggle("floating");
        Rect original = ui.frame().windows().getLast().bounds();
        assertTrue(ui.press(original.right() - 25, original.y() + 5, 0, id -> fail(id)));
        assertTrue(ui.frame().windows().getLast().pinned());
        assertTrue(ui.press(original.x() + 3, original.y() + 3, 0, id -> fail(id)));
        assertFalse(ui.drag(original.x() + 50, original.y() + 50));
        assertTrue(ui.press(original.right() - 25, original.y() + 5, 0, id -> fail(id)));
        assertTrue(ui.press(original.right() - 3, original.bottom() - 3, 0, id -> fail(id)));
        assertTrue(ui.drag(original.right() + 27, original.bottom() + 17));
        ui.cancelDrag();
        Rect resized = ui.frame().windows().getLast().bounds();
        assertEquals(original.width() + 30, resized.width());
        assertEquals(original.height() + 20, resized.height());
        Rect slot = ui.frame().view("slot").bounds();
        assertNotNull(ui.frame().slotAt(slot.x() + 1, slot.y() + 1));
        ui.press(resized.right() - 25, resized.y() + 5, 0, id -> fail(id));
        var settings = ui.windowSettings();
        var reopened = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false),
                new UiSession.Window("floating", "Window", body, 10, 10, true)), String::length);
        reopened.configureWindow("floating", true, true);
        reopened.restoreWindowSettings(settings);
        reopened.resize(400, 300);
        reopened.toggle("floating");
        assertEquals(resized, reopened.frame().windows().getLast().bounds());
        assertTrue(reopened.frame().windows().getLast().pinned());
    }

    @Test
    void extensionPointAppliesStableSnapshotInRegistrationOrder() {
        var point = new ExtensionPoint<StringBuilder>();
        point.register("first", target -> { target.append('a'); point.unregister("second"); });
        point.register("second", target -> target.append('b'));
        assertThrows(IllegalArgumentException.class, () -> point.register("second", target -> {}));
        var target = new StringBuilder();
        point.apply(target);
        point.apply(target);
        assertEquals("aba", target.toString());
    }

    @Test
    void overlappingCustomWidgetPreventsSlotInput() {
        var widget = new CustomWidget() {
            public Size measure(java.util.function.ToIntFunction<String> width) { return new Size(18, 18); }
            public void render(Painter p, Rect b) {}
            public boolean press(Rect b, double x, double y, int button, java.util.function.Consumer<String> action) {
                action.accept("overlay"); return true;
            }
        };
        var overlay = new CustomLayout() {
            public CustomWidget.Size measure(List<CustomWidget.Size> sizes, int gap) { return new CustomWidget.Size(18, 18); }
            public List<Rect> arrange(Rect bounds, List<CustomWidget.Size> sizes, int gap) { return List.of(bounds, bounds); }
        };
        var root = UI.customLayout("overlay-root", overlay).children(UI.slot("slot", 0), UI.custom("overlay", widget)).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), String::length);
        ui.resize(100, 100);
        Rect slot = ui.frame().view("slot").bounds();
        assertFalse(ui.frame().view("slot").visible());
        assertNull(ui.frame().slotAt(slot.x() + 1, slot.y() + 1));
        assertTrue(ui.press(slot.x() + 1, slot.y() + 1, 0, id -> assertEquals("overlay", id)));
    }

    @Test
    void customWidgetReceivesCaptureReleaseCancellationAndKeyboard() {
        var events = new StringBuilder();
        var widget = new CustomWidget() {
            public Size measure(java.util.function.ToIntFunction<String> width) { return new Size(18, 18); }
            public void render(Painter p, Rect b) {}
            public boolean focusable() { return true; }
            public boolean press(Rect b, double x, double y, int button, java.util.function.Consumer<String> action) { events.append('p'); return true; }
            public void drag(Rect b, double x, double y, int button) { events.append('d'); }
            public void release(Rect b, double x, double y, int button) { events.append('r'); }
            public void cancel() { events.append('c'); }
            public boolean key(int key, int modifiers, java.util.function.Consumer<String> action) { events.append('k'); return true; }
        };
        var root = UI.panel("root").children(UI.custom("widget", widget)).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), String::length);
        ui.resize(100, 100);
        Rect b = ui.frame().view("widget").bounds();
        assertTrue(ui.press(b.x() + 1, b.y() + 1, 0, id -> fail(id)));
        assertTrue(ui.drag(0, 0));
        assertTrue(ui.release(0, 0, 0));
        assertTrue(ui.key(65, 0, id -> fail(id)));
        assertTrue(ui.press(b.x() + 1, b.y() + 1, 0, id -> fail(id)));
        ui.resize(120, 100);
        assertEquals("pdrkpc", events.toString());
    }

    @Test
    void customWidgetLifecycleFollowsWindowAndSession() {
        var events = new StringBuilder();
        var widget = new CustomWidget() {
            public Size measure(java.util.function.ToIntFunction<String> width) { return new Size(10, 10); }
            public void render(Painter p, Rect b) {}
            public void mount() { events.append('m'); }
            public void tick() { events.append('t'); }
            public void unmount() { events.append('u'); }
            public void dispose() { events.append('d'); }
        };
        var main = UI.panel("root").width(40).height(40).build();
        var body = UI.panel("body").children(UI.custom("widget", widget)).build();
        var ui = new UiSession(List.of(new UiSession.Window("main", "", main, 0, 0, false),
                new UiSession.Window("floating", "W", body, 0, 0, true)), String::length);
        ui.resize(100, 100);
        ui.tick();
        ui.toggle("floating");
        ui.tick();
        ui.toggle("floating");
        ui.tick();
        ui.toggle("floating");
        ui.dispose();
        ui.dispose();
        assertEquals("mtumud", events.toString());
        assertThrows(IllegalStateException.class, () -> ui.toggle("floating"));
    }
}
