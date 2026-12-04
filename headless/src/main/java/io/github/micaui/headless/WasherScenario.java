package io.github.micaui.headless;

import io.github.micaui.core.UiSession;
import io.github.micaui.core.WasherUi;
import java.util.Objects;

/** Headless regression for floating window input and slot geometry. */
final class WasherScenario {
    private WasherScenario() {}

    static void run(UiSession session) {
        var simulation = new Simulation(session, id -> WasherUi.action(session, id));
        var input = simulation.frame().view("input").bounds();
        double x = input.x() + input.width() / 2.0;
        double y = input.y() + input.height() / 2.0;
        requireSlot(simulation.clickAt(x, y, 0), WasherUi.INPUT);

        var opened = simulation.click("show-service");
        require(opened.actions().contains("show-service"), "Service button did not activate");
        var before = simulation.frame().view("service-slot");
        require(before != null, "Service window did not open");
        var blocked = simulation.clickAt(x, y, 0);
        require(blocked.consumed() && blocked.slotId() == null && blocked.actions().isEmpty(),
                "Floating window leaked input to the covered slot");

        var service = simulation.frame().windows().getLast();
        var moved = simulation.dragWindow(WasherUi.SERVICE_WINDOW, 120, 60);
        require(moved.x() == service.bounds().x() + 120 && moved.y() == service.bounds().y() + 60,
                "Service window did not move by the requested amount");
        requireSlot(simulation.click("service-slot", 1), WasherUi.SERVICE);
        requireSlot(simulation.clickAt(x, y, 0), WasherUi.INPUT);

        require(simulation.escape(), "Escape did not close the floating window");
        require(simulation.frame().view("service-slot") == null, "Closed window left a slot in the frame");
        simulation.click("show-service");
        require(simulation.frame().windows().getLast().bounds().equals(moved), "Reopened window lost its position");
    }

    private static void requireSlot(Simulation.Click click, int id) {
        require(!click.consumed() && Objects.equals(click.slotId(), id) && click.actions().isEmpty(),
                "Expected slot " + id + ", got " + click);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }
}
