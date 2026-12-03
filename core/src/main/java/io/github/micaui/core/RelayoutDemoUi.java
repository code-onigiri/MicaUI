package io.github.micaui.core;

import java.util.List;
import java.util.function.ToIntFunction;
import java.util.Objects;
import java.util.function.Supplier;

/** Shared example for a stateful custom widget beside a real menu slot. */
public final class RelayoutDemoUi {
    private RelayoutDemoUi() {}

    private static final class Meter implements CustomWidget {
        private final Supplier<CustomWidget> detail;
        private int width = 24;

        Meter(Supplier<CustomWidget> detail) { this.detail = detail; }
        public Size measure(ToIntFunction<String> textWidth) { return new Size(width, 18); }
        public PreviewSupport previewSupport() { return PreviewSupport.FULL; }
        public void render(Painter painter, Rect bounds) {
            painter.fill(bounds, 0xff555555);
            painter.fill(new Rect(bounds.x() + 1, bounds.y() + 1, bounds.width() - 2, bounds.height() - 2), 0xff729c9d);
        }
        void toggle() { width = width == 24 ? 64 : 24; }
    }

    public static UiSession open(ToIntFunction<String> textWidth) {
        return open(textWidth, () -> new CustomWidget() {
            @Override public Size measure(ToIntFunction<String> width) { return new Size(44, 18); }
            @Override public PreviewSupport previewSupport() { return PreviewSupport.NATIVE_ONLY; }
            @Override public void render(Painter painter, Rect bounds) {}
        });
    }

    public static UiSession open(ToIntFunction<String> textWidth, Supplier<CustomWidget> detail) {
        var meter = new Meter(Objects.requireNonNull(detail));
        return new UiSession(List.of(new UiSession.Window("main", "", root(meter), 0, 0, false)), textWidth);
    }

    private static UI.Node root(Meter meter) {
        var row = UI.row("demo-row").gap(5).children(UI.custom("meter", meter), UI.slot("input", WasherUi.INPUT));
        if (meter.width > 24) row.children(UI.custom("native-detail", meter.detail.get()));
        return UI.panel("relayout-root").padding(8).gap(6).children(
                UI.label("title", "Dynamic layout"), row,
                UI.button("resize-meter", "Resize meter"),
                UI.label("inventory-label", "Inventory"), UI.playerInventory(WasherUi.PLAYER_START)).build();
    }

    public static void action(UiSession session, String id) {
        if (!id.equals("resize-meter")) throw new IllegalArgumentException("Unknown action: " + id);
        var meter = (Meter) session.frame().view("meter").node().customWidget();
        meter.toggle();
        session.replaceRoot("main", root(meter));
    }
}
