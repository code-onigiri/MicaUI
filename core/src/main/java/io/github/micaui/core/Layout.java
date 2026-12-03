package io.github.micaui.core;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.function.ToIntFunction;

final class Layout {
    private Layout() {}

    record Entry(UI.Node node, Rect bounds, String parentId, Rect clip) {}

    private record Tracks(int[] columns, int[] rows) {
        static Tracks measure(int columns, List<Measured> children) {
            int count = Math.min(columns, children.size());
            int rows = Math.ceilDiv(children.size(), columns);
            Tracks tracks = new Tracks(new int[count], new int[rows]);
            for (int i = 0; i < children.size(); i++) {
                var child = children.get(i);
                int column = i % columns;
                int row = i / columns;
                tracks.columns[column] = Math.max(tracks.columns[column], child.width);
                tracks.rows[row] = Math.max(tracks.rows[row], child.height);
            }
            return tracks;
        }
    }

    record Measured(UI.Node node, int width, int height, List<Measured> children, Tracks tracks) {
        void arrange(int x, int y, String parentId, Rect parentClip, List<Entry> entries) {
            arrange(new Rect(x, y, width, height), parentId, parentClip, entries);
        }

        void arrange(Rect bounds, String parentId, Rect parentClip, List<Entry> entries) {
            Rect clip = bounds.intersection(parentClip);
            entries.add(new Entry(node, bounds, parentId, clip));
            if (children.isEmpty()) {
                return;
            }
            Rect content = bounds.inset(node.padding());
            Rect childClip = clip.intersection(content);
            if (node.kind() == UI.Kind.CUSTOM_LAYOUT) {
                var sizes = children.stream().map(child -> new CustomWidget.Size(child.width, child.height)).toList();
                var positions = List.copyOf(node.customLayout().arrange(content, sizes, node.gap()));
                if (positions.size() != children.size()) throw new IllegalStateException("Custom layout must place every child: " + node.id());
                for (int i = 0; i < children.size(); i++) {
                    Measured child = children.get(i);
                    Rect position = positions.get(i);
                    if (child.node.kind() == UI.Kind.SLOT && (position.width() != child.width || position.height() != child.height)) {
                        throw new IllegalStateException("Custom layout cannot resize a slot: " + child.node.id());
                    }
                    child.arrange(position, node.id(), childClip, entries);
                }
            } else if (tracks != null) {
                arrangeGrid(content, childClip, entries);
            } else {
                arrangeFlex(content, childClip, entries);
            }
        }

        private void arrangeGrid(Rect content, Rect clip, List<Entry> entries) {
            int index = 0;
            int y = content.y();
            for (int rowHeight : tracks.rows) {
                int x = content.x();
                for (int colWidth : tracks.columns) {
                    if (index == children.size()) {
                        return;
                    }
                    children.get(index++).arrange(x, y, node.id(), clip, entries);
                    x += colWidth + node.gap();
                }
                y += rowHeight + node.gap();
            }
        }

        private void arrangeFlex(Rect content, Rect clip, List<Entry> entries) {
            boolean row = node.kind() == UI.Kind.ROW;
            int available = row ? content.width() : content.height();
            int[] sizes = distribute(children, Math.max(0, available - gapSize(children.size(), node.gap())), row);
            int cursor = row ? content.x() : content.y();
            for (int i = 0; i < children.size(); i++) {
                Measured child = children.get(i);
                Rect b = row
                        ? new Rect(cursor, content.y() + Math.max(0, (content.height() - child.height) / 2), sizes[i], child.height)
                        : new Rect(content.x(), cursor, child.width, sizes[i]);
                child.arrange(b, node.id(), clip, entries);
                cursor += sizes[i] + node.gap();
            }
        }
    }

    private static int[] distribute(List<Measured> children, int available, boolean row) {
        int count = children.size();
        int[] sizes = children.stream().mapToInt(child -> row ? child.width : child.height).toArray();
        int delta = available - Arrays.stream(sizes).sum();
        boolean grow = delta > 0;
        int remaining = Math.abs(delta);
        int[] weights = new int[count];
        int[] capacities = new int[count];
        for (int i = 0; i < count; i++) {
            UI.Node child = children.get(i).node;
            UI.Size size = row ? child.width() : child.height();
            weights[i] = grow ? child.grow() : child.shrink();
            capacities[i] = grow ? size.max() - sizes[i] : sizes[i] - size.min();
        }
        while (remaining > 0) {
            long weight = 0;
            for (int i = 0; i < count; i++) {
                if (capacities[i] > 0) {
                    weight += weights[i];
                }
            }
            if (weight == 0) {
                break;
            }

            int budget = remaining;
            long totalWeight = weight;
            boolean capped = false;
            List<Integer> remainders = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                if (weights[i] == 0 || capacities[i] == 0) {
                    continue;
                }
                int share = (int) ((long) budget * weights[i] / weight);
                int change = Math.min(share, capacities[i]);
                sizes[i] += grow ? change : -change;
                capacities[i] -= change;
                remaining -= change;
                if (capacities[i] == 0) {
                    capped = true;
                } else {
                    remainders.add(i);
                }
            }

            if (!capped && remaining > 0) {
                // Stable sort awards indivisible pixels by largest remainder, then child order.
                remainders.sort(Comparator.<Integer>comparingLong(i -> (long) budget * weights[i] % totalWeight).reversed());
                for (int i : remainders) {
                    sizes[i] += grow ? 1 : -1;
                    if (--remaining == 0) {
                        break;
                    }
                }
            }
        }
        return sizes;
    }

    static Measured measure(UI.Node node, ToIntFunction<String> textWidth) {
        List<Measured> children = new ArrayList<>();
        for (UI.Node child : node.children()) {
            children.add(measure(child, textWidth));
        }
        int width;
        int height;
        Tracks tracks = null;
        switch (node.kind()) {
            case ROW -> {
                width = sum(children.stream().mapToInt(Measured::width).toArray(), node.gap());
                height = children.stream().mapToInt(Measured::height).max().orElse(0);
            }
            case PANEL, COLUMN -> {
                width = children.stream().mapToInt(Measured::width).max().orElse(0);
                height = sum(children.stream().mapToInt(Measured::height).toArray(), node.gap());
            }
            case GRID -> {
                tracks = Tracks.measure(node.columns(), children);
                width = sum(tracks.columns, node.gap());
                height = sum(tracks.rows, node.gap());
            }
            case LABEL -> {
                width = textWidth.applyAsInt(node.text());
                height = 10;
            }
            case BUTTON -> {
                width = Math.addExact(textWidth.applyAsInt(node.text()), 12);
                height = 16;
            }
            case SLOT -> {
                width = 18;
                height = 18;
            }
            case PROGRESS_ARROW -> {
                width = 24;
                height = 16;
            }
            case FUEL_INDICATOR -> {
                width = 14;
                height = 14;
            }
            case PROGRESS_BAR -> {
                width = 64;
                height = 8;
            }
            case FLUID_TANK -> {
                width = 18;
                height = 48;
            }
            case ENERGY_BAR -> {
                width = 120;
                height = 16;
            }
            case RESOURCE_LABEL -> {
                width = 120;
                height = 10;
            }
            case CUSTOM -> {
                var size = node.customWidget().measure(textWidth);
                width = size.width();
                height = size.height();
            }
            case CUSTOM_LAYOUT -> {
                var sizes = children.stream().map(child -> new CustomWidget.Size(child.width, child.height)).toList();
                var size = node.customLayout().measure(sizes, node.gap());
                width = size.width();
                height = size.height();
            }
            default -> throw new IllegalStateException("Unhandled widget kind: " + node.kind());
        }
        return new Measured(node, node.width().resolve(Math.toIntExact(width + 2L * node.padding())),
                node.height().resolve(Math.toIntExact(height + 2L * node.padding())), children, tracks);
    }

    private static int sum(int[] sizes, int gap) {
        return Math.toIntExact(Arrays.stream(sizes).asLongStream().sum() + gapSize(sizes.length, gap));
    }

    private static int gapSize(int count, int gap) {
        return Math.multiplyExact(Math.max(0, count - 1), gap);
    }
}
