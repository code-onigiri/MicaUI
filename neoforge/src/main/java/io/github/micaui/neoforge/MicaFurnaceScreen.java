package io.github.micaui.neoforge;

import io.github.micaui.core.FurnaceUi;
import io.github.micaui.core.UiSession;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

final class MicaFurnaceScreen extends MicaContainerScreen<MicaFurnaceMenu> {
    MicaFurnaceScreen(MicaFurnaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected UiSession createSession(Font font) {
        return FurnaceUi.open(font::width, () -> (double) menu.getBurnProgress(),
                () -> menu.isLit() ? (double) menu.getLitProgress() : 0.0);
    }
}
