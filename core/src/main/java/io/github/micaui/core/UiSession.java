package io.github.micaui.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/** Client-local window state and a shared layout snapshot for input and rendering. */
public final class UiSession {
    private static final int HEADER = 17;

    public record Window(String id, String title, UI.Node root, int x, int y, boolean floating, boolean modal, boolean popup, boolean sideTab) {
        public Window(String id, String title, UI.Node root, int x, int y, boolean floating) {
            this(id, title, root, x, y, floating, false, false, false);
        }

        public Window(String id, String title, UI.Node root, int x, int y, boolean floating, boolean modal) {
            this(id, title, root, x, y, floating, modal, false, false);
        }

        public Window(String id, String title, UI.Node root, int x, int y, boolean floating, boolean modal, boolean popup) {
            this(id, title, root, x, y, floating, modal, popup, false);
        }

        /** A permanently visible, headerless panel positioned relative to the main window. */
        public static Window sideTab(String id, UI.Node root, int x, int y) {
            return new Window(id, "", root, x, y, true, false, false, true);
        }

        public Window {
            Objects.requireNonNull(id);
            Objects.requireNonNull(title);
            Objects.requireNonNull(root);
            if ((modal || popup || sideTab) && !floating || (modal && popup) || sideTab && (modal || popup)) {
                throw new IllegalArgumentException("Modal and popup windows must be floating and mutually exclusive");
            }
        }
    }

    public record View(String windowId, UI.Node node, Rect bounds, String parentId, boolean visible, Rect clip) {
        public View(String windowId, UI.Node node, Rect bounds, String parentId, boolean visible) {
            this(windowId, node, bounds, parentId, visible, bounds);
        }
    }
    public record WindowView(String id, String title, Rect bounds, boolean floating, boolean modal, boolean popup) {
        public WindowView(String id, String title, Rect bounds, boolean floating) {
            this(id, title, bounds, floating, false, false);
        }
        public WindowView(String id, String title, Rect bounds, boolean floating, boolean modal) {
            this(id, title, bounds, floating, modal, false);
        }
    }
    public record Frame(List<WindowView> windows, List<View> views) {
        public Frame {
            windows = List.copyOf(windows);
            views = List.copyOf(views);
        }

        public WindowView windowAt(double x, double y) {
            for (int i = windows.size() - 1; i >= 0; i--) {
                WindowView window = windows.get(i);
                if (window.bounds().contains(x, y) || window.modal() || window.popup()) {
                    return window;
                }
            }
            return null;
        }

        public View view(String id) {
            for (View view : views) {
                if (view.node().id().equals(id)) {
                    return view;
                }
            }
            return null;
        }

        public View slotAt(double x, double y) {
            WindowView window = windowAt(x, y);
            if (window == null) {
                return null;
            }
            for (View view : views) {
                if (view.visible() && view.node().kind() == UI.Kind.SLOT
                        && view.windowId().equals(window.id()) && view.bounds().contains(x, y)) {
                    return view;
                }
            }
            return null;
        }
    }

    private static final class WindowState {
        final Window definition;
        final Layout.Measured content;
        final int width;
        int x;
        int y;
        boolean open;

        WindowState(Window window, ToIntFunction<String> textWidth, boolean open) {
            definition = window;
            content = Layout.measure(window.root(), textWidth);
            width = window.floating() && !window.sideTab() ? Math.max(content.width(), textWidth.applyAsInt(window.title()) + 26)
                    : content.width();
            x = window.x();
            y = window.y();
            this.open = open;
        }

        int height() {
            return content.height() + (definition.floating() && !definition.sideTab() ? HEADER : 0);
        }
    }

    private final List<WindowState> windows = new ArrayList<>();
    private Rect viewport = new Rect(0, 0, 0, 0);
    private Frame frame;
    private WindowState capture;
    private double dragX;
    private double dragY;
    private String focusedId;
    private boolean keyboardFocus;

    public UiSession(List<Window> definitions, ToIntFunction<String> textWidth) {
        Set<String> ids = new HashSet<>();
        Set<Integer> slots = new HashSet<>();
        boolean hasMain = false;
        for (Window window : definitions) {
            if (!ids.add(window.id())) {
                throw new IllegalArgumentException("Duplicate window id: " + window.id());
            }
            validate(window.root(), ids, slots);
            if (!window.floating()) {
                if (hasMain || !windows.isEmpty()) {
                    throw new IllegalArgumentException("The main window must appear first");
                }
                hasMain = true;
            }
            WindowState state = new WindowState(window, textWidth, !window.floating() || window.sideTab());
            if (window.sideTab() && hasMain) {
                int index = 1;
                while (index < windows.size() && windows.get(index).definition.sideTab()) index++;
                windows.add(index, state);
            } else {
                windows.add(state);
            }
        }
        if (!hasMain) {
            throw new IllegalArgumentException("A main window is required");
        }
    }

    private static void validate(UI.Node node, Set<String> ids, Set<Integer> slots) {
        if (!ids.add(node.id())) {
            throw new IllegalArgumentException("Duplicate widget id: " + node.id());
        }
        if (node.kind() == UI.Kind.SLOT && (!slots.add(node.slotId()) || node.padding() != 0)) {
            throw new IllegalArgumentException("Slot view must be unique and unpadded: " + node.id());
        }
        for (UI.Node child : node.children()) {
            validate(child, ids, slots);
        }
    }

    public void resize(int width, int height) {
        Rect resized = new Rect(0, 0, width, height);
        if (!resized.equals(viewport)) {
            cancelDrag();
            viewport = resized;
            frame = null;
        }
    }

    /** Position relative to the centered main window, in logical GUI pixels. */
    public record WindowPosition(int x, int y) {}

    public Map<String, WindowPosition> windowPositions() {
        Map<String, WindowPosition> result = new LinkedHashMap<>();
        Rect main = bounds(windows.getFirst());
        for (WindowState state : windows) {
            if (state.definition.floating() && !state.definition.modal() && !state.definition.popup() && !state.definition.sideTab()) {
                Rect current = bounds(state);
                result.put(state.definition.id(), new WindowPosition(current.x() - main.x(), current.y() - main.y()));
            }
        }
        return Map.copyOf(result);
    }

    /** Applies known floating-window positions without reopening windows or restoring input state. */
    public void restoreWindowPositions(Map<String, WindowPosition> positions) {
        Objects.requireNonNull(positions);
        cancelDrag();
        for (WindowState state : windows) {
            WindowPosition position = positions.get(state.definition.id());
            if (position != null && state.definition.floating() && !state.definition.modal() && !state.definition.popup() && !state.definition.sideTab()) {
                state.x = position.x();
                state.y = position.y();
            }
        }
        frame = null;
    }

    public void toggle(String id) {
        WindowState state = state(id);
        if (!state.definition.floating() || state.definition.sideTab()) {
            throw new IllegalArgumentException("The main window and side tabs cannot be toggled");
        }
        if (state.open) {
            close(state);
        } else {
            cancelDrag();
            if (state.definition.modal()) {
                // A popup from the previous interaction cannot remain above a new modal.
                for (WindowState candidate : windows) {
                    if (candidate.open && candidate.definition.popup()) close(candidate);
                }
            }
            state.open = true;
            raise(state);
        }
    }

    private WindowState state(String id) {
        return windows.stream().filter(state -> state.definition.id().equals(id)).findFirst().orElseThrow();
    }

    private void raise(WindowState state) {
        if (state.definition.floating()) {
            windows.remove(state);
            int index = windows.size();
            if (!state.definition.modal() && !state.definition.popup()) {
                for (int i = 0; i < windows.size(); i++) {
                    if (windows.get(i).open && (windows.get(i).definition.modal() || windows.get(i).definition.popup())) {
                        index = i;
                        break;
                    }
                }
            }
            windows.add(index, state);
            frame = null;
        }
    }

    private void close(WindowState state) {
        state.open = false;
        if (capture == state) {
            cancelDrag();
        }
        frame = null;
    }

    public boolean escape() {
        for (int i = windows.size() - 1; i >= 0; i--) {
            WindowState state = windows.get(i);
            if (state.open && state.definition.popup()) {
                close(state);
                return true;
            }
        }
        for (int i = windows.size() - 1; i >= 0; i--) {
            WindowState state = windows.get(i);
            if (state.definition.floating() && !state.definition.sideTab() && state.open) {
                close(state);
                return true;
            }
        }
        return false;
    }

    /** Moves through fully visible buttons in layout order, wrapping at either end. */
    public boolean moveFocus(boolean reverse) {
        Frame current = frame();
        List<View> candidates = current.views().stream().filter(view -> canFocus(current, view)).toList();
        if (candidates.isEmpty()) {
            return false;
        }
        int index = focusedId == null ? -1 : candidates.indexOf(current.view(focusedId));
        int step = reverse ? -1 : 1;
        if (index < 0) {
            index = reverse ? candidates.size() : -1;
        }
        focusedId = candidates.get(Math.floorMod(index + step, candidates.size())).node().id();
        keyboardFocus = true;
        return true;
    }

    public String focusedId() {
        frame(); // Revalidate after resize, drag or visibility changes.
        return focusedId;
    }

    public String focusIndicatorId() {
        String id = focusedId();
        return keyboardFocus ? id : null;
    }

    public boolean activateFocused(Consumer<String> action) {
        String id = focusedId();
        if (id == null) {
            return false;
        }
        action.accept(id);
        return true;
    }

    private static boolean canFocus(Frame frame, View view) {
        if (!view.visible() || view.node().kind() != UI.Kind.BUTTON || !view.clip().equals(view.bounds())) {
            return false;
        }
        for (int i = frame.windows().size() - 1; i >= 0; i--) {
            WindowView window = frame.windows().get(i);
            if (window.id().equals(view.windowId())) {
                return true;
            }
            if (window.modal() || window.popup() || window.bounds().overlaps(view.bounds())) {
                return false;
            }
        }
        return false;
    }

    /**
     * Handles UI chrome and empty floating-window space. A false result lets the
     * host handle a slot gesture. Call before the host starts such a gesture.
     */
    public boolean press(double x, double y, int button, Consumer<String> action) {
        if (button == 0) {
            focusedId = null;
            keyboardFocus = false;
        }
        for (int i = windows.size() - 1; i >= 0; i--) {
            WindowState popup = windows.get(i);
            if (popup.open && popup.definition.popup()) {
                if (!bounds(popup).contains(x, y)) {
                    close(popup);
                    return true;
                }
                break;
            }
        }
        WindowView hit = frame().windowAt(x, y);
        if (hit == null) {
            return false;
        }
        if (frame().slotAt(x, y) != null) {
            // Slot gestures keep the same geometry and z-order until release.
            return false;
        }
        WindowState state = state(hit.id());
        if (button == 0 && hit.bounds().contains(x, y) && hit.floating() && y < hit.bounds().y() + HEADER) {
            if (x >= hit.bounds().right() - HEADER) {
                close(state);
            } else {
                raise(state);
                capture = state;
                dragX = x - hit.bounds().x();
                dragY = y - hit.bounds().y();
            }
            return true;
        }
        if (button == 0) {
            for (View view : frame().views()) {
                if (view.windowId().equals(hit.id()) && view.visible()
                        && view.node().kind() == UI.Kind.BUTTON && view.clip().contains(x, y)) {
                    if (canFocus(frame(), view)) {
                        focusedId = view.node().id();
                    }
                    action.accept(view.node().id());
                    return true;
                }
            }
        }
        return hit.floating();
    }

    public boolean drag(double x, double y) {
        if (capture == null) {
            return false;
        }
        Rect main = bounds(windows.getFirst());
        capture.x = (int) Math.round(x - dragX) - main.x();
        capture.y = (int) Math.round(y - dragY) - main.y();
        frame = null;
        return true;
    }

    public boolean cancelDrag() {
        boolean captured = capture != null;
        capture = null;
        return captured;
    }

    private Rect bounds(WindowState state) {
        int maxX = Math.max(0, viewport.width() - state.width);
        int maxY = Math.max(0, viewport.height() - state.height());
        if (!state.definition.floating()) {
            return new Rect(maxX / 2, maxY / 2, state.width, state.height());
        }
        Rect main = bounds(windows.getFirst());
        if (state.definition.sideTab()) {
            return new Rect((int) Math.clamp((long) main.x() + state.x, Integer.MIN_VALUE, Integer.MAX_VALUE),
                    (int) Math.clamp((long) main.y() + state.y, Integer.MIN_VALUE, Integer.MAX_VALUE),
                    state.width, state.height());
        }
        return new Rect((int) Math.clamp((long) main.x() + state.x, 0, maxX), (int) Math.clamp((long) main.y() + state.y, 0, maxY),
                state.width, state.height());
    }

    public Frame frame() {
        if (frame != null) {
            return frame;
        }
        List<WindowView> open = new ArrayList<>();
        List<View> views = new ArrayList<>();
        for (WindowState state : windows) {
            if (state.open) {
                Window window = state.definition;
                open.add(new WindowView(window.id(), window.title(), bounds(state), window.floating() && !window.sideTab(), window.modal(), window.popup()));
            }
        }
        for (int i = 0; i < open.size(); i++) {
            WindowView window = open.get(i);
            List<Layout.Entry> entries = new ArrayList<>();
            state(window.id()).content.arrange(window.bounds().x(),
                    window.bounds().y() + (window.floating() ? HEADER : 0), null,
                    viewport.intersection(window.bounds()), entries);
            for (Layout.Entry entry : entries) {
                boolean visible = entry.clip().width() > 0 && entry.clip().height() > 0;
                if (entry.node().kind() == UI.Kind.SLOT) {
                    // A native slot is atomic: hide the entire face on partial occlusion.
                    visible = visible && entry.clip().equals(entry.bounds());
                    for (int j = i + 1; visible && j < open.size(); j++) {
                        visible = !open.get(j).modal() && !open.get(j).bounds().overlaps(entry.bounds());
                    }
                }
                views.add(new View(window.id(), entry.node(), entry.bounds(), entry.parentId(), visible, entry.clip()));
            }
        }
        frame = new Frame(open, views);
        if (focusedId != null) {
            View focused = frame.view(focusedId);
            if (focused == null || !canFocus(frame, focused)) {
                focusedId = null;
            }
        }
        return frame;
    }
}
