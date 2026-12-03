package io.github.micaui.neoforge;

import net.minecraft.world.entity.player.Inventory;

/** Uses the same server-owned slots and transfer behavior as the washer demo. */
final class RelayoutDemoMenu extends DemoMenu {
    RelayoutDemoMenu(int id, Inventory inventory) {
        super(MicaUiMod.RELAYOUT.get(), id, inventory);
    }
}
