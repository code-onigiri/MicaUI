package io.github.micaui.core;

import java.util.List;
import java.util.function.ToIntFunction;

/** Shared view for the resource monitor demo. */
public final class ResourceMonitorUi {
    public static final int WATER_COLOR = 0xff367ad0;
    public static final int ENERGY_COLOR = 0xffb23c37;

    private ResourceMonitorUi() {}

    public static UiSession open(ToIntFunction<String> textWidth, Binding<ResourceAmount> water,
                                 Binding<ResourceAmount> energy) {
        return open(textWidth, water, energy, Binding.constant(new SteamReading(4_500_000_000L, 450)));
    }

    public static UiSession open(ToIntFunction<String> textWidth, Binding<ResourceAmount> water,
                                 Binding<ResourceAmount> energy, Binding<SteamReading> steam) {
        var root = UI.panel("resources").padding(8).gap(6).children(
                UI.label("title", "Resource monitor"),
                UI.row("gauges").gap(8).children(UI.fluidTank("water", water).tickMarks(4),
                        UI.column("readings").gap(4).children(
                                UI.label("water-label", "Water"),
                                UI.resourceLabel("water-amount", water),
                                UI.label("energy-label", "Energy"),
                                UI.energyBar("energy", energy))),
                UI.custom("steam", new CustomWidget() {
                    @Override public Size measure(ToIntFunction<String> width) {
                        return new Size(width.applyAsInt("Steam: 0000000000 / 5000000000 units, 000 K"), 10);
                    }

                    @Override public void render(Painter painter, Rect bounds) {
                        SteamReading value = steam.read();
                        painter.text("Steam: " + value.display().label() + ", " + value.temperature() + " K",
                                bounds.x(), bounds.y() + 1, 0xff303030, false);
                    }

                    @Override public PreviewSupport previewSupport() { return PreviewSupport.FULL; }
                }))
                .build();
        return new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), textWidth);
    }
}
