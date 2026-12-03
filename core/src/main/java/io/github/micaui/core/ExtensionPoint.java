package io.github.micaui.core;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;

/** A host-owned, explicitly exposed contribution point. Registration order is deterministic. */
public final class ExtensionPoint<T> {
    private final Map<String, Consumer<T>> contributions = new LinkedHashMap<>();

    public synchronized void register(String id, Consumer<T> contribution) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(contribution);
        if (id.isBlank() || contributions.putIfAbsent(id, contribution) != null) {
            throw new IllegalArgumentException("Invalid or duplicate extension id: " + id);
        }
    }

    public synchronized boolean unregister(String id) { return contributions.remove(id) != null; }

    /** Applies a stable snapshot; modifications during a callback affect the next invocation. */
    public void apply(T target) {
        List<Consumer<T>> snapshot;
        synchronized (this) { snapshot = List.copyOf(contributions.values()); }
        snapshot.forEach(contribution -> contribution.accept(target));
    }
}
