package io.github.micaui.core;

import java.util.List;
import java.util.function.ToIntFunction;

/** Shared layout for the real furnace menu and the Headless sample. */
public final class FurnaceUi {
    public static final int INPUT = 0;
    public static final int FUEL = 1;
    public static final int OUTPUT = 2;
    public static final int PLAYER_START = 3;

    private FurnaceUi() {}

    public static UiSession open(ToIntFunction<String> textWidth, Binding<Double> progress, Binding<Double> fuel) {
        var root = UI.panel("furnace").padding(8).gap(6).children(
                UI.label("title", "Furnace"),
                UI.row("machine").gap(8).children(
                        UI.column("heat").gap(2).children(UI.slot("input", INPUT),
                                UI.fuelIndicator("burning", fuel), UI.slot("fuel", FUEL)),
                        UI.progressArrow("progress", progress),
                        UI.slot("output", OUTPUT)),
                UI.label("inventory-label", "Inventory"),
                UI.playerInventory(PLAYER_START)).build();
        return new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), textWidth);
    }
}
