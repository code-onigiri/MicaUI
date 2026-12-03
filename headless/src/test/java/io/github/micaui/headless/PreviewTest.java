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
    void defaultWasherPreviewStartsWithClosedWindowsAndEmptySlots(@TempDir Path directory) throws IOException {
        Preview.main(new String[] {directory.toString()});
        String json = Files.readString(directory.resolve("layout.json"));
        assertFalse(json.contains("\"id\":\"service-slot\""));
        assertFalse(json.contains("\"id\":\"info-body\""));
        assertTrue(json.contains("PREVIEW_SLOT_CONTENT_UNAVAILABLE"));
        assertFalse(json.contains("Item symbols approximate the native renderer."));
    }

    @Test
    void relayoutAndArbitraryPreviewsDoNotInventSlotItems(@TempDir Path directory) throws IOException {
        var result = Preview.render(200, 160, 1, io.github.micaui.core.RelayoutDemoUi::open,
                session -> {}, io.github.micaui.core.Theme.VANILLA);
        Rect slot = result.frame().view("input").bounds();
        assertEquals(0xff8b8b8b, result.image().getRGB(slot.x() + 9, slot.y() + 9));
        assertTrue(result.layoutJson().contains("PREVIEW_SLOT_CONTENT_UNAVAILABLE"));
        Preview.main(new String[] {"--relayout", directory.toString()});
        var cliImage = ImageIO.read(directory.resolve("screenshot.png").toFile());
        assertEquals(0xff8b8b8b, cliImage.getRGB((161 + 9) * 2, (61 + 9) * 2));
    }

    @Test
    void fallbackTextStaysInsideItsLabelBounds() {
        var result = Preview.render(200, 160, 1, io.github.micaui.core.RelayoutDemoUi::open,
                session -> {}, io.github.micaui.core.Theme.VANILLA);
        Rect label = result.frame().view("title").bounds();
        int darkRows = 0;
        for (int y = label.y(); y < label.bottom(); y++) {
            boolean dark = false;
            for (int x = label.x(); x < label.right(); x++) {
                int color = result.image().getRGB(x, y) & 0xffffff;
                if (color < 0x606060) { dark = true; break; }
            }
            if (dark) darkRows++;
        }
        assertTrue(darkRows >= 5, "Fallback text was clipped to only " + darkRows + " rows");
    }

    @Test
    void arbitraryPreviewCanUseClientFontForMeasurementAndDrawing(@TempDir Path directory) throws IOException {
        Path jar = directory.resolve("client.jar");
        var atlas = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        atlas.setRGB(8, 32, 0xffffffff); // A: one-pixel glyph and one-pixel advance
        try (var zip = new ZipOutputStream(Files.newOutputStream(jar))) {
            writeTexture(zip, "container/furnace.png", 256, 256, 0xff123456);
            writeTexture(zip, "sprites/container/furnace/burn_progress.png", 24, 16, 0xff123456);
            zip.putNextEntry(new ZipEntry("assets/minecraft/textures/font/ascii.png"));
            ImageIO.write(atlas, "png", zip);
            zip.closeEntry();
        }
        var result = Preview.render(80, 60, 1, textWidth -> {
            var root = io.github.micaui.core.UI.panel("root").padding(4)
                    .children(io.github.micaui.core.UI.label("label", "AA"),
                            io.github.micaui.core.UI.label("mixed", "A水A")).build();
            return new io.github.micaui.core.UiSession(java.util.List.of(
                    new io.github.micaui.core.UiSession.Window("main", "", root, 0, 0, false)), textWidth);
        }, session -> {}, io.github.micaui.core.Theme.VANILLA, jar);
        Rect label = result.frame().view("label").bounds();
        assertEquals(4, label.width());
        assertEquals(0xff2f2f2f, result.image().getRGB(label.x(), label.y() + 1));
        assertFalse(result.layoutJson().contains("Text uses the system font fallback."));
        Rect mixed = result.frame().view("mixed").bounds();
        assertEquals(0xff2f2f2f, result.image().getRGB(mixed.x(), mixed.y() + 1));
        assertTrue(result.layoutJson().contains("Non-ASCII text uses the system font fallback."));
    }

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
        assertTrue(result.layoutJson().contains("PREVIEW_SUPPORT_UNDECLARED"));
        assertEquals(240, ImageIO.read(directory.resolve("screenshot.png").toFile()).getWidth());
    }

    @Test
    void nativeOnlyWidgetShowsPlaceholderAndDiagnosticWithoutInvokingNativeCode() {
        var widget = new io.github.micaui.core.CustomWidget() {
            public Size measure(java.util.function.ToIntFunction<String> width) { return new Size(40, 18); }
            public PreviewSupport previewSupport() { return PreviewSupport.NATIVE_ONLY; }
            public void render(io.github.micaui.core.Painter painter, Rect bounds) { fail("Native renderer called"); }
        };
        var result = Preview.render(120, 80, 1, textWidth -> {
            var root = io.github.micaui.core.UI.panel("root").padding(4)
                    .children(io.github.micaui.core.UI.custom("native", widget)).build();
            return new io.github.micaui.core.UiSession(java.util.List.of(
                    new io.github.micaui.core.UiSession.Window("main", "", root, 0, 0, false)), textWidth);
        }, session -> {}, io.github.micaui.core.Theme.VANILLA);
        Rect bounds = result.frame().view("native").bounds();
        assertEquals(0xff9b3b55, result.image().getRGB(bounds.x(), bounds.y()));
        assertTrue(result.layoutJson().contains("\"widget\":\"native\""));
        assertTrue(result.layoutJson().contains("UNSUPPORTED_RENDER_COMMAND"));
        assertTrue(result.layoutJson().contains("\"previewSupport\":\"NATIVE_ONLY\""));
    }

    @Test
    void fullAndApproximateWidgetDeclarationsAreReportedSeparately() {
        class Widget implements io.github.micaui.core.CustomWidget {
            private final PreviewSupport support;
            Widget(PreviewSupport support) { this.support = support; }
            public Size measure(java.util.function.ToIntFunction<String> width) { return new Size(12, 10); }
            public PreviewSupport previewSupport() { return support; }
            public void render(io.github.micaui.core.Painter p, Rect b) { p.fill(b, 0xff209040); }
        }
        var result = Preview.render(120, 80, 1, textWidth -> {
            var root = io.github.micaui.core.UI.row("root").children(
                    io.github.micaui.core.UI.custom("full", new Widget(io.github.micaui.core.CustomWidget.PreviewSupport.FULL)),
                    io.github.micaui.core.UI.custom("approx", new Widget(io.github.micaui.core.CustomWidget.PreviewSupport.APPROXIMATE))).build();
            return new io.github.micaui.core.UiSession(java.util.List.of(
                    new io.github.micaui.core.UiSession.Window("main", "", root, 0, 0, false)), textWidth);
        }, session -> {}, io.github.micaui.core.Theme.VANILLA);
        assertTrue(result.layoutJson().contains("\"previewSupport\":\"FULL\""));
        assertTrue(result.layoutJson().contains("\"widget\":\"approx\""));
        assertFalse(result.layoutJson().contains("\"widget\":\"full\""));
    }

    @Test
    void sharedRelayoutExampleMovesTheSlotAfterButtonRelease() {
        var result = Preview.render(200, 160, 1, io.github.micaui.core.RelayoutDemoUi::open, ui -> {
            Rect before = ui.frame().view("input").bounds();
            Rect button = ui.frame().view("resize-meter").bounds();
            assertTrue(ui.press(button.x() + 1, button.y() + 1, 0,
                    id -> io.github.micaui.core.RelayoutDemoUi.action(ui, id)));
            assertEquals(before, ui.frame().view("input").bounds());
            ui.release(button.x() + 1, button.y() + 1, 0);
            assertTrue(ui.applyPendingLayout());
            assertEquals(before.x() + 40, ui.frame().view("input").bounds().x());
        }, io.github.micaui.core.Theme.VANILLA);
        assertEquals("FULL", result.frame().view("meter").node().customWidget().previewSupport().name());
        assertFalse(result.layoutJson().contains("PREVIEW_SUPPORT_UNDECLARED"));
        assertTrue(result.layoutJson().contains("\"widget\":\"native-detail\""));
        assertTrue(result.layoutJson().contains("UNSUPPORTED_RENDER_COMMAND"));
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
        Preview.main(new String[] {"--washer-fixture", first.toString()});
        Preview.main(new String[] {"--washer-fixture", second.toString()});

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
