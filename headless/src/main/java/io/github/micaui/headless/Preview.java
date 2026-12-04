package io.github.micaui.headless;

import io.github.micaui.core.Binding;
import io.github.micaui.core.FurnaceUi;
import io.github.micaui.core.Painter;
import io.github.micaui.core.Rect;
import io.github.micaui.core.ResourceAmount;
import io.github.micaui.core.ResourceMonitorUi;
import io.github.micaui.core.UiSession;
import io.github.micaui.core.WasherUi;
import io.github.micaui.core.Theme;
import io.github.micaui.core.UI;
import io.github.micaui.core.RelayoutDemoUi;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.StringJoiner;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/** CPU preview of the same screen definition used by the NeoForge demo. */
public final class Preview {
    private static final int WIDTH = 427;
    private static final int HEIGHT = 240;
    private static final int SCALE = 2;

    private Preview() {}

    private enum SlotFixture { NONE, WASHER, FURNACE }

    private record Assets(FurnaceArrow arrow, BitmapFont font, ButtonSprite button) {
        static Assets load(Path clientJar) throws IOException {
            try (ZipFile jar = new ZipFile(clientJar.toFile())) {
                return new Assets(FurnaceArrow.load(jar), BitmapFont.load(jar), ButtonSprite.load(jar));
            }
        }
    }

    /** Reusable CPU preview; font and vanilla sprite rendering are approximate. */
    public record Result(BufferedImage image, UiSession.Frame frame, String layoutJson) {
        public void save(Path directory) throws IOException {
            Files.createDirectories(directory);
            if (!ImageIO.write(image, "png", directory.resolve("screenshot.png").toFile())) throw new IOException("PNG encoder unavailable");
            Files.writeString(directory.resolve("layout.json"), layoutJson);
        }
    }

    public static Result render(int width, int height, int scale,
            Function<ToIntFunction<String>, UiSession> factory, Consumer<UiSession> setup, Theme theme) {
        return renderWithAssets(width, height, scale, factory, setup, theme, new Assets(null, null, null));
    }

    /** Uses an installed Minecraft 1.21.1 client JAR for font and GUI textures. */
    public static Result render(int width, int height, int scale,
            Function<ToIntFunction<String>, UiSession> factory, Consumer<UiSession> setup, Theme theme,
            Path clientJar) throws IOException {
        return renderWithAssets(width, height, scale, factory, setup, theme, Assets.load(clientJar));
    }

    private static Result renderWithAssets(int width, int height, int scale,
            Function<ToIntFunction<String>, UiSession> factory, Consumer<UiSession> setup, Theme theme, Assets assets) {
        if (width <= 0 || height <= 0 || scale <= 0) throw new IllegalArgumentException("Invalid preview dimensions");
        var image = new BufferedImage(Math.multiplyExact(width, scale), Math.multiplyExact(height, scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.scale(scale, scale);
            graphics.setFont(new Font(Font.DIALOG, Font.PLAIN, 9));
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            Raster raster = new Raster(graphics, assets.arrow(), assets.font(), assets.button(), SlotFixture.NONE);
            raster.fill(new Rect(0, 0, width, height), 0xff262a30);
            UiSession session = factory.apply(raster::textWidth);
            try {
                session.resize(width, height);
                setup.accept(session);
                session.applyPendingLayout();
                UiSession.Frame frame = session.frame();
                Painter.draw(frame, raster, 0, session.focusIndicatorId(), theme);
                return new Result(image, frame, layoutJson(frame, assets.arrow() != null, assets.font() != null,
                        assets.button() != null, false, false, width, height, scale));
            } finally {
                session.dispose();
            }
        } finally {
            graphics.dispose();
        }
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && args[0].equals("--diff")) {
            SnapshotDiff.run(args);
            return;
        }
        String sample = args.length == 0 ? "washer" : switch (args[0]) {
            case "--furnace" -> "furnace";
            case "--resources" -> "resources";
            case "--relayout" -> "relayout";
            case "--relayout-expanded" -> "relayout-expanded";
            case "--washer-fixture" -> "washer-fixture";
            case "--simulate-washer" -> "washer-simulation";
            default -> "washer";
        };
        boolean furnace = sample.equals("furnace");
        int first = sample.equals("washer") ? 0 : 1;
        if (args.length > first + 2) {
            throw new IllegalArgumentException(
                    "Usage: Preview [--furnace|--resources|--relayout|--relayout-expanded|--washer-fixture|--simulate-washer] [output-directory] [minecraft-client-jar]");
        }
        Path directory = args.length > first ? Path.of(args[first])
                : Path.of("build/micaui", sample);
        Assets assets = new Assets(null, null, null);
        if (args.length == first + 2) {
            assets = Assets.load(Path.of(args[first + 1]));
        }
        Files.createDirectories(directory);
        BufferedImage image = new BufferedImage(WIDTH * SCALE, HEIGHT * SCALE, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        UiSession.Frame frame;
        try {
            graphics.scale(SCALE, SCALE);
            graphics.setFont(new Font(Font.DIALOG, Font.PLAIN, 9));
            graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
            SlotFixture fixture = furnace ? SlotFixture.FURNACE : sample.equals("washer-fixture") ? SlotFixture.WASHER : SlotFixture.NONE;
            Raster raster = new Raster(graphics, assets.arrow(), assets.font(), assets.button(), fixture);
            raster.fill(new Rect(0, 0, WIDTH, HEIGHT), 0xff262a30);
            UiSession session = switch (sample) {
                case "furnace" -> FurnaceUi.open(raster::textWidth, Binding.constant(0.45), Binding.constant(0.65));
                case "resources" -> ResourceMonitorUi.open(raster::textWidth,
                        Binding.constant(new ResourceAmount(6_000, 8_000, "mB", ResourceMonitorUi.WATER_COLOR)),
                        Binding.constant(new ResourceAmount(80_000, 100_000, "FE", ResourceMonitorUi.ENERGY_COLOR)));
                case "relayout", "relayout-expanded" -> RelayoutDemoUi.open(raster::textWidth);
                default -> WasherUi.open(raster::textWidth);
            };
            session.resize(WIDTH, HEIGHT);
            if (sample.equals("washer-fixture")) {
                placeWasherWindows(session);
            }
            if (sample.equals("relayout-expanded")) {
                RelayoutDemoUi.action(session, "resize-meter");
                session.applyPendingLayout();
            }
            if (sample.equals("washer-simulation")) WasherScenario.run(session);
            frame = session.frame();
            Painter.draw(frame, raster, 0.45, session.focusIndicatorId());
        } finally {
            graphics.dispose();
        }
        if (!ImageIO.write(image, "png", directory.resolve("screenshot.png").toFile())) {
            throw new IOException("PNG encoder unavailable");
        }
        Files.writeString(directory.resolve("layout.json"),
                layoutJson(frame, assets.arrow() != null, assets.font() != null, assets.button() != null,
                        furnace && (assets.arrow() == null || assets.arrow().flame() == null),
                        furnace || sample.equals("washer-fixture")));
        System.out.println(directory.toAbsolutePath());
    }

    private static void placeWasherWindows(UiSession session) {
        Rect main = session.frame().windows().getFirst().bounds();
        int sidebarX = main.right() + 8;
        session.toggle(WasherUi.INFO_WINDOW);
        Rect info = moveFrontWindow(session, sidebarX, main.y());
        session.toggle(WasherUi.SERVICE_WINDOW);
        moveFrontWindow(session, sidebarX, info.bottom() + 8);
    }

    private static Rect moveFrontWindow(UiSession session, int x, int y) {
        Rect bounds = session.frame().windows().getLast().bounds();
        session.press(bounds.x() + 5, bounds.y() + 5, 0, ignored -> {});
        session.drag(x + 5, y + 5);
        session.cancelDrag();
        return session.frame().windows().getLast().bounds();
    }

    private static String layoutJson(UiSession.Frame frame, boolean hasFurnaceArrow, boolean hasBitmapFont,
                                     boolean hasButtonSprite, boolean fallbackFuel, boolean hasItemFixture) {
        return layoutJson(frame, hasFurnaceArrow, hasBitmapFont, hasButtonSprite, fallbackFuel, hasItemFixture, WIDTH, HEIGHT, SCALE);
    }

    private static String layoutJson(UiSession.Frame frame, boolean hasFurnaceArrow, boolean hasBitmapFont,
                                     boolean hasButtonSprite, boolean fallbackFuel, boolean hasItemFixture,
                                     int width, int height, int scale) {
        StringJoiner windows = new StringJoiner(",\n    ");
        for (UiSession.WindowView window : frame.windows()) {
            windows.add("{\"id\":" + quote(window.id()) + ",\"bounds\":" + rect(window.bounds())
                    + ",\"floating\":" + window.floating() + "}");
        }
        StringJoiner views = new StringJoiner(",\n    ");
        StringJoiner diagnostics = new StringJoiner(",\n    ");
        boolean nonAscii = hasBitmapFont && (frame.views().stream().anyMatch(view -> !ascii(view.node().text()))
                || frame.windows().stream().anyMatch(window -> !ascii(window.title())));
        String approximations = (hasItemFixture ? "Item symbols approximate the native renderer." : "")
                + (hasButtonSprite ? "" : " Button skin uses fallback drawing.")
                + (hasBitmapFont ? "" : " Text uses the system font fallback.")
                + (nonAscii ? " Non-ASCII text uses the system font fallback." : "")
                + (hasFurnaceArrow ? "" : " Furnace arrow uses fallback drawing.")
                + (fallbackFuel ? " Fuel indicator uses fallback drawing." : "");
        if (!approximations.isBlank()) {
            diagnostics.add("{\"code\":\"PREVIEW_APPROXIMATION\",\"message\":" + quote(approximations.strip()) + "}");
        }
        if (!hasItemFixture && frame.views().stream().anyMatch(view -> view.visible() && view.node().kind() == UI.Kind.SLOT)) {
            diagnostics.add("{\"code\":\"PREVIEW_SLOT_CONTENT_UNAVAILABLE\",\"message\":"
                    + quote("Slot contents are not supplied; slots are empty in the preview.") + "}");
        }
        for (UiSession.View view : frame.views()) {
            String support = view.node().kind() == UI.Kind.CUSTOM ? view.node().customWidget().previewSupport().name() : null;
            views.add("{\"id\":" + quote(view.node().id()) + ",\"kind\":" + quote(view.node().kind().name())
                    + ",\"window\":" + quote(view.windowId()) + ",\"parent\":" + quote(view.parentId())
                    + ",\"bounds\":" + rect(view.bounds()) + ",\"visible\":" + view.visible()
                    + ",\"clip\":" + rect(view.clip())
                    + ",\"slotId\":" + (view.node().slotId() < 0 ? "null" : view.node().slotId())
                    + ",\"previewSupport\":" + quote(support) + "}");
            if (view.visible() && support != null && !support.equals("FULL")) {
                String code = switch (support) {
                    case "NATIVE_ONLY" -> "UNSUPPORTED_RENDER_COMMAND";
                    case "APPROXIMATE" -> "PREVIEW_APPROXIMATION";
                    default -> "PREVIEW_SUPPORT_UNDECLARED";
                };
                diagnostics.add("{\"code\":" + quote(code) + ",\"widget\":" + quote(view.node().id())
                        + ",\"message\":" + quote("Custom widget preview support: " + support) + "}");
            }
        }
        return """
                {
                  "viewport":{"width":%d,"height":%d,"scale":%d},
                  "windows":[
                    %s
                  ],
                  "widgets":[
                    %s
                  ],
                  "diagnostics":[
                    %s
                  ]
                }
                """.formatted(width, height, scale, windows, views, diagnostics);
    }

    private static String rect(Rect b) {
        return "{\"x\":%d,\"y\":%d,\"width\":%d,\"height\":%d}"
                .formatted(b.x(), b.y(), b.width(), b.height());
    }

    private static boolean ascii(String text) {
        return text.chars().allMatch(ch -> ch >= 32 && ch <= 126);
    }

    private static String quote(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder result = new StringBuilder("\"");
        value.codePoints().forEach(codePoint -> {
            if (codePoint == '"' || codePoint == '\\') {
                result.append('\\').appendCodePoint(codePoint);
            } else if (codePoint < 32) {
                result.append("\\u%04x".formatted(codePoint));
            } else {
                result.appendCodePoint(codePoint);
            }
        });
        return result.append('"').toString();
    }

    private record FurnaceArrow(BufferedImage background, BufferedImage fill, BufferedImage flame) {
        static FurnaceArrow load(ZipFile jar) throws IOException {
            var texture = readGuiTexture(jar, "container/furnace.png");
            var fill = readGuiTexture(jar, "sprites/container/furnace/burn_progress.png");
            if (texture == null || fill == null || texture.getWidth() < 103 || texture.getHeight() < 50
                    || fill.getWidth() != 24 || fill.getHeight() != 16) {
                throw new IOException("Expected Minecraft 1.21.1 furnace textures in " + jar.getName());
            }
            var flame = readGuiTexture(jar, "sprites/container/furnace/lit_progress.png");
            if (flame != null && (flame.getWidth() != 14 || flame.getHeight() != 14)) {
                throw new IOException("Expected the 14×14 Minecraft 1.21.1 furnace flame in " + jar.getName());
            }
            return new FurnaceArrow(texture.getSubimage(79, 34, 24, 16), fill, flame);
        }
    }

    static BufferedImage readGuiTexture(ZipFile jar, String path) throws IOException {
        var entry = jar.getEntry("assets/minecraft/textures/gui/" + path);
        if (entry == null) {
            return null;
        }
        try (var data = jar.getInputStream(entry)) {
            var image = ImageIO.read(data);
            if (image == null) {
                throw new IOException("Invalid GUI texture " + path + " in " + jar.getName());
            }
            return image;
        }
    }

    private record Raster(Graphics2D graphics, FurnaceArrow furnaceArrow, BitmapFont bitmapFont,
                          ButtonSprite buttonSprite, SlotFixture fixture) implements Painter {
        @Override
        public boolean isHeadless() { return true; }
        @Override
        public void withClip(Rect bounds, Runnable draw) {
            var previous = graphics.getClip();
            graphics.clipRect(bounds.x(), bounds.y(), bounds.width(), bounds.height());
            try {
                draw.run();
            } finally {
                graphics.setClip(previous);
            }
        }

        private int textWidth(String value) {
            if (bitmapFont == null) return graphics.getFontMetrics().stringWidth(value);
            int width = 0;
            for (int start = 0; start < value.length();) {
                boolean bitmap = isBitmap(value.codePointAt(start));
                int end = runEnd(value, start, bitmap);
                String run = value.substring(start, end);
                width += bitmap ? bitmapFont.width(run) : graphics.getFontMetrics().stringWidth(run);
                start = end;
            }
            return width;
        }

        @Override
        public void fill(Rect b, int argb) {
            graphics.setColor(new Color(argb, true));
            graphics.fillRect(b.x(), b.y(), b.width(), b.height());
        }

        @Override
        public void text(String value, int x, int y, int argb, boolean shadow) {
            if (bitmapFont != null) {
                for (int start = 0; start < value.length();) {
                    boolean bitmap = isBitmap(value.codePointAt(start));
                    int end = runEnd(value, start, bitmap);
                    String run = value.substring(start, end);
                    if (bitmap) bitmapFont.draw(graphics, run, x, y, argb, shadow);
                    else drawFallback(run, x, y, argb, shadow);
                    x += bitmap ? bitmapFont.width(run) : graphics.getFontMetrics().stringWidth(run);
                    start = end;
                }
                return;
            }
            drawFallback(value, x, y, argb, shadow);
        }

        private static boolean isBitmap(int codePoint) { return codePoint >= 32 && codePoint <= 126; }

        private static int runEnd(String value, int start, boolean bitmap) {
            int end = start;
            while (end < value.length() && isBitmap(value.codePointAt(end)) == bitmap) {
                end += Character.charCount(value.codePointAt(end));
            }
            return end;
        }

        private void drawFallback(String value, int x, int y, int argb, boolean shadow) {
            // Java's logical font metrics include extra ascent above the visible glyphs.
            // Position the fallback glyphs inside Minecraft's 8-pixel text box.
            int baseline = y + Math.max(0, graphics.getFontMetrics().getAscent() - 5);
            if (shadow) {
                graphics.setColor(new Color(0xff282828, true));
                graphics.drawString(value, x + 1, baseline + 1);
            }
            graphics.setColor(new Color(argb, true));
            graphics.drawString(value, x, baseline);
        }

        @Override
        public void button(Rect b) {
            if (buttonSprite != null) {
                buttonSprite.draw(graphics, b);
                return;
            }
            fill(b, 0xff000000);
            if (b.width() > 2 && b.height() > 2) {
                Painter.bevel(this, new Rect(b.x() + 1, b.y() + 1, b.width() - 2, b.height() - 2),
                        0xff6f6f6f, 0xffaaaaaa, 0xff565656);
            }
        }

        @Override
        public void progressArrow(Rect b, int filledWidth) {
            if (furnaceArrow == null) {
                Painter.super.progressArrow(b, filledWidth);
                return;
            }
            graphics.drawImage(furnaceArrow.background(), b.x(), b.y(), null);
            if (filledWidth > 0) {
                graphics.drawImage(furnaceArrow.fill(), b.x(), b.y(), b.x() + filledWidth, b.bottom(),
                        0, 0, filledWidth, b.height(), null);
            }
        }

        @Override
        public void fuelIndicator(Rect b, int filledHeight) {
            if (furnaceArrow == null || furnaceArrow.flame() == null) {
                Painter.super.fuelIndicator(b, filledHeight);
                return;
            }
            if (filledHeight > 0) {
                int start = b.height() - filledHeight;
                graphics.drawImage(furnaceArrow.flame(), b.x(), b.y() + start, b.right(), b.bottom(),
                        0, start, b.width(), b.height(), null);
            }
        }

        @Override
        public void slotContents(int slotId, Rect b) {
            if (fixture == SlotFixture.NONE) return;
            if (fixture == SlotFixture.FURNACE) {
                switch (slotId) {
                    case FurnaceUi.INPUT -> item(b, 0xffaf8061, "5");
                    case FurnaceUi.FUEL -> item(b, 0xff363437, "");
                    case FurnaceUi.OUTPUT -> item(b, 0xffe3e4e6, "3");
                    default -> { }
                }
                return;
            }
            int color = switch (slotId) {
                case WasherUi.INPUT -> 0xffaf8061;
                case WasherUi.OUTPUT -> 0xffe3e4e6;
                case WasherUi.SERVICE -> 0xff7da292;
                default -> 0;
            };
            if (color != 0) {
                item(b, color, slotId == WasherUi.INPUT ? "32" : slotId == WasherUi.OUTPUT ? "16" : "");
            }
        }

        private void item(Rect b, int color, String count) {
            fill(new Rect(b.x() + 4, b.y() + 4, 10, 8), color);
            fill(new Rect(b.x() + 6, b.y() + 3, 6, 10), color);
            if (!count.isEmpty()) {
                text(count, b.right() - textWidth(count), b.y() + 10, 0xffffffff, true);
            }
        }
    }
}
