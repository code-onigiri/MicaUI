package io.github.micaui.neoforge;

import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.entity.FurnaceBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(MicaUiMod.ID)
public final class MicaUiMod {
    public static final String ID = "micaui";
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ID);
    public static final DeferredHolder<MenuType<?>, MenuType<DemoMenu>> DEMO =
            MENUS.register("washer_demo", () -> new MenuType<>(DemoMenu::new, FeatureFlags.DEFAULT_FLAGS));
    static final DeferredHolder<MenuType<?>, MenuType<MicaFurnaceMenu>> FURNACE =
            MENUS.register("furnace_demo", () -> new MenuType<>(MicaFurnaceMenu::new, FeatureFlags.DEFAULT_FLAGS));
    static final DeferredHolder<MenuType<?>, MenuType<ResourceDemoMenu>> RESOURCES =
            MENUS.register("resource_demo", () -> new MenuType<>(ResourceDemoMenu::new, FeatureFlags.DEFAULT_FLAGS));
    static final DeferredHolder<MenuType<?>, MenuType<RelayoutDemoMenu>> RELAYOUT =
            MENUS.register("relayout_demo", () -> new MenuType<>(RelayoutDemoMenu::new, FeatureFlags.DEFAULT_FLAGS));
    private static final SimpleCommandExceptionType FURNACE_REQUIRED =
            new SimpleCommandExceptionType(Component.literal("Look at a reachable furnace."));

    public MicaUiMod(IEventBus modBus) {
        MENUS.register(modBus);
        modBus.addListener(SteamReadingPayload::register);
        NeoForge.EVENT_BUS.addListener(MicaUiMod::registerCommands);
    }

    private static void registerCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("micaui_demo").executes(context -> {
            var player = context.getSource().getPlayerOrException();
            player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new DemoMenu(id, inventory),
                    Component.literal("Ore Washer")));
            return 1;
        }));
        event.getDispatcher().register(Commands.literal("micaui_resources").executes(context -> {
            var player = context.getSource().getPlayerOrException();
            return player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new ResourceDemoMenu(id, inventory),
                    Component.literal("Resource monitor"))).isPresent() ? 1 : 0;
        }));
        event.getDispatcher().register(Commands.literal("micaui_relayout").executes(context -> {
            var player = context.getSource().getPlayerOrException();
            return player.openMenu(new SimpleMenuProvider((id, inventory, owner) -> new RelayoutDemoMenu(id, inventory),
                    Component.literal("Dynamic layout"))).isPresent() ? 1 : 0;
        }));
        event.getDispatcher().register(Commands.literal("micaui_furnace").executes(context -> {
            var player = context.getSource().getPlayerOrException();
            var level = player.serverLevel();
            if (!(player.pick(player.blockInteractionRange(), 1, false) instanceof BlockHitResult hit)
                    || hit.getType() != HitResult.Type.BLOCK) {
                throw FURNACE_REQUIRED.create();
            }
            var pos = hit.getBlockPos();
            if (player.isSpectator() || !level.hasChunkAt(pos) || !player.canInteractWithBlock(pos, 0)
                    || !level.mayInteract(player, pos)
                    || !(level.getBlockEntity(pos) instanceof FurnaceBlockEntity furnace)
                    || !furnace.stillValid(player)) {
                throw FURNACE_REQUIRED.create();
            }
            return player.openMenu(new SimpleMenuProvider(
                    (id, inventory, owner) -> new MicaFurnaceMenu(id, inventory, furnace),
                    furnace.getDisplayName())).isPresent() ? 1 : 0;
        }));
    }
}
