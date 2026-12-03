package io.github.micaui.neoforge;

import io.github.micaui.core.UiSession;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Client-local window offsets. Unknown or malformed entries are ignored. */
final class WindowPositionStore {
    private static final Logger LOGGER = LoggerFactory.getLogger(WindowPositionStore.class);

    private WindowPositionStore() {}

    static Map<String, UiSession.WindowPosition> load(Path path) {
        Properties properties = new Properties();
        if (!Files.exists(path)) {
            return Map.of();
        }
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.warn("Could not read MicaUI window positions from {}", path, exception);
            return Map.of();
        }
        Map<String, UiSession.WindowPosition> result = new HashMap<>();
        for (String key : properties.stringPropertyNames()) {
            if (!key.endsWith(".x")) {
                continue;
            }
            String id = key.substring(0, key.length() - 2);
            try {
                int x = Integer.parseInt(properties.getProperty(key));
                int y = Integer.parseInt(properties.getProperty(id + ".y", ""));
                result.put(id, new UiSession.WindowPosition(x, y));
            } catch (NumberFormatException exception) {
                LOGGER.warn("Ignoring invalid window position for {}", id);
            }
        }
        return Map.copyOf(result);
    }

    static void save(Path path, Map<String, UiSession.WindowPosition> positions) {
        save(path, positions, Map.of());
    }

    static Map<String, UiSession.WindowSettings> loadSettings(Path path) {
        Map<String, UiSession.WindowPosition> positions = load(path);
        Properties properties = new Properties();
        if (!Files.exists(path)) return Map.of();
        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException | IllegalArgumentException exception) {
            LOGGER.warn("Could not read MicaUI window settings from {}", path, exception);
            return Map.of();
        }
        Map<String, UiSession.WindowSettings> result = new HashMap<>();
        positions.forEach((id, position) -> {
            try {
                String pinned = properties.getProperty(id + ".pinned", "false");
                if (!pinned.equals("true") && !pinned.equals("false")) throw new IllegalArgumentException("Invalid pin state");
                result.put(id, new UiSession.WindowSettings(position,
                        Integer.parseInt(properties.getProperty(id + ".width", "")),
                        Integer.parseInt(properties.getProperty(id + ".height", "")), Boolean.parseBoolean(pinned)));
            } catch (IllegalArgumentException exception) {
                // Older position-only files remain usable through load().
                LOGGER.debug("Ignoring missing or invalid settings for {}", id);
            }
        });
        return Map.copyOf(result);
    }

    static void save(Path path, Map<String, UiSession.WindowPosition> positions, Map<String, UiSession.WindowSettings> settings) {
        Properties properties = new Properties();
        positions.forEach((id, position) -> {
            properties.setProperty(id + ".x", Integer.toString(position.x()));
            properties.setProperty(id + ".y", Integer.toString(position.y()));
        });
        settings.forEach((id, value) -> {
            properties.setProperty(id + ".width", Integer.toString(value.width()));
            properties.setProperty(id + ".height", Integer.toString(value.height()));
            properties.setProperty(id + ".pinned", Boolean.toString(value.pinned()));
        });
        Path temp = null;
        try {
            Files.createDirectories(path.getParent());
            temp = Files.createTempFile(path.getParent(), "micaui-windows-", ".tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                properties.store(writer, "MicaUI client window positions");
            }
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException exception) {
            LOGGER.warn("Could not save MicaUI window positions to {}", path, exception);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException exception) {
                    LOGGER.warn("Could not remove temporary window settings file {}", temp, exception);
                }
            }
        }
    }
}
