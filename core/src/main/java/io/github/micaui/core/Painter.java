package io.github.micaui.core;

/** Drawing contract shared by the preview and native backends. */
public interface Painter {
    /** Headless backends override this so native-only widgets can display a placeholder. */
    default boolean isHeadless() { return false; }
    default void beginWindow(int zOrder) {}

    default void endWindow() {}

    default void withClip(Rect bounds, Runnable draw) {
        draw.run();
    }

    void fill(Rect bounds, int argb);

    void text(String value, int x, int y, int argb, boolean shadow);

    void button(Rect bounds);

    /** Draw the 24×16 processing arrow with a left-to-right fill in GUI pixels. */
    default void progressArrow(Rect b, int filledWidth) {
        for (int y = 1; y < 15; y++) {
            int tip = 24 - 2 * Math.min(Math.abs(y - 7), Math.abs(y - 8));
            int start = y >= 5 && y <= 10 ? 0 : 15;
            if (tip <= start) {
                continue;
            }
            fill(new Rect(b.x() + start, b.y() + y, tip - start, 1), 0xff8b8b8b);
            int filledEnd = Math.min(tip, filledWidth);
            if (filledEnd > start) {
                fill(new Rect(b.x() + start, b.y() + y, filledEnd - start, 1), 0xffffffff);
            }
        }
    }

    /** The native backend leaves item contents to AbstractContainerScreen. */
    default void slotContents(int slotId, Rect bounds) {}

    /** Draws the lit portion of the fuel flame upward from the bottom. */
    default void fuelIndicator(Rect b, int filledHeight) {
        if (filledHeight > 0) {
            int orange = Math.min(8, filledHeight);
            int yellow = Math.min(12, filledHeight);
            fill(new Rect(b.x() + 3, b.bottom() - orange, 8, orange), 0xffe17721);
            fill(new Rect(b.x() + 5, b.bottom() - yellow, 4, yellow), 0xffffc239);
        }
    }

    static void draw(UiSession.Frame frame, Painter painter, double progress) {
        draw(frame, painter, progress, null);
    }

    static void draw(UiSession.Frame frame, Painter painter, double progress, String focusIndicatorId) {
        draw(frame, painter, progress, focusIndicatorId, Theme.VANILLA);
    }

    static void draw(UiSession.Frame frame, Painter painter, double progress, String focusIndicatorId, Theme theme) {
        java.util.Objects.requireNonNull(theme);
        for (int zOrder = 0; zOrder < frame.windows().size(); zOrder++) {
            painter.beginWindow(zOrder);
            try {
                drawWindow(frame.windows().get(zOrder), frame, painter, progress, focusIndicatorId, theme);
            } finally {
                painter.endWindow();
            }
        }
    }

    private static void drawWindow(UiSession.WindowView window, UiSession.Frame frame, Painter painter, double progress,
                                   String focusIndicatorId, Theme theme) {
        if (window.floating()) {
            theme.window(painter, window);
        }
        for (UiSession.View view : frame.views()) {
            if (!view.visible() || !view.windowId().equals(window.id())) {
                continue;
            }
            UI.Kind kind = view.node().kind();
            if (kind == UI.Kind.ROW || kind == UI.Kind.COLUMN || kind == UI.Kind.GRID || kind == UI.Kind.CUSTOM_LAYOUT) {
                continue;
            }
            if (!view.clip().equals(view.bounds()) || kind == UI.Kind.LABEL || kind == UI.Kind.BUTTON
                    || kind == UI.Kind.ENERGY_BAR || kind == UI.Kind.RESOURCE_LABEL || kind == UI.Kind.CUSTOM) {
                painter.withClip(view.clip(), () -> drawView(view, painter, progress, focusIndicatorId, theme));
            } else {
                drawView(view, painter, progress, focusIndicatorId, theme);
            }
        }
        if (window.resizable()) theme.resizeHandle(painter, window.bounds());
    }

    private static void drawView(UiSession.View view, Painter painter, double progress, String focusIndicatorId, Theme theme) {
        Rect b = view.bounds();
        switch (view.node().kind()) {
            case PANEL -> theme.panel(painter, b);
            case LABEL -> theme.label(painter, b, view.node().text());
            case BUTTON -> {
                theme.button(painter, b, view.node().text());
                if (view.node().id().equals(focusIndicatorId)) {
                    focusOutline(painter, b);
                }
            }
            case SLOT -> {
                theme.slot(painter, b);
                painter.slotContents(view.node().slotId(), b);
            }
            case PROGRESS_ARROW -> {
                Rect arrow = b.inset(view.node().padding());
                painter.progressArrow(arrow, (int) Math.ceil(fraction(view.node(), progress) * arrow.width()));
            }
            case FUEL_INDICATOR -> {
                Rect icon = b.inset(view.node().padding());
                float lit = fraction(view.node(), 0);
                int height = lit > 0 ? (int) Math.ceil(lit * (icon.height() - 1)) + 1 : 0;
                painter.fuelIndicator(icon, height);
            }
            case PROGRESS_BAR -> gauge(painter, b.inset(view.node().padding()),
                    fraction(view.node(), progress), 0xffe6b44b, false);
            case FLUID_TANK, ENERGY_BAR -> {
                ResourceAmount value = view.node().resource().read();
                boolean tank = view.node().kind() == UI.Kind.FLUID_TANK;
                Rect content = b.inset(view.node().padding());
                gauge(painter, content, value.fraction(), value.color(), tank);
                if (tank) {
                    tankTicks(painter, content.inset(1), view.node().tickDivisions());
                }
                if (!tank) {
                    painter.text(value.label(), content.x() + 3, content.y() + Math.max(0, (content.height() - 8) / 2),
                            0xffffffff, true);
                }
            }
            case RESOURCE_LABEL -> {
                Rect content = b.inset(view.node().padding());
                painter.text(view.node().resource().read().label(), content.x(), content.y() + 1, 0xff303030, false);
            }
            case CUSTOM -> {
                Rect content = b.inset(view.node().padding());
                if (painter.isHeadless() && view.node().customWidget().previewSupport() == CustomWidget.PreviewSupport.NATIVE_ONLY) {
                    painter.fill(content, 0xff9b3b55);
                    painter.text("Native", content.x() + 1, content.y() + 1, 0xffffffff, false);
                } else {
                    view.node().customWidget().render(painter, content);
                }
            }
            case ROW, COLUMN, GRID, CUSTOM_LAYOUT -> { }
        }
    }

    private static void tankTicks(Painter painter, Rect inner, int divisions) {
        int steps = Math.min(divisions, inner.height());
        int width = Math.min(4, inner.width());
        if (width == 0) {
            return;
        }
        for (int i = 1; i < steps; i++) {
            int offset = (int) (((long) i * inner.height() + steps / 2) / steps);
            painter.fill(new Rect(inner.right() - width, inner.bottom() - offset, width, 1), 0xffdddddd);
        }
    }

    private static void gauge(Painter painter, Rect b, double fraction, int color, boolean vertical) {
        bevel(painter, b, 0xff393939, 0xff262626, 0xffffffff);
        Rect inner = b.inset(1);
        if (vertical) {
            int filled = (int) Math.ceil(inner.height() * fraction);
            painter.fill(new Rect(inner.x(), inner.bottom() - filled, inner.width(), filled), color);
        } else {
            int filled = (int) Math.ceil(inner.width() * fraction);
            painter.fill(new Rect(inner.x(), inner.y(), filled, inner.height()), color);
        }
    }

    private static float fraction(UI.Node node, double fallback) {
        double value = node.fraction() == null ? fallback : node.fraction().read();
        return Double.isNaN(value) ? 0 : (float) Math.clamp(value, 0, 1);
    }

    private static void focusOutline(Painter painter, Rect b) {
        int white = 0xffffffff;
        painter.fill(new Rect(b.x(), b.y(), b.width(), 1), white);
        painter.fill(new Rect(b.x(), b.bottom() - 1, b.width(), 1), white);
        painter.fill(new Rect(b.x(), b.y(), 1, b.height()), white);
        painter.fill(new Rect(b.right() - 1, b.y(), 1, b.height()), white);
    }

    static void bevel(Painter painter, Rect b, int background, int topLeft, int bottomRight) {
        if (b.width() < 2 || b.height() < 2) {
            painter.fill(b, background);
            return;
        }
        painter.fill(b, bottomRight);
        painter.fill(new Rect(b.x(), b.y(), b.width() - 1, b.height() - 1), topLeft);
        painter.fill(new Rect(b.x() + 1, b.y() + 1, b.width() - 2, b.height() - 2), background);
    }
}
