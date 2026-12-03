package io.github.micaui.core;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Java builders for immutable UI definitions. Builders can be reused after build(). */
public final class UI {
    private UI() {}

    public enum Kind {
        PANEL, ROW, COLUMN, GRID, LABEL, BUTTON, SLOT,
        PROGRESS_ARROW, FUEL_INDICATOR, PROGRESS_BAR, FLUID_TANK, ENERGY_BAR, RESOURCE_LABEL, CUSTOM, CUSTOM_LAYOUT
    }

    /** Preferred size of -1 uses the measured content size. Sizes include padding. */
    public record Size(int preferred, int min, int max) {
        public static final Size AUTO = new Size(-1, 0, Integer.MAX_VALUE);

        public Size {
            if (preferred < -1 || min < 0 || max < min) {
                throw new IllegalArgumentException("Invalid size constraints");
            }
        }

        int resolve(int natural) {
            return Math.clamp(preferred == -1 ? natural : preferred, min, max);
        }
    }

    public record Node(String id, Kind kind, String text, int padding, int gap,
                       int slotId, List<Node> children, Size width, Size height, int grow, int shrink, int columns,
                       Binding<Double> fraction, Binding<ResourceAmount> resource, int tickDivisions,
                       CustomWidget customWidget, CustomLayout customLayout) {
        public Node(String id, Kind kind, String text, int padding, int gap, int slotId, List<Node> children,
                    Size width, Size height, int grow, int shrink, int columns, Binding<Double> fraction,
                    Binding<ResourceAmount> resource, int tickDivisions) {
            this(id, kind, text, padding, gap, slotId, children, width, height, grow, shrink, columns,
                    fraction, resource, tickDivisions, null, null);
        }
        public Node(String id, Kind kind, String text, int padding, int gap, int slotId, List<Node> children) {
            this(id, kind, text, padding, gap, slotId, children, Size.AUTO, Size.AUTO, 0, 0, 0, null, null, 0);
        }

        public Node(String id, Kind kind, String text, int padding, int gap, int slotId, List<Node> children,
                    Size width, Size height, int grow, int shrink, int columns) {
            this(id, kind, text, padding, gap, slotId, children, width, height, grow, shrink, columns, null, null, 0);
        }

        public Node(String id, Kind kind, String text, int padding, int gap, int slotId, List<Node> children,
                    Size width, Size height, int grow, int shrink, int columns, Binding<Double> fraction,
                    Binding<ResourceAmount> resource) {
            this(id, kind, text, padding, gap, slotId, children, width, height, grow, shrink, columns,
                    fraction, resource, 0);
        }

        public Node {
            Objects.requireNonNull(id);
            Objects.requireNonNull(kind);
            Objects.requireNonNull(text);
            Objects.requireNonNull(width);
            Objects.requireNonNull(height);
            children = List.copyOf(children);
            if (id.isBlank() || padding < 0 || gap < 0 || (kind == Kind.SLOT && slotId < 0)) {
                throw new IllegalArgumentException("Invalid node: " + id);
            }
            if (!children.isEmpty() && kind != Kind.PANEL && kind != Kind.ROW && kind != Kind.COLUMN
                    && kind != Kind.GRID && kind != Kind.CUSTOM_LAYOUT) {
                throw new IllegalArgumentException("Leaf cannot have children: " + id);
            }
            if ((kind == Kind.FLUID_TANK || kind == Kind.ENERGY_BAR || kind == Kind.RESOURCE_LABEL) && resource == null) {
                throw new IllegalArgumentException("Resource gauge requires a binding: " + id);
            }
            if (tickDivisions != 0 && (kind != Kind.FLUID_TANK || tickDivisions < 2)) {
                throw new IllegalArgumentException("Tank tick marks require at least two divisions: " + id);
            }
            if (grow < 0 || shrink < 0 || (kind == Kind.GRID ? columns < 1 : columns != 0)) {
                throw new IllegalArgumentException("Invalid layout properties: " + id);
            }
            if ((kind == Kind.CUSTOM) != (customWidget != null) || (kind == Kind.CUSTOM_LAYOUT) != (customLayout != null)) {
                throw new IllegalArgumentException("Custom implementation does not match widget kind: " + id);
            }
            if ((kind == Kind.SLOT || kind == Kind.PROGRESS_ARROW || kind == Kind.FUEL_INDICATOR)
                    && (!width.equals(Size.AUTO) || !height.equals(Size.AUTO) || grow != 0 || shrink != 0)) {
                throw new IllegalArgumentException("This widget uses fixed intrinsic dimensions: " + id);
            }
        }
    }

    public static Builder panel(String id) {
        return new Builder(id, Kind.PANEL, "", -1);
    }

    public static Builder row(String id) {
        return new Builder(id, Kind.ROW, "", -1);
    }

    public static Builder column(String id) {
        return new Builder(id, Kind.COLUMN, "", -1);
    }

    public static Builder grid(String id, int columns) {
        Builder builder = new Builder(id, Kind.GRID, "", -1);
        builder.columns = columns;
        return builder;
    }

    public static Builder label(String id, String text) {
        return new Builder(id, Kind.LABEL, text, -1);
    }

    public static Builder button(String id, String text) {
        return new Builder(id, Kind.BUTTON, text, -1);
    }

    public static Builder custom(String id, CustomWidget widget) {
        Builder builder = new Builder(id, Kind.CUSTOM, "", -1);
        builder.customWidget = Objects.requireNonNull(widget);
        return builder;
    }

    public static Builder customLayout(String id, CustomLayout layout) {
        Builder builder = new Builder(id, Kind.CUSTOM_LAYOUT, "", -1);
        builder.customLayout = Objects.requireNonNull(layout);
        return builder;
    }

    public static Builder component(Component component) {
        return Objects.requireNonNull(Objects.requireNonNull(component).create(), "Component returned null");
    }

    /** Binds a view to the index assigned by the server menu. */
    public static Builder slot(String id, int slotId) {
        return new Builder(id, Kind.SLOT, "", slotId);
    }

    public static Builder progressArrow(String id) {
        return new Builder(id, Kind.PROGRESS_ARROW, "", -1);
    }

    public static Builder progressArrow(String id, Binding<Double> progress) {
        return fraction(progressArrow(id), progress);
    }

    public static Builder fuelIndicator(String id, Binding<Double> remaining) {
        return fraction(new Builder(id, Kind.FUEL_INDICATOR, "", -1), remaining);
    }

    public static Builder progressBar(String id, Binding<Double> progress) {
        return fraction(new Builder(id, Kind.PROGRESS_BAR, "", -1), progress);
    }

    public static Builder fluidTank(String id, Binding<ResourceAmount> value) {
        return resource(new Builder(id, Kind.FLUID_TANK, "", -1), value);
    }

    public static Builder energyBar(String id, Binding<ResourceAmount> value) {
        return resource(new Builder(id, Kind.ENERGY_BAR, "", -1), value);
    }

    public static Builder resourceLabel(String id, Binding<ResourceAmount> value) {
        return resource(new Builder(id, Kind.RESOURCE_LABEL, "", -1), value);
    }

    private static Builder resource(Builder builder, Binding<ResourceAmount> value) {
        builder.resource = Objects.requireNonNull(value);
        return builder;
    }

    private static Builder fraction(Builder builder, Binding<Double> value) {
        builder.fraction = Objects.requireNonNull(value);
        return builder;
    }

    public static Builder playerInventory(int firstSlot) {
        Builder[] slots = new Builder[36];
        for (int i = 0; i < slots.length; i++) {
            slots[i] = slot("player-" + i, firstSlot + i);
        }
        return grid("inventory", 9).children(slots);
    }

    public static final class Builder {
        private final String id;
        private final Kind kind;
        private final String text;
        private final int slotId;
        private final List<Node> children = new ArrayList<>();
        private int padding;
        private int gap;
        private int width = -1;
        private int height = -1;
        private int minWidth;
        private int minHeight;
        private int maxWidth = Integer.MAX_VALUE;
        private int maxHeight = Integer.MAX_VALUE;
        private int grow;
        private int shrink;
        private int columns;
        private Binding<Double> fraction;
        private Binding<ResourceAmount> resource;
        private int tickDivisions;
        private CustomWidget customWidget;
        private CustomLayout customLayout;

        private Builder(String id, Kind kind, String text, int slotId) {
            this.id = id;
            this.kind = kind;
            this.text = text;
            this.slotId = slotId;
        }

        public Builder padding(int pixels) {
            padding = pixels;
            return this;
        }

        public Builder gap(int pixels) {
            gap = pixels;
            return this;
        }

        /** Divides a fluid tank into equal intervals. Zero disables marks. */
        public Builder tickMarks(int divisions) {
            tickDivisions = divisions;
            return this;
        }

        public Builder width(int pixels) {
            width = pixels;
            return this;
        }

        public Builder height(int pixels) {
            height = pixels;
            return this;
        }

        public Builder minWidth(int pixels) {
            minWidth = pixels;
            return this;
        }

        public Builder minHeight(int pixels) {
            minHeight = pixels;
            return this;
        }

        public Builder maxWidth(int pixels) {
            maxWidth = pixels;
            return this;
        }

        public Builder maxHeight(int pixels) {
            maxHeight = pixels;
            return this;
        }

        public Builder grow(int weight) {
            grow = weight;
            return this;
        }

        public Builder shrink(int weight) {
            shrink = weight;
            return this;
        }

        public Builder children(Builder... builders) {
            for (Builder builder : builders) {
                children.add(builder.build());
            }
            return this;
        }

        public Node build() {
            return new Node(id, kind, text, padding, gap, slotId, children,
                    new Size(width, minWidth, maxWidth), new Size(height, minHeight, maxHeight),
                    grow, shrink, columns, fraction, resource, tickDivisions, customWidget, customLayout);
        }
    }
}
