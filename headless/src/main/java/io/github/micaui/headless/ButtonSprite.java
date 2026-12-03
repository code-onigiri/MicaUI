package io.github.micaui.headless;

import io.github.micaui.core.Rect;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.zip.ZipFile;

/** Nine-slice rendering of the Minecraft 1.21.1 widget/button sprite. */
record ButtonSprite(BufferedImage image) {
    private static final int WIDTH = 200;
    private static final int HEIGHT = 20;
    private static final int BORDER = 3; // widget/button.png.mcmeta

    static ButtonSprite load(ZipFile jar) throws IOException {
        var image = Preview.readGuiTexture(jar, "sprites/widget/button.png");
        if (image == null) {
            return null;
        }
        if (image.getWidth() != WIDTH || image.getHeight() != HEIGHT) {
            throw new IOException("Expected the 200×20 Minecraft 1.21.1 button sprite in " + jar.getName());
        }
        return new ButtonSprite(image);
    }

    void draw(Graphics2D graphics, Rect bounds) {
        int borderX = Math.min(BORDER, bounds.width() / 2);
        int borderY = Math.min(BORDER, bounds.height() / 2);
        int[] sourceX = {0, borderX, WIDTH - borderX, WIDTH};
        int[] sourceY = {0, borderY, HEIGHT - borderY, HEIGHT};
        int[] targetX = {bounds.x(), bounds.x() + borderX, bounds.right() - borderX, bounds.right()};
        int[] targetY = {bounds.y(), bounds.y() + borderY, bounds.bottom() - borderY, bounds.bottom()};

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 3; column++) {
                int tileWidth = sourceX[column + 1] - sourceX[column];
                int tileHeight = sourceY[row + 1] - sourceY[row];
                for (int y = targetY[row]; y < targetY[row + 1]; y += tileHeight) {
                    int height = Math.min(tileHeight, targetY[row + 1] - y);
                    for (int x = targetX[column]; x < targetX[column + 1]; x += tileWidth) {
                        int width = Math.min(tileWidth, targetX[column + 1] - x);
                        graphics.drawImage(image, x, y, x + width, y + height,
                                sourceX[column], sourceY[row], sourceX[column] + width, sourceY[row] + height, null);
                    }
                }
            }
        }
    }
}
