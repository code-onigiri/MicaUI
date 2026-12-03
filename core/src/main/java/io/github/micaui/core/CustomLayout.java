package io.github.micaui.core;

import java.util.List;

/** Public layout algorithm, shared by the native and headless runtimes. */
public interface CustomLayout {
    CustomWidget.Size measure(List<CustomWidget.Size> children, int gap);

    /** Returns one absolute rectangle per child, in child order. */
    List<Rect> arrange(Rect content, List<CustomWidget.Size> children, int gap);
}
