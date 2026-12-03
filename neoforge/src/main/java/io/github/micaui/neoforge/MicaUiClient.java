package io.github.micaui.neoforge;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = MicaUiMod.ID, value = Dist.CLIENT)
public final class MicaUiClient {
    private MicaUiClient() {}

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(MicaUiMod.DEMO.get(), WasherScreen::new);
        event.register(MicaUiMod.FURNACE.get(), MicaFurnaceScreen::new);
        event.register(MicaUiMod.RESOURCES.get(), ResourceDemoScreen::new);
        event.register(MicaUiMod.RELAYOUT.get(), RelayoutDemoScreen::new);
    }
}
