package io.github.micaui.headless;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/** The printable ASCII portion of Minecraft 1.21.1's default bitmap font. */
final class BitmapFont {
    private static final int CELL = 8;
    private static final int COLUMNS = 16;
    private static final int FIRST = ' ';
    private static final int LAST = '~';
    private static final String TEXTURE = "assets/minecraft/textures/font/ascii.png";
    // Minecraft 1.21.1's fully lit Overworld lightmap blends white 4% toward 0.75, then truncates to 8 bits.
    private static final int FULL_LIGHT = 252;

    private final long[] masks = new long[LAST - FIRST + 1];
    private final int[] advances = new int[masks.length];

    private BitmapFont(BufferedImage atlas) {
        advances[0] = 4;
        for (int ch = FIRST + 1; ch <= LAST; ch++) {
            int originX = ch % COLUMNS * CELL;
            int originY = ch / COLUMNS * CELL;
            int index = ch - FIRST;
            int width = 0;
            for (int y = 0; y < CELL; y++) {
                for (int x = 0; x < CELL; x++) {
                    if (atlas.getRGB(originX + x, originY + y) >>> 24 != 0) {
                        masks[index] |= 1L << (y * CELL + x);
                        width = Math.max(width, x + 1);
                    }
                }
            }
            advances[index] = width + 1;
        }
    }

    static BitmapFont load(ZipFile jar) throws IOException {
        var entry = jar.getEntry(TEXTURE);
        if (entry == null) {
            return null;
        }
        try (var data = jar.getInputStream(entry)) {
            BufferedImage atlas = ImageIO.read(data);
            if (atlas == null || atlas.getWidth() != 128 || atlas.getHeight() != 128 || !atlas.getColorModel().hasAlpha()) {
                throw new IOException("Expected Minecraft 1.21.1 ASCII font atlas in " + jar.getName());
            }
            return new BitmapFont(atlas);
        }
    }

    boolean supports(String value) {
        return value.chars().allMatch(ch -> ch >= FIRST && ch <= LAST);
    }

    int width(String value) {
        return value.chars().map(ch -> advances[ch - FIRST]).sum();
    }

    void draw(Graphics2D graphics, String value, int x, int y, int argb, boolean shadow) {
        if (shadow) {
            int shadowColor = (argb & 0xff000000) | ((argb & 0x00fcfcfc) >>> 2);
            drawLayer(graphics, value, x + 1, y + 1, shadowColor);
        }
        drawLayer(graphics, value, x, y, argb);
    }

    private void drawLayer(Graphics2D graphics, String value, int x, int y, int argb) {
        int red = applyLight((argb >>> 16) & 0xff);
        int green = applyLight((argb >>> 8) & 0xff);
        int blue = applyLight(argb & 0xff);
        graphics.setColor(new Color(red, green, blue, argb >>> 24));
        for (int i = 0; i < value.length(); i++) {
            int index = value.charAt(i) - FIRST;
            for (long mask = masks[index]; mask != 0; mask &= mask - 1) {
                int pixel = Long.numberOfTrailingZeros(mask);
                graphics.fillRect(x + pixel % CELL, y + pixel / CELL, 1, 1);
            }
            x += advances[index];
        }
    }

    private static int applyLight(int channel) {
        return (channel * FULL_LIGHT + 127) / 255;
    }
}
