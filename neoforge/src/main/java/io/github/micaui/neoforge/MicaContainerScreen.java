package io.github.micaui.neoforge;

import io.github.micaui.core.Painter;
import io.github.micaui.core.Rect;
import io.github.micaui.core.UI;
import io.github.micaui.core.UiSession;
import io.github.micaui.core.Theme;
import java.util.Arrays;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

public abstract class MicaContainerScreen<T extends AbstractContainerMenu> extends AbstractContainerScreen<T> {
    private static final int HIDDEN_SLOT_COORDINATE = -1_000_000;
    private static final ResourceLocation BUTTON = ResourceLocation.withDefaultNamespace("widget/button");
    private static final ResourceLocation FURNACE_TEXTURE =
            ResourceLocation.withDefaultNamespace("textures/gui/container/furnace.png");
    private static final ResourceLocation FURNACE_PROGRESS =
            ResourceLocation.withDefaultNamespace("container/furnace/burn_progress");
    private static final ResourceLocation FURNACE_FUEL =
            ResourceLocation.withDefaultNamespace("container/furnace/lit_progress");
    private UiSession session;
    private boolean[] visibleSlots;
    private UiSession.Frame projected;
    private int nativeButton = -1;
    private int chromeButton = -1;
    private int activationKey = -1;
    private double pointerX = -1;
    private double pointerY = -1;

    protected MicaContainerScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    protected abstract UiSession createSession(Font font);

    protected void restoreWindowState(UiSession session) {}

    protected void saveWindowState(UiSession session) {}

    @Override
    public void removed() {
        if (session != null) {
            session.cancelDrag();
            saveWindowState(session);
            session.dispose();
            session = null;
            projected = null;
        }
        super.removed();
    }

    protected void onAction(UiSession session, String id) {}

    @Override
    protected void containerTick() {
        super.containerTick();
        if (session != null) session.tick();
    }

    protected double fallbackProgress() {
        return 0;
    }

    protected Theme theme() {
        return Theme.VANILLA;
    }

    @Override
    protected void init() {
        if (session == null) {
            session = createSession(font);
            restoreWindowState(session);
            visibleSlots = new boolean[menu.slots.size()];
        }
        session.cancelDrag();
        chromeButton = -1;
        activationKey = -1;
        cancelNativeGesture();
        session.resize(width, height);
        Rect main = session.frame().windows().getFirst().bounds();
        imageWidth = main.width();
        imageHeight = main.height();
        super.init();
        leftPos = main.x();
        topPos = main.y();
        projected = null;
        projectSlots();
    }

    private void projectSlots() {
        if (nativeButton == -1 && chromeButton == -1) session.applyPendingLayout();
        UiSession.Frame frame = session.frame();
        if (frame == projected) {
            return;
        }
        Rect main = frame.windows().getFirst().bounds();
        imageWidth = main.width();
        imageHeight = main.height();
        leftPos = main.x();
        topPos = main.y();
        Arrays.fill(visibleSlots, false);
        for (Slot slot : menu.slots) {
            // Vanilla hit-testing reads these fields directly. This is the client copy of the menu.
            slot.x = HIDDEN_SLOT_COORDINATE;
            slot.y = HIDDEN_SLOT_COORDINATE;
        }
        for (UiSession.View view : frame.views()) {
            if (view.visible() && view.node().kind() == UI.Kind.SLOT) {
                Slot slot = menu.getSlot(view.node().slotId());
                slot.x = view.bounds().x() + 1 - leftPos;
                slot.y = view.bounds().y() + 1 - topPos;
                visibleSlots[slot.index] = true;
            }
        }
        projected = frame;
        updatePointer(pointerX, pointerY);
    }

    private void updatePointer(double x, double y) {
        pointerX = x;
        pointerY = y;
        UiSession.View view = projected == null ? null : projected.slotAt(x, y);
        hoveredSlot = view == null ? null : menu.getSlot(view.node().slotId());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        projectSlots();
        updatePointer(mouseX, mouseY);
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        Painter.draw(projected, new NativePainter(graphics, font), fallbackProgress(), session.focusIndicatorId(), theme());
    }

    @Override
    protected void renderSlot(GuiGraphics graphics, Slot slot) {
        if (visibleSlots[slot.index]) {
            super.renderSlot(graphics, slot);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        // The shared definition draws labels.
    }

    @Override
    protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return projected.windowAt(x, y) == null && super.hasClickedOutside(x, y, left, top, button);
    }

    @Override
    public void mouseMoved(double x, double y) {
        updatePointer(x, y);
        super.mouseMoved(x, y);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        updatePointer(x, y);
        if (nativeButton != -1 || chromeButton != -1) {
            return true;
        }
        if (session.press(x, y, button, id -> onAction(session, id))) {
            chromeButton = button;
            projectSlots();
            return true;
        }
        nativeButton = button;
        session.beginExternalGesture();
        try {
            return super.mouseClicked(x, y, button);
        } catch (RuntimeException | Error failure) {
            nativeButton = -1;
            session.endExternalGesture();
            throw failure;
        }
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        updatePointer(x, y);
        if (chromeButton == button) {
            if (session.drag(x, y)) {
                projectSlots();
            }
            return true;
        }
        return nativeButton == button && super.mouseDragged(x, y, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        updatePointer(x, y);
        if (chromeButton == button) {
            chromeButton = -1;
            session.release(x, y, button);
            projectSlots();
            return true;
        }
        if (nativeButton == button) {
            try {
                return super.mouseReleased(x, y, button);
            } finally {
                nativeButton = -1;
                session.endExternalGesture();
                projectSlots();
            }
        }
        return false;
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && nativeButton != -1) {
            cancelNativeGesture();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && chromeButton != -1) {
            session.cancelDrag();
            chromeButton = -1;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && session.escape()) {
            projectSlots();
            return true;
        }
        if (chromeButton != -1 || nativeButton != -1) {
            return true;
        }
        if (key == GLFW.GLFW_KEY_TAB && session.moveFocus((modifiers & GLFW.GLFW_MOD_SHIFT) != 0)) {
            return true;
        }
        if (session.key(key, modifiers, id -> onAction(session, id))) {
            projectSlots();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER || key == GLFW.GLFW_KEY_SPACE) {
            if (activationKey != -1) {
                return true;
            }
            if (session.activateFocused(id -> onAction(session, id))) {
                activationKey = key;
                projectSlots();
                return true;
            }
        }
        updatePointer(pointerX, pointerY);
        return super.keyPressed(key, scancode, modifiers);
    }

    @Override
    public boolean keyReleased(int key, int scancode, int modifiers) {
        if (key == activationKey) {
            activationKey = -1;
            return true;
        }
        return super.keyReleased(key, scancode, modifiers);
    }

    @Override
    protected void slotClicked(Slot slot, int slotId, int mouseButton, ClickType type) {
        // Vanilla shift-double-click iterates the whole inventory, including hidden views.
        if (slotId != -1 && (slot == null || (visibleSlots[slot.index] && slot.isActive()))) {
            super.slotClicked(slot, slotId, mouseButton, type);
        }
    }

    private void cancelNativeGesture() {
        if (nativeButton != -1) {
            nativeButton = -1;
            isQuickCrafting = false;
            quickCraftSlots.clear();
            clearDraggingState();
            if (session != null) session.endExternalGesture();
        }
    }

    private record NativePainter(GuiGraphics graphics, Font font) implements MinecraftPainter {
        @Override
        public void beginWindow(int zOrder) {
            // Keep each opaque window in front of the previous window's depth-tested glyphs.
            graphics.pose().pushPose();
            graphics.pose().translate(0, 0, zOrder * 2.0F);
        }

        @Override
        public void endWindow() {
            graphics.flush();
            graphics.pose().popPose();
        }

        @Override
        public void withClip(Rect bounds, Runnable draw) {
            graphics.enableScissor(bounds.x(), bounds.y(), bounds.right(), bounds.bottom());
            try {
                draw.run();
            } finally {
                graphics.disableScissor();
            }
        }

        @Override
        public void fill(Rect b, int argb) {
            graphics.fill(b.x(), b.y(), b.right(), b.bottom(), argb);
        }

        @Override
        public void text(String value, int x, int y, int argb, boolean shadow) {
            graphics.drawString(font, value, x, y, argb, shadow);
        }

        @Override
        public void button(Rect b) {
            graphics.blitSprite(BUTTON, b.x(), b.y(), b.width(), b.height());
        }

        @Override
        public void fuelIndicator(Rect b, int filledHeight) {
            if (filledHeight > 0) {
                int start = b.height() - filledHeight;
                graphics.blitSprite(FURNACE_FUEL, b.width(), b.height(), 0, start,
                        b.x(), b.y() + start, b.width(), filledHeight);
            }
        }

        @Override
        public void progressArrow(Rect b, int filledWidth) {
            graphics.blit(FURNACE_TEXTURE, b.x(), b.y(), 79, 34, b.width(), b.height());
            if (filledWidth > 0) {
                graphics.blitSprite(FURNACE_PROGRESS, b.width(), b.height(), 0, 0,
                        b.x(), b.y(), filledWidth, b.height());
            }
        }
    }
}
