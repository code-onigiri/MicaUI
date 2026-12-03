package io.github.micaui.neoforge;

import io.github.micaui.core.ResourceMonitorUi;
import io.github.micaui.core.UiSession;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class ResourceDemoScreen extends MicaContainerScreen<ResourceDemoMenu> {
    ResourceDemoScreen(ResourceDemoMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected UiSession createSession(Font font) {
        return ResourceMonitorUi.open(font::width, menu::water, menu::energy, menu::steam);
    }
}
