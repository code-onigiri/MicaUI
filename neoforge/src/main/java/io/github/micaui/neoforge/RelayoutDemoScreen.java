package io.github.micaui.neoforge;

import io.github.micaui.core.CustomWidget;
import io.github.micaui.core.Painter;
import io.github.micaui.core.Rect;
import io.github.micaui.core.RelayoutDemoUi;
import io.github.micaui.core.UiSession;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class RelayoutDemoScreen extends MicaContainerScreen<RelayoutDemoMenu> {
    RelayoutDemoScreen(RelayoutDemoMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override
    protected UiSession createSession(Font font) {
        return RelayoutDemoUi.open(font::width, () -> new CustomWidget() {
            private final ItemStack icon = new ItemStack(Items.COPPER_INGOT);

            @Override public Size measure(ToIntFunction<String> width) { return new Size(44, 18); }
            @Override public PreviewSupport previewSupport() { return PreviewSupport.NATIVE_ONLY; }
            @Override public void render(Painter painter, Rect bounds) {
                if (painter instanceof MinecraftPainter nativePainter) {
                    nativePainter.graphics().renderItem(icon, bounds.x() + 1, bounds.y() + 1);
                }
            }
        });
    }

    @Override
    protected void onAction(UiSession session, String id) { RelayoutDemoUi.action(session, id); }
}
