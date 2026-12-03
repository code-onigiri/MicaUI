package io.github.micaui.neoforge;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Normal menu slot with a fixed insertion rule. */
public final class DynamicSlot extends Slot {
    private final boolean acceptsItems;

    public DynamicSlot(Container container, int inventoryIndex, boolean acceptsItems) {
        super(container, inventoryIndex, 0, 0);
        this.acceptsItems = acceptsItems;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return acceptsItems && super.mayPlace(stack);
    }
}
