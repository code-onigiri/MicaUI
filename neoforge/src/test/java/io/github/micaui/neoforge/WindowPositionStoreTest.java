package io.github.micaui.neoforge;

import static org.junit.jupiter.api.Assertions.*;
import io.github.micaui.core.UiSession;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WindowPositionStoreTest {
    @Test
    void savesSettingsAndReadsOlderPositionOnlyFiles(@TempDir Path directory) throws Exception {
        Path path = directory.resolve("settings.properties");
        var position = new UiSession.WindowPosition(-12, 25);
        var settings = new UiSession.WindowSettings(position, 120, 80, true);
        WindowPositionStore.save(path, Map.of("window", position), Map.of("window", settings));
        assertEquals(Map.of("window", position), WindowPositionStore.load(path));
        assertEquals(Map.of("window", settings), WindowPositionStore.loadSettings(path));
        Files.writeString(path, "window.x=3\nwindow.y=4\nother.x=garbage\nother.y=1\n");
        assertEquals(Map.of("window", new UiSession.WindowPosition(3, 4)), WindowPositionStore.load(path));
        assertTrue(WindowPositionStore.loadSettings(path).isEmpty());
        Files.writeString(path, "window.x=3\nwindow.y=4\nwindow.width=2147483647\nwindow.height=100\nwindow.pinned=true\n");
        assertTrue(WindowPositionStore.loadSettings(path).isEmpty());
    }
}
