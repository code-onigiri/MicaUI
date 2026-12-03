package io.github.micaui.core;

/** Semantic drawing hooks. Override only the parts your theme changes. */
public interface Theme {
    Theme VANILLA = new Theme() {};

    default void panel(Painter p, Rect b) { Painter.bevel(p, b, 0xffc6c6c6, 0xffffffff, 0xff555555); }
    default void slot(Painter p, Rect b) { Painter.bevel(p, b, 0xff8b8b8b, 0xff373737, 0xffffffff); }
    default void label(Painter p, Rect b, String text) { p.text(text, b.x(), b.y() + 1, 0xff303030, false); }
    default void button(Painter p, Rect b, String text) {
        p.button(b);
        p.text(text, b.x() + 6, b.y() + Math.max(0, (b.height() - 8) / 2), 0xffffffff, true);
    }
    default void window(Painter p, UiSession.WindowView window) {
        Rect b = window.bounds();
        panel(p, b);
        p.fill(new Rect(b.x() + 2, b.y() + 2, b.width() - 4, 14), 0xff3e454e);
        p.text(window.title(), b.x() + 5, b.y() + 5, 0xffffffff, true);
        p.text("x", b.right() - 11, b.y() + 5, 0xffffffff, true);
        if (window.pinnable()) p.text(window.pinned() ? "P" : "p", b.right() - 27, b.y() + 5, 0xffffffff, true);
    }
    default void resizeHandle(Painter p, Rect b) {
        p.fill(new Rect(b.right() - 6, b.bottom() - 2, 4, 1), 0xff555555);
        p.fill(new Rect(b.right() - 2, b.bottom() - 6, 1, 4), 0xff555555);
    }
}
