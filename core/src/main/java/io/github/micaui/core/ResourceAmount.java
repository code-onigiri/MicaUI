package io.github.micaui.core;

import java.util.Objects;

/** Read-only display value for a resource. The host owns the backing storage. */
public record ResourceAmount(long stored, long capacity, String unit, int color) {
    public ResourceAmount {
        if (stored < 0 || capacity < 0) {
            throw new IllegalArgumentException("Resource amounts cannot be negative");
        }
        Objects.requireNonNull(unit);
    }

    public double fraction() {
        return capacity == 0 ? 0 : Math.min(1.0, (double) stored / capacity);
    }

    public String label() {
        String suffix = unit.isBlank() ? "" : " " + unit;
        return stored + " / " + capacity + suffix;
    }
}
