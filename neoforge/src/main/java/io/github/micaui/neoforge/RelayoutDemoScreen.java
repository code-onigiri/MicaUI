package io.github.micaui.neoforge;

import io.github.micaui.core.RelayoutDemoUi;
import io.github.micaui.core.UiSession;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class RelayoutDemoScreen extends MicaContainerScreen<RelayoutDemoMenu> {
    RelayoutDemoScreen(RelayoutDemoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }
    @Override protected UiSession createSession(Font font) { return RelayoutDemoUi.open(font::width); }
    @Override protected void onAction(UiSession session, String id) { RelayoutDemoUi.action(session, id); }
}
