package io.github.micaui.core;

import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/** A game-independent widget. Instances should be owned by a single UI session. */
public interface CustomWidget {
    enum PreviewSupport { FULL, APPROXIMATE, NATIVE_ONLY, UNSPECIFIED }
    record Size(int width, int height) {
        public Size {
            if (width < 0 || height < 0) throw new IllegalArgumentException("Negative widget size");
        }
    }

    default void mount() {}
    default void unmount() {}
    default void tick() {}
    default void dispose() {}

    /** Declare how render() behaves in the headless backend. */
    default PreviewSupport previewSupport() { return PreviewSupport.UNSPECIFIED; }

    Size measure(ToIntFunction<String> textWidth);

    void render(Painter painter, Rect bounds);

    /** Coordinates are logical screen pixels. Return true if the event was consumed. */
    default boolean press(Rect bounds, double x, double y, int button, Consumer<String> action) {
        return false;
    }

    /** A consumed press captures subsequent pointer events until release or cancellation. */
    default void drag(Rect bounds, double x, double y, int button) {}
    default void release(Rect bounds, double x, double y, int button) {}
    default void cancel() {}
    default boolean focusable() { return false; }
    default boolean key(int key, int modifiers, Consumer<String> action) { return false; }
}
