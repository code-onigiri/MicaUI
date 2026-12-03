package io.github.micaui.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.IdentityHashMap;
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

    public record Window(String id, String title, UI.Node root, int x, int y, boolean floating, boolean modal, boolean popup, boolean sideTab, String ownerId) {
        public Window(String id, String title, UI.Node root, int x, int y, boolean floating) {
            this(id, title, root, x, y, floating, false, false, false, null);
        }

        public Window(String id, String title, UI.Node root, int x, int y, boolean floating, boolean modal) {
            this(id, title, root, x, y, floating, modal, false, false, null);
        }

        public Window(String id, String title, UI.Node root, int x, int y, boolean floating, boolean modal, boolean popup) {
            this(id, title, root, x, y, floating, modal, popup, false, null);
        }

        public Window(String id, String title, UI.Node root, int x, int y, boolean floating, boolean modal, boolean popup, boolean sideTab) {
            this(id, title, root, x, y, floating, modal, popup, sideTab, null);
        }

        /** Popup position is relative to its owner; closing the owner closes its descendants. */
        public static Window ownedPopup(String id, String title, UI.Node root, String ownerId, int x, int y) {
            return new Window(id, title, root, x, y, true, false, true, false, Objects.requireNonNull(ownerId));
        }

        /** A permanently visible, headerless panel positioned relative to the main window. */
        public static Window sideTab(String id, UI.Node root, int x, int y) {
            return new Window(id, "", root, x, y, true, false, false, true, null);
        }

        public Window {
            Objects.requireNonNull(id);
            Objects.requireNonNull(title);
            Objects.requireNonNull(root);
            if ((modal || popup || sideTab) && !floating || (modal && popup) || sideTab && (modal || popup)) {
                throw new IllegalArgumentException("Modal and popup windows must be floating and mutually exclusive");
            }
            if (ownerId != null && (!popup || ownerId.equals(id))) throw new IllegalArgumentException("Invalid popup owner: " + ownerId);
        }
    }

    public record View(String windowId, UI.Node node, Rect bounds, String parentId, boolean visible, Rect clip) {
        public View(String windowId, UI.Node node, Rect bounds, String parentId, boolean visible) {
            this(windowId, node, bounds, parentId, visible, bounds);
        }
    }
    public record WindowView(String id, String title, Rect bounds, boolean floating, boolean modal, boolean popup, boolean resizable, boolean pinnable, boolean pinned) {
        public WindowView(String id, String title, Rect bounds, boolean floating) {
            this(id, title, bounds, floating, false, false, false, false, false);
        }
        public WindowView(String id, String title, Rect bounds, boolean floating, boolean modal) {
            this(id, title, bounds, floating, modal, false, false, false, false);
        }
        public WindowView(String id, String title, Rect bounds, boolean floating, boolean modal, boolean popup) {
            this(id, title, bounds, floating, modal, popup, false, false, false);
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
        UI.Node root;
        Layout.Measured content;
        final int titleWidth;
        int width;
        int height;
        boolean customSize;
        boolean resizable;
        boolean pinnable;
        boolean pinned;
        int x;
        int y;
        boolean open;

        WindowState(Window window, ToIntFunction<String> textWidth, boolean open) {
            definition = window;
            root = window.root();
            content = Layout.measure(root, textWidth);
            titleWidth = textWidth.applyAsInt(window.title());
            width = window.floating() && !window.sideTab() ? Math.max(content.width(), titleWidth + 26)
                    : content.width();
            height = content.height() + (window.floating() && !window.sideTab() ? HEADER : 0);
            x = window.x();
            y = window.y();
            this.open = open;
        }

        int height() {
            return height;
        }
    }

    private final List<WindowState> windows = new ArrayList<>();
    private final ToIntFunction<String> textWidth;
    private Rect viewport = new Rect(0, 0, 0, 0);
    private Frame frame;
    private WindowState capture;
    private boolean resizeCapture;
    private View customCapture;
    private int customCaptureButton;
    private double dragX;
    private double dragY;
    private String focusedId;
    private boolean keyboardFocus;
    private boolean disposed;
    private final Map<WindowState, UI.Node> pendingRoots = new LinkedHashMap<>();
    private boolean applyingLayout;
    private boolean layoutPending;
    private long layoutRevision;
    private boolean externalGesture;
    private boolean dispatchingPointer;

    public UiSession(List<Window> definitions, ToIntFunction<String> textWidth) {
        this.textWidth = Objects.requireNonNull(textWidth);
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
        for (WindowState window : windows) {
            Set<String> owners = new HashSet<>();
            WindowState current = window;
            while (current.definition.ownerId() != null) {
                if (!owners.add(current.definition.id())) throw new IllegalArgumentException("Cyclic popup ownership");
                String ownerId = current.definition.ownerId();
                current = windows.stream().filter(candidate -> candidate.definition.id().equals(ownerId)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Unknown popup owner: " + ownerId));
            }
        }
        for (WindowState window : windows) if (window.open) visitCustom(window.root, CustomWidget::mount);
    }

    private static void visitCustom(UI.Node node, Consumer<CustomWidget> operation) {
        if (node.kind() == UI.Kind.CUSTOM) operation.accept(node.customWidget());
        for (UI.Node child : node.children()) visitCustom(child, operation);
    }

    /** Ticks visible custom widgets once. The host calls this on its UI thread. */
    public void tick() {
        if (disposed) return;
        for (View view : frame().views()) {
            if (view.visible() && view.node().kind() == UI.Kind.CUSTOM) view.node().customWidget().tick();
        }
    }

    /** Ends the session and releases resources held by custom widgets. */
    public void dispose() {
        if (disposed) return;
        cancelDrag();
        for (WindowState window : windows) {
            if (window.open) visitCustom(window.root, CustomWidget::unmount);
            visitCustom(window.root, CustomWidget::dispose);
            window.open = false;
        }
        focusedId = null;
        frame = null;
        pendingRoots.clear();
        disposed = true;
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

    /** Schedules remeasurement on the UI thread without changing the current frame. */
    public void requestLayout() {
        if (disposed) throw new IllegalStateException("Session is disposed");
        layoutPending = true;
        layoutRevision++;
    }

    /**
     * Queues an updated immutable tree. Reuse custom widget instances at the same ID
     * to retain their state. Multiple replacements are validated together at the next safe point.
     */
    public void replaceRoot(String windowId, UI.Node root) {
        Objects.requireNonNull(root);
        WindowState window = state(windowId);
        requestLayout();
        pendingRoots.put(window, root);
    }

    private static Map<String, CustomWidget> customWidgets(UI.Node root) {
        var result = new LinkedHashMap<String, CustomWidget>();
        collectCustomWidgets(root, result);
        return result;
    }

    private static void collectCustomWidgets(UI.Node node, Map<String, CustomWidget> result) {
        if (node.kind() == UI.Kind.CUSTOM) result.put(node.id(), node.customWidget());
        for (UI.Node child : node.children()) collectCustomWidgets(child, result);
    }

    /** The host brackets native slot gestures so their coordinates remain stable. */
    public void beginExternalGesture() {
        if (disposed || externalGesture || capture != null || customCapture != null || dispatchingPointer)
            throw new IllegalStateException("Cannot start external gesture");
        externalGesture = true;
    }

    public void endExternalGesture() { externalGesture = false; }

    /** Applies a pending request at a safe point; returns false while an input gesture is active. */
    public boolean applyPendingLayout() {
        if (disposed) throw new IllegalStateException("Session is disposed");
        if (!layoutPending || externalGesture || capture != null || customCapture != null || dispatchingPointer || applyingLayout) return false;
        applyingLayout = true;
        try {
            return updateLayout();
        } finally {
            applyingLayout = false;
        }
    }

    private boolean updateLayout() {
        long revision = layoutRevision;
        var replacements = new LinkedHashMap<>(pendingRoots);
        var order = List.copyOf(windows);
        var measured = new ArrayList<Layout.Measured>(order.size());
        if (!replacements.isEmpty()) {
            var ids = new HashSet<String>();
            var slots = new HashSet<Integer>();
            var widgets = new IdentityHashMap<CustomWidget, String>();
            for (WindowState window : order) {
                ids.add(window.definition.id());
                customWidgets(window.root).forEach((id, widget) -> widgets.put(widget, id));
            }
            var activeWidgets = new IdentityHashMap<CustomWidget, String>();
            for (WindowState window : order) {
                UI.Node root = replacements.getOrDefault(window, window.root);
                validate(root, ids, slots);
                var previous = customWidgets(window.root);
                customWidgets(root).forEach((id, widget) -> {
                    if (activeWidgets.put(widget, id) != null || widgets.containsKey(widget) && previous.get(id) != widget) {
                        throw new IllegalArgumentException("Custom widget must belong to one stable ID: " + id);
                    }
                });
            }
        }
        for (WindowState window : order) measured.add(Layout.measure(replacements.getOrDefault(window, window.root), textWidth));
        var lifecycle = new ArrayList<Runnable>();
        for (int i = 0; i < order.size(); i++) {
            WindowState window = order.get(i);
            UI.Node replacement = replacements.get(window);
            if (replacement != null && replacement != window.root) {
                var previous = customWidgets(window.root);
                var next = customWidgets(replacement);
                previous.forEach((id, widget) -> {
                    if (next.get(id) == widget) return;
                    if (id.equals(focusedId)) focusedId = null;
                    lifecycle.add(() -> {
                        if (window.open) widget.unmount();
                        widget.dispose();
                    });
                });
                next.forEach((id, widget) -> {
                    if (window.open && previous.get(id) != widget) lifecycle.add(widget::mount);
                });
                window.root = replacement;
            }
            window.content = measured.get(i);
            if (!window.customSize) {
                int chromeWidth = window.definition.floating() && !window.definition.sideTab()
                        ? window.titleWidth + (window.pinnable ? 43 : 26) : 0;
                window.width = Math.max(window.content.width(), Math.max(chromeWidth, window.resizable || window.pinnable ? 60 : 0));
                window.height = window.content.height() + (window.definition.floating() && !window.definition.sideTab() ? HEADER : 0);
            }
        }
        replacements.forEach((window, root) -> {
            if (pendingRoots.get(window) == root) pendingRoots.remove(window);
        });
        layoutPending = layoutRevision != revision;
        frame = null;
        lifecycle.forEach(Runnable::run);
        return true;
    }

    /** Position relative to the centered main window, in logical GUI pixels. */
    public record WindowPosition(int x, int y) {}

    public record WindowSettings(WindowPosition position, int width, int height, boolean pinned) {
        public WindowSettings {
            Objects.requireNonNull(position);
            if (width < 60 || width > 16384 || height < HEADER + 16 || height > 16384) throw new IllegalArgumentException("Invalid window size");
        }
    }

    /** Enables optional title-bar pin and bottom-right resize controls for a floating window. */
    public void configureWindow(String id, boolean resizable, boolean pinnable) {
        WindowState state = state(id);
        if (!state.definition.floating() || state.definition.sideTab() || state.definition.popup()) {
            throw new IllegalArgumentException("Window cannot be resized or pinned: " + id);
        }
        state.resizable = resizable;
        state.pinnable = pinnable;
        int minimumWidth = Math.max(60, state.titleWidth + (pinnable ? 43 : 26));
        if ((resizable || pinnable) && state.width < minimumWidth) {
            state.width = minimumWidth;
            state.customSize = true;
        }
        if (!pinnable) state.pinned = false;
        frame = null;
    }

    public Map<String, WindowSettings> windowSettings() {
        Map<String, WindowSettings> result = new LinkedHashMap<>();
        var positions = windowPositions();
        for (WindowState state : windows) {
            if (positions.containsKey(state.definition.id()) && state.width >= 60 && state.width <= 16384 && state.height >= HEADER + 16 && state.height <= 16384) {
                result.put(state.definition.id(), new WindowSettings(positions.get(state.definition.id()), state.width, state.height, state.pinned));
            }
        }
        return Map.copyOf(result);
    }

    public void restoreWindowSettings(Map<String, WindowSettings> settings) {
        Objects.requireNonNull(settings);
        cancelDrag();
        for (WindowState state : windows) {
            WindowSettings value = settings.get(state.definition.id());
            if (value == null || !state.definition.floating() || state.definition.sideTab() || state.definition.modal() || state.definition.popup()) continue;
            state.x = value.position().x();
            state.y = value.position().y();
            if (state.resizable) {
                state.width = Math.max(value.width(), Math.max(60, state.titleWidth + (state.pinnable ? 43 : 26)));
                state.height = value.height();
                state.customSize = true;
            }
            state.pinned = state.pinnable && value.pinned();
        }
        frame = null;
    }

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
        if (disposed) throw new IllegalStateException("Session is disposed");
        WindowState state = state(id);
        if (!state.definition.floating() || state.definition.sideTab()) {
            throw new IllegalArgumentException("The main window and side tabs cannot be toggled");
        }
        if (state.open) {
            close(state);
        } else {
            if (state.definition.ownerId() != null && !state(state.definition.ownerId()).open) {
                throw new IllegalStateException("Popup owner is closed: " + state.definition.ownerId());
            }
            cancelDrag();
            if (state.definition.modal()) {
                // A popup from the previous interaction cannot remain above a new modal.
                for (WindowState candidate : windows) {
                    if (candidate.open && candidate.definition.popup()) close(candidate);
                }
            }
            state.open = true;
            visitCustom(state.root, CustomWidget::mount);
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
        if (!state.open) return;
        for (WindowState child : windows) {
            if (child.open && state.definition.id().equals(child.definition.ownerId())) close(child);
        }
        if (capture == state) {
            cancelDrag();
        }
        if (customCapture != null && customCapture.windowId().equals(state.definition.id())) cancelDrag();
        visitCustom(state.root, CustomWidget::unmount);
        state.open = false;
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

    /** Gives the currently focused custom widget a key before host-specific shortcuts. */
    public boolean key(int key, int modifiers, Consumer<String> action) {
        String id = focusedId();
        View view = id == null ? null : frame().view(id);
        return view != null && view.node().kind() == UI.Kind.CUSTOM
                && view.node().customWidget().key(key, modifiers, action);
    }

    private static boolean canFocus(Frame frame, View view) {
        boolean focusable = view.node().kind() == UI.Kind.BUTTON || view.node().kind() == UI.Kind.CUSTOM
                && view.node().customWidget().focusable();
        if (!view.visible() || !focusable || !view.clip().equals(view.bounds())) {
            return false;
        }
        boolean afterTarget = false;
        for (View later : frame.views()) {
            if (later == view) {
                afterTarget = true;
            } else if (afterTarget && later.visible() && later.windowId().equals(view.windowId())
                    && (later.node().kind() == UI.Kind.CUSTOM || later.node().kind() == UI.Kind.BUTTON || later.node().kind() == UI.Kind.SLOT)
                    && later.clip().overlaps(view.bounds())) {
                return false;
            }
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
        if (dispatchingPointer) throw new IllegalStateException("Recursive pointer dispatch");
        dispatchingPointer = true;
        try {
            return dispatchPress(x, y, button, action);
        } finally {
            dispatchingPointer = false;
        }
    }

    private boolean dispatchPress(double x, double y, int button, Consumer<String> action) {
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
        WindowState state = state(hit.id());
        if (button == 0 && state.resizable && hit.bounds().contains(x, y)
                && x >= hit.bounds().right() - 8 && y >= hit.bounds().bottom() - 8) {
            raise(state);
            capture = state;
            resizeCapture = true;
            dragX = hit.bounds().right() - x;
            dragY = hit.bounds().bottom() - y;
            return true;
        }
        if (frame().slotAt(x, y) != null) {
            // Slot gestures keep the same geometry and z-order until release.
            return false;
        }
        if (button == 0 && hit.bounds().contains(x, y) && hit.floating() && y < hit.bounds().y() + HEADER) {
            if (x >= hit.bounds().right() - HEADER) {
                close(state);
            } else if (state.pinnable && x >= hit.bounds().right() - 2 * HEADER) {
                state.pinned = !state.pinned;
                frame = null;
            } else {
                raise(state);
                if (!state.pinned) {
                    capture = state;
                    dragX = x - hit.bounds().x();
                    dragY = y - hit.bounds().y();
                }
            }
            return true;
        }
        for (View view : frame().views().reversed()) {
            if (!view.windowId().equals(hit.id()) || !view.visible() || !view.clip().contains(x, y)) continue;
            if (button == 0 && view.node().kind() == UI.Kind.BUTTON) {
                if (canFocus(frame(), view)) focusedId = view.node().id();
                action.accept(view.node().id());
                return true;
            }
            if (view.node().kind() == UI.Kind.CUSTOM
                    && view.node().customWidget().press(view.bounds().inset(view.node().padding()), x, y, button, action)) {
                View current = frame().view(view.node().id());
                WindowView activeWindow = frame().windowAt(x, y);
                if (current != null && current.visible() && activeWindow != null && activeWindow.id().equals(view.windowId())) {
                    customCapture = current;
                    customCaptureButton = button;
                    if (button == 0 && canFocus(frame(), current)) focusedId = current.node().id();
                } else {
                    view.node().customWidget().cancel();
                }
                return true;
            }
        }
        return hit.floating();
    }

    public boolean drag(double x, double y) {
        if (customCapture != null) {
            View current = frame().view(customCapture.node().id());
            if (current == null || !current.visible()) {
                cancelDrag();
            } else {
                current.node().customWidget().drag(current.bounds().inset(current.node().padding()), x, y, customCaptureButton);
            }
            return true;
        }
        if (capture == null) {
            return false;
        }
        if (resizeCapture) {
            Rect current = bounds(capture);
            int minWidth = Math.max(60, capture.titleWidth + (capture.pinnable ? 43 : 26));
            capture.width = (int) Math.clamp(Math.round(x + dragX - current.x()), minWidth, Math.max(minWidth, Math.min(16384, viewport.width() - current.x())));
            capture.height = (int) Math.clamp(Math.round(y + dragY - current.y()), HEADER + 16, Math.max(HEADER + 16, Math.min(16384, viewport.height() - current.y())));
            capture.customSize = true;
            frame = null;
            return true;
        }
        Rect main = capture.definition.ownerId() == null ? bounds(windows.getFirst()) : bounds(state(capture.definition.ownerId()));
        capture.x = (int) Math.round(x - dragX) - main.x();
        capture.y = (int) Math.round(y - dragY) - main.y();
        frame = null;
        return true;
    }

    public boolean cancelDrag() {
        boolean captured = capture != null || customCapture != null;
        if (customCapture != null) customCapture.node().customWidget().cancel();
        customCapture = null;
        capture = null;
        resizeCapture = false;
        return captured;
    }

    public boolean release(double x, double y, int button) {
        if (customCapture != null) {
            if (button != customCaptureButton) return false;
            View current = frame().view(customCapture.node().id());
            View previous = customCapture;
            customCapture = null;
            if (current == null || !current.visible()) previous.node().customWidget().cancel();
            else {
                dispatchingPointer = true;
                try {
                    current.node().customWidget().release(current.bounds().inset(current.node().padding()), x, y, button);
                } finally {
                    dispatchingPointer = false;
                }
            }
            return true;
        }
        return cancelDrag();
    }

    private Rect bounds(WindowState state) {
        int maxX = Math.max(0, viewport.width() - state.width);
        int maxY = Math.max(0, viewport.height() - state.height());
        if (!state.definition.floating()) {
            return new Rect(maxX / 2, maxY / 2, state.width, state.height());
        }
        Rect main = state.definition.ownerId() == null ? bounds(windows.getFirst()) : bounds(state(state.definition.ownerId()));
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
                open.add(new WindowView(window.id(), window.title(), bounds(state), window.floating() && !window.sideTab(), window.modal(), window.popup(), state.resizable, state.pinnable, state.pinned));
            }
        }
        for (int i = 0; i < open.size(); i++) {
            WindowView window = open.get(i);
            List<Layout.Entry> entries = new ArrayList<>();
            WindowState state = state(window.id());
            int contentY = window.bounds().y() + (window.floating() ? HEADER : 0);
            if (state.customSize) {
                state.content.arrange(new Rect(window.bounds().x(), contentY, window.bounds().width(),
                        window.bounds().height() - (window.floating() ? HEADER : 0)), null,
                        viewport.intersection(window.bounds()), entries);
            } else {
                state.content.arrange(window.bounds().x(), contentY, null, viewport.intersection(window.bounds()), entries);
            }
            for (int entryIndex = 0; entryIndex < entries.size(); entryIndex++) {
                Layout.Entry entry = entries.get(entryIndex);
                boolean visible = entry.clip().width() > 0 && entry.clip().height() > 0;
                if (entry.node().kind() == UI.Kind.SLOT) {
                    // A native slot is atomic: hide the entire face on partial occlusion.
                    visible = visible && entry.clip().equals(entry.bounds());
                    for (int j = i + 1; visible && j < open.size(); j++) {
                        visible = !open.get(j).modal() && !open.get(j).bounds().overlaps(entry.bounds());
                    }
                    for (int j = entryIndex + 1; visible && j < entries.size(); j++) {
                        Layout.Entry later = entries.get(j);
                        if ((later.node().kind() == UI.Kind.CUSTOM || later.node().kind() == UI.Kind.BUTTON)
                                && later.clip().overlaps(entry.bounds())) visible = false;
                    }
                    if (visible && window.resizable()) {
                        Rect b = window.bounds();
                        visible = !new Rect(b.right() - 8, b.bottom() - 8, 8, 8).overlaps(entry.bounds());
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
