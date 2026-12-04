package io.github.micaui.headless;

import io.github.micaui.core.Rect;
import io.github.micaui.core.UI;
import io.github.micaui.core.UiSession;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

/** Drives the same UI input handlers as a screen, in logical GUI pixels. */
public final class Simulation {
    /** Slot ID is present when the click would be offered to the native menu. */
    public record Click(boolean consumed, Integer slotId, List<String> actions) {
        public Click {
            actions = List.copyOf(actions);
        }
    }

    private final UiSession session;
    private final Consumer<String> action;

    public Simulation(UiSession session, Consumer<String> action) {
        this.session = Objects.requireNonNull(session);
        this.action = Objects.requireNonNull(action);
    }

    public UiSession.Frame frame() {
        return session.frame();
    }

    /** Clicks the center of the widget's visible clip, through normal hit testing. */
    public Click click(String widgetId, int button) {
        var view = frame().view(widgetId);
        if (view == null || !view.visible()) {
            throw new IllegalArgumentException("Widget is not visible: " + widgetId);
        }
        if (view.node().kind() != UI.Kind.BUTTON && view.node().kind() != UI.Kind.CUSTOM
                && view.node().kind() != UI.Kind.SLOT) {
            throw new IllegalArgumentException("Widget has no pointer input: " + widgetId);
        }
        Rect clip = view.clip();
        double x = clip.x() + clip.width() / 2.0;
        double y = clip.y() + clip.height() / 2.0;
        var window = frame().windowAt(x, y);
        if (window == null || !window.id().equals(view.windowId())) {
            throw new IllegalArgumentException("Widget center is blocked: " + widgetId);
        }
        return clickAt(x, y, button);
    }

    public Click click(String widgetId) {
        return click(widgetId, 0);
    }

    public Click clickAt(double x, double y, int button) {
        var slot = frame().slotAt(x, y);
        var actions = new ArrayList<String>();
        boolean consumed = session.press(x, y, button, id -> {
            actions.add(id);
            action.accept(id);
        });
        session.release(x, y, button);
        session.applyPendingLayout();
        return new Click(consumed, !consumed && slot != null ? slot.node().slotId() : null, actions);
    }

    public Rect dragWindow(String windowId, int dx, int dy) {
        var window = window(windowId);
        if (!window.floating() || window.pinned()) {
            throw new IllegalArgumentException("Window cannot be dragged: " + windowId);
        }
        double x = window.bounds().x() + 5;
        double y = window.bounds().y() + 5;
        if (!window.equals(frame().windowAt(x, y))) {
            throw new IllegalArgumentException("Window title is blocked: " + windowId);
        }
        session.press(x, y, 0, action);
        try {
            if (!session.drag(x + dx, y + dy)) {
                throw new IllegalStateException("Window did not capture the drag: " + windowId);
            }
        } finally {
            session.release(x + dx, y + dy, 0);
        }
        session.applyPendingLayout();
        return window(windowId).bounds();
    }

    public boolean escape() {
        boolean handled = session.escape();
        session.applyPendingLayout();
        return handled;
    }

    public boolean moveFocus(boolean reverse) {
        return session.moveFocus(reverse);
    }

    public boolean activateFocused() {
        boolean handled = session.activateFocused(action);
        session.applyPendingLayout();
        return handled;
    }

    private UiSession.WindowView window(String id) {
        return frame().windows().stream().filter(window -> window.id().equals(id)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Window is not open: " + id));
    }
}
