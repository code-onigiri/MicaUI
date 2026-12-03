package io.github.micaui.neoforge;

import io.github.micaui.core.WasherUi;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

/** A server-owned scratch inventory used to exercise the GUI. */
public class DemoMenu extends AbstractContainerMenu {
    private final Player owner;
    private final SimpleContainer machine = new SimpleContainer(3);

    public DemoMenu(int containerId, Inventory inventory) {
        this(MicaUiMod.DEMO.get(), containerId, inventory);
    }

    protected DemoMenu(MenuType<?> type, int containerId, Inventory inventory) {
        super(type, containerId);
        owner = inventory.player;
        addSlot(new DynamicSlot(machine, WasherUi.INPUT, true));
        addSlot(new DynamicSlot(machine, WasherUi.OUTPUT, false));
        addSlot(new DynamicSlot(machine, WasherUi.SERVICE, true));
        for (int index = 9; index < 36; index++) {
            addSlot(new DynamicSlot(inventory, index, true));
        }
        for (int index = 0; index < 9; index++) {
            addSlot(new DynamicSlot(inventory, index, true));
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return player == owner && player.isAlive();
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        // This slot requires a direct operation, independent of client window state.
        return slot.index != WasherUi.SERVICE && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (!stillValid(player) || index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot source = slots.get(index);
        if (!source.hasItem() || !source.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = source.getItem();
        ItemStack original = stack.copy();
        boolean moved = index < WasherUi.PLAYER_START
                ? moveItemStackTo(stack, WasherUi.PLAYER_START, WasherUi.PLAYER_END, true)
                : moveItemStackTo(stack, WasherUi.INPUT, WasherUi.INPUT + 1, false);
        if (!moved || stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            source.setByPlayer(ItemStack.EMPTY);
        } else {
            source.setChanged();
        }
        source.onTake(player, stack);
        return original;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (!player.level().isClientSide()) {
            clearContainer(player, machine);
        }
    }
}
