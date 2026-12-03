package io.github.micaui.core;

import java.util.List;
import java.util.function.ToIntFunction;

/** Shared example for a stateful custom widget beside a real menu slot. */
public final class RelayoutDemoUi {
    private RelayoutDemoUi() {}

    private static final class Meter implements CustomWidget {
        private int width = 24;
        public Size measure(ToIntFunction<String> textWidth) { return new Size(width, 18); }
        public PreviewSupport previewSupport() { return PreviewSupport.FULL; }
        public void render(Painter painter, Rect bounds) {
            painter.fill(bounds, 0xff555555);
            painter.fill(new Rect(bounds.x() + 1, bounds.y() + 1, bounds.width() - 2, bounds.height() - 2), 0xff729c9d);
        }
        void toggle() { width = width == 24 ? 64 : 24; }
    }

    public static UiSession open(ToIntFunction<String> textWidth) {
        var root = UI.panel("relayout-root").padding(8).gap(6).children(
                UI.label("title", "Dynamic layout"),
                UI.row("demo-row").gap(5).children(UI.custom("meter", new Meter()), UI.slot("input", WasherUi.INPUT)),
                UI.button("resize-meter", "Resize meter"),
                UI.label("inventory-label", "Inventory"), UI.playerInventory(WasherUi.PLAYER_START)).build();
        return new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), textWidth);
    }

    public static void action(UiSession session, String id) {
        if (!id.equals("resize-meter")) throw new IllegalArgumentException("Unknown action: " + id);
        ((Meter) session.frame().view("meter").node().customWidget()).toggle();
        session.requestLayout();
    }
}
