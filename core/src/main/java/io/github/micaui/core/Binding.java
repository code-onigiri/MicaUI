package io.github.micaui.core;

/** A read-only UI value. The host decides how the state is synchronized. */
@FunctionalInterface
public interface Binding<T> {
    T read();

    static <T> Binding<T> constant(T value) {
        return () -> value;
    }
}
