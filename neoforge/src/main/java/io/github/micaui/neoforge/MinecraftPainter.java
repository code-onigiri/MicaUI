package io.github.micaui.neoforge;

import io.github.micaui.core.Painter;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Optional access to Minecraft drawing inside a CustomWidget render callback.
 * Widgets must provide a visible fallback when the supplied Painter is not a MinecraftPainter.
 */
public interface MinecraftPainter extends Painter {
    GuiGraphics graphics();
    Font font();
}
