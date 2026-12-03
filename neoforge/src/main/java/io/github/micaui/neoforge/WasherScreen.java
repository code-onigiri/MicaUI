package io.github.micaui.neoforge;

import io.github.micaui.core.UiSession;
import io.github.micaui.core.WasherUi;
import net.minecraft.client.gui.Font;
import net.minecraft.client.Minecraft;
import java.nio.file.Path;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class WasherScreen extends MicaContainerScreen<DemoMenu> {
    private static Path positionsPath() {
        return Minecraft.getInstance().gameDirectory.toPath().resolve("config").resolve("micaui")
                .resolve("washer-windows.properties");
    }

    @Override
    protected void restoreWindowState(UiSession session) {
        session.restoreWindowPositions(WindowPositionStore.load(positionsPath()));
        session.restoreWindowSettings(WindowPositionStore.loadSettings(positionsPath()));
    }

    @Override
    protected void saveWindowState(UiSession session) {
        WindowPositionStore.save(positionsPath(), session.windowPositions(), session.windowSettings());
    }

    WasherScreen(DemoMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected UiSession createSession(Font font) {
        return WasherUi.open(font::width);
    }

    @Override
    protected void onAction(UiSession session, String id) {
        WasherUi.action(session, id);
    }

    @Override
    protected double fallbackProgress() {
        return 0.45;
    }
}
