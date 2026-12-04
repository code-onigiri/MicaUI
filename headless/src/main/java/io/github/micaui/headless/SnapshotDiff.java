package io.github.micaui.headless;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;

/** Exact ARGB comparison of two equally sized snapshots. */
public final class SnapshotDiff {
    public record Result(long changedPixels, BufferedImage image) {
        public void save(Path file) throws IOException {
            Files.createDirectories(file.toAbsolutePath().getParent());
            if (!ImageIO.write(image, "png", file.toFile())) throw new IOException("PNG encoder unavailable");
        }
    }

    private SnapshotDiff() {}

    /** Unchanged pixels retain their color at reduced opacity. Changes are marked in magenta. */
    public static Result compare(BufferedImage expected, BufferedImage actual) {
        int width = expected.getWidth();
        int height = expected.getHeight();
        if (width != actual.getWidth() || height != actual.getHeight()) {
            throw new IllegalArgumentException("Snapshot dimensions differ: " + width + "x" + height
                    + " vs " + actual.getWidth() + "x" + actual.getHeight());
        }
        var diff = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        long changes = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int pixel = expected.getRGB(x, y);
                if (pixel != actual.getRGB(x, y)) {
                    changes++;
                    diff.setRGB(x, y, 0xffff00ff);
                } else {
                    int fadedAlpha = (pixel >>> 24) / 4;
                    diff.setRGB(x, y, (pixel & 0x00ffffff) | (fadedAlpha << 24));
                }
            }
        }
        return new Result(changes, diff);
    }

    static void run(String[] args) throws IOException {
        if (args.length != 4) throw new IllegalArgumentException("Usage: Preview --diff expected.png actual.png diff.png");
        var result = compare(read(Path.of(args[1])), read(Path.of(args[2])));
        Path output = Path.of(args[3]).toAbsolutePath();
        result.save(output);
        if (result.changedPixels() != 0) {
            throw new IllegalStateException(result.changedPixels() + " pixels changed. Diff written to " + output);
        }
        System.out.println("Snapshots match. Diff written to " + output);
    }

    private static BufferedImage read(Path path) throws IOException {
        BufferedImage image = ImageIO.read(path.toFile());
        if (image == null) throw new IOException("Unsupported image: " + path);
        return image;
    }
}
