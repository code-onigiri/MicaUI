package io.github.micaui.neoforge;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.RecipeBookType;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;

/** Vanilla furnace slots, recipes and synchronization under MicaUI's menu type. */
final class MicaFurnaceMenu extends AbstractFurnaceMenu {
    MicaFurnaceMenu(int id, Inventory playerInventory) {
        super(MicaUiMod.FURNACE.get(), RecipeType.SMELTING, RecipeBookType.FURNACE, id, playerInventory);
    }

    MicaFurnaceMenu(int id, Inventory playerInventory, FurnaceBlockEntity furnace) {
        super(MicaUiMod.FURNACE.get(), RecipeType.SMELTING, RecipeBookType.FURNACE, id, playerInventory,
                furnace, furnace.dataAccess);
    }
}
