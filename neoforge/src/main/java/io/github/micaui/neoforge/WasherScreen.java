package io.github.micaui.neoforge;

import io.github.micaui.core.UiSession;
import io.github.micaui.core.WasherUi;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class WasherScreen extends MicaContainerScreen<DemoMenu> {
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
