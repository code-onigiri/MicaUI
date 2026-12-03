package io.github.micaui.headless;

import static org.junit.jupiter.api.Assertions.*;

import io.github.micaui.core.Rect;
import io.github.micaui.core.ResourceMonitorUi;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PreviewTest {
    @Test
    void arbitraryCustomWidgetCanBeRenderedAndInspected(@TempDir Path directory) throws IOException {
        var widget = new io.github.micaui.core.CustomWidget() {
            public Size measure(java.util.function.ToIntFunction<String> width) { return new Size(12, 10); }
            public void render(io.github.micaui.core.Painter painter, Rect bounds) { painter.fill(bounds, 0xff20aa40); }
        };
        var result = Preview.render(120, 80, 2, textWidth -> {
            var root = io.github.micaui.core.UI.panel("root").padding(4)
                    .children(io.github.micaui.core.UI.custom("custom", widget)).build();
            return new io.github.micaui.core.UiSession(java.util.List.of(
                    new io.github.micaui.core.UiSession.Window("main", "", root, 0, 0, false)), textWidth);
        }, session -> {}, io.github.micaui.core.Theme.VANILLA);
        result.save(directory);
        var bounds = result.frame().view("custom").bounds();
        assertEquals(0xff20aa40, result.image().getRGB(bounds.x() * 2, bounds.y() * 2));
        assertTrue(Files.readString(directory.resolve("layout.json")).contains("\"id\":\"custom\""));
        assertEquals(240, ImageIO.read(directory.resolve("screenshot.png").toFile()).getWidth());
    }

    @Test
    void resourceFixtureDrawsBothBoundAmounts(@TempDir Path directory) throws IOException {
        Preview.main(new String[] {"--resources", directory.toString()});
        var image = ImageIO.read(directory.resolve("screenshot.png").toFile());
        int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        assertTrue(Arrays.stream(pixels).anyMatch(color -> color == ResourceMonitorUi.WATER_COLOR));
        assertTrue(Arrays.stream(pixels).anyMatch(color -> color == ResourceMonitorUi.ENERGY_COLOR));
    }

    @Test
    void furnaceFixtureShowsFuelAndOutputWithTheirVanillaSlotIds(@TempDir Path directory) throws IOException {
        Preview.main(new String[] {"--furnace", directory.toString()});
        String metadata = Files.readString(directory.resolve("layout.json"));
        assertTrue(metadata.contains("\"id\":\"burning\",\"kind\":\"FUEL_INDICATOR\""));
        assertTrue(metadata.lines().anyMatch(line -> line.contains("\"id\":\"fuel\"")
                && line.contains("\"slotId\":1")));
        assertTrue(metadata.lines().anyMatch(line -> line.contains("\"id\":\"output\"")
                && line.contains("\"slotId\":2")));
        assertEquals(854, ImageIO.read(directory.resolve("screenshot.png").toFile()).getWidth());
    }

    @Test
    void fixtureProducesRepeatablePngAndLayoutMetadata(@TempDir Path directory) throws IOException {
        Path first = directory.resolve("first");
        Path second = directory.resolve("second");
        Preview.main(new String[] {first.toString()});
        Preview.main(new String[] {second.toString()});

        Path png = first.resolve("screenshot.png");
        var image = ImageIO.read(png.toFile());
        assertEquals(854, image.getWidth());
        assertEquals(480, image.getHeight());
        assertNotEquals(image.getRGB(0, 0), image.getRGB(image.getWidth() / 2, image.getHeight() / 2));
        assertEquals(-1, Files.mismatch(png, second.resolve("screenshot.png")));

        Path layout = first.resolve("layout.json");
        assertEquals(-1, Files.mismatch(layout, second.resolve("layout.json")));
        String metadata = Files.readString(layout);
        assertTrue(metadata.contains("\"id\":\"service-slot\""));
        assertTrue(metadata.contains("\"slotId\":2"));
        assertEquals(39, metadata.split("\"kind\":\"SLOT\"", -1).length - 1);
        assertFalse(metadata.contains("\"visible\":false"));
        assertTrue(metadata.contains("\"code\":\"PREVIEW_APPROXIMATION\""));
        assertTrue(metadata.contains("Furnace arrow uses fallback drawing."));
        assertTrue(metadata.contains("Text uses the system font fallback."));
        assertTrue(metadata.contains("Button skin uses fallback drawing."));
    }

    @Test
    void buttonSpritePreservesItsEdgesAndTilesTheCenter() {
        var texture = new BufferedImage(200, 20, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < texture.getHeight(); y++) {
            for (int x = 0; x < texture.getWidth(); x++) {
                texture.setRGB(x, y, 0xff000000 | (x << 8) | y);
            }
        }
        var image = new BufferedImage(220, 17, BufferedImage.TYPE_INT_RGB);
        var graphics = image.createGraphics();
        try {
            var button = new ButtonSprite(texture);
            button.draw(graphics, new Rect(1, 1, 50, 16));
            assertEquals(texture.getRGB(0, 0), image.getRGB(1, 1));
            assertEquals(texture.getRGB(199, 19), image.getRGB(50, 16));
            assertEquals(texture.getRGB(46, 12), image.getRGB(47, 13));
            assertEquals(texture.getRGB(197, 17), image.getRGB(48, 14));

            button.draw(graphics, new Rect(0, 0, 220, 17));
            assertEquals(texture.getRGB(3, 3), image.getRGB(197, 3));
            assertEquals(texture.getRGB(197, 17), image.getRGB(217, 14));
        } finally {
            graphics.dispose();
        }
    }

    @Test
    void clientJarArrowClipsTheFillToElevenColumns(@TempDir Path directory) throws IOException {
        Path clientJar = directory.resolve("client.jar");
        int background = 0xff125436;
        int progress = 0xffe5d413;
        try (var zip = new ZipOutputStream(Files.newOutputStream(clientJar))) {
            writeTexture(zip, "container/furnace.png", 256, 256, background);
            writeTexture(zip, "sprites/container/furnace/burn_progress.png", 24, 16, progress);
        }

        Path preview = directory.resolve("preview");
        Preview.main(new String[] {preview.toString(), clientJar.toString()});
        var image = ImageIO.read(preview.resolve("screenshot.png").toFile());
        var pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
        assertEquals(11 * 16 * 4, Arrays.stream(pixels).filter(pixel -> pixel == progress).count());
        assertEquals(13 * 16 * 4, Arrays.stream(pixels).filter(pixel -> pixel == background).count());
        assertFalse(Files.readString(preview.resolve("layout.json")).contains("Furnace arrow uses fallback drawing."));
    }

    @Test
    void bitmapTextUsesGlyphWidthsAndStartsAtTheRequestedPosition(@TempDir Path directory) throws IOException {
        Path clientJar = directory.resolve("font.jar");
        var atlas = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        atlas.setRGB(8, 32, 0xffffffff); // 'A', first column
        atlas.setRGB(19, 32, 0xffffffff); // 'B', fourth column
        try (var zip = new ZipOutputStream(Files.newOutputStream(clientJar))) {
            zip.putNextEntry(new ZipEntry("assets/minecraft/textures/font/ascii.png"));
            ImageIO.write(atlas, "png", zip);
        }

        try (var zip = new ZipFile(clientJar.toFile())) {
            var font = BitmapFont.load(zip);
            assertEquals(11, font.width("A B"));
            assertFalse(font.supports("水"));
            var image = new BufferedImage(20, 10, BufferedImage.TYPE_INT_ARGB);
            var graphics = image.createGraphics();
            try {
                font.draw(graphics, "A B", 2, 3, 0xffffffff, true);
                font.draw(graphics, "A", 2, 7, 0xff303030, false);
            } finally {
                graphics.dispose();
            }
            assertEquals(0xfffcfcfc, image.getRGB(2, 3));
            assertEquals(0xfffcfcfc, image.getRGB(11, 3));
            assertEquals(0xff3e3e3e, image.getRGB(3, 4));
            assertEquals(0, image.getRGB(2, 2));
            assertEquals(0xff2f2f2f, image.getRGB(2, 7));
        }
    }

    private static void writeTexture(ZipOutputStream zip, String path, int width, int height, int color) throws IOException {
        var image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        int[] pixels = new int[width * height];
        Arrays.fill(pixels, color);
        image.setRGB(0, 0, width, height, pixels, 0, width);
        zip.putNextEntry(new ZipEntry("assets/minecraft/textures/gui/" + path));
        ImageIO.write(image, "png", zip);
        zip.closeEntry();
    }
}
