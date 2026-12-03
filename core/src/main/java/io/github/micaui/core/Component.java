package io.github.micaui.core;

/** Creates a fresh builder each time a reusable part is inserted. */
@FunctionalInterface
public interface Component {
    UI.Builder create();
}
