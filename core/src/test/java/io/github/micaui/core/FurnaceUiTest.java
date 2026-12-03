package io.github.micaui.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class FurnaceUiTest {
    @Test
    void liveProgressAndFuelReadFromTheSameLayoutOnEachRender() {
        var progress = new AtomicReference<>(0.45);
        var fuel = new AtomicReference<>(0.65);
        var session = FurnaceUi.open(s -> s.length() * 6, progress::get, fuel::get);
        session.resize(427, 240);
        var frame = session.frame();
        var painter = new CapturePainter();
        Painter.draw(frame, painter, 0);
        assertEquals(11, painter.arrow);
        assertEquals(10, painter.flame);
        assertEquals(FurnaceUi.FUEL, frame.view("fuel").node().slotId());

        progress.set(1.0);
        fuel.set(0.0);
        Painter.draw(session.frame(), painter, 0);
        assertSame(frame, session.frame());
        assertEquals(24, painter.arrow);
        assertEquals(0, painter.flame);
    }

    @Test
    void fluidFillsUpwardAndEnergyFillsAcrossFromTheirReadOnlyBindings() {
        int blue = 0xff1166dd;
        int amber = 0xffefa030;
        var root = UI.row("gauges").gap(3).children(
                UI.fluidTank("water", Binding.constant(new ResourceAmount(250, 1000, "mB", blue))),
                UI.energyBar("energy", Binding.constant(new ResourceAmount(50, 100, "FE", amber)))).build();
        var session = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), String::length);
        session.resize(427, 240);
        var frame = session.frame();
        var painter = new CapturePainter();
        Painter.draw(frame, painter, 0);

        Rect tank = frame.view("water").bounds().inset(1);
        Rect energy = frame.view("energy").bounds().inset(1);
        assertEquals(new Rect(tank.x(), tank.bottom() - 12, tank.width(), 12), painter.fills.get(blue));
        assertEquals(new Rect(energy.x(), energy.y(), 59, energy.height()), painter.fills.get(amber));
        assertEquals("50 / 100 FE", painter.label);
        assertEquals(0.0, new ResourceAmount(0, 0, "mB", blue).fraction());
        assertEquals(1.0, new ResourceAmount(100, 50, "FE", amber).fraction());
    }

    @Test
    void onlyTheConfiguredTankDrawsTicksAtQuarterIntervals() {
        var water = Binding.constant(new ResourceAmount(250, 1000, "mB", 0xff1166dd));
        var root = UI.row("tanks").gap(3).children(UI.fluidTank("plain", water),
                UI.fluidTank("marked", water).tickMarks(4)).build();
        var session = new UiSession(List.of(new UiSession.Window("main", "", root, 0, 0, false)), String::length);
        session.resize(427, 240);
        var painter = new CapturePainter();
        Painter.draw(session.frame(), painter, 0);
        Rect inner = session.frame().view("marked").bounds().inset(1);
        assertEquals(List.of(
                new Rect(inner.right() - 4, inner.bottom() - 12, 4, 1),
                new Rect(inner.right() - 4, inner.bottom() - 23, 4, 1),
                new Rect(inner.right() - 4, inner.bottom() - 35, 4, 1)), painter.ticks);
        assertThrows(IllegalArgumentException.class, () -> UI.fluidTank("invalid", water).tickMarks(1).build());
    }

    private static final class CapturePainter implements Painter {
        final Map<Integer, Rect> fills = new HashMap<>();
        final List<Rect> ticks = new ArrayList<>();
        int arrow;
        int flame;
        String label;

        @Override
        public void fill(Rect bounds, int argb) {
            fills.put(argb, bounds);
            if (argb == 0xffdddddd) {
                ticks.add(bounds);
            }
        }

        @Override
        public void text(String value, int x, int y, int argb, boolean shadow) {
            label = value;
        }

        @Override
        public void button(Rect bounds) {}

        @Override
        public void progressArrow(Rect bounds, int fill) {
            arrow = fill;
        }

        @Override
        public void fuelIndicator(Rect bounds, int fill) {
            flame = fill;
        }
    }
}
