package io.github.micaui.headless;

import static org.junit.jupiter.api.Assertions.*;

import io.github.micaui.core.Theme;
import io.github.micaui.core.WasherUi;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SimulationTest {
    @Test
    void washerScenarioPassesAndProducesInspectableOutput(@TempDir Path output) throws Exception {
        Preview.main(new String[] {"--simulate-washer", output.toString()});
        assertNotNull(ImageIO.read(output.resolve("screenshot.png").toFile()));
        String json = Files.readString(output.resolve("layout.json"));
        assertTrue(json.contains("\"id\":\"service-slot\",\"kind\":\"SLOT\",\"window\":\"service\""));
    }

    @Test
    void modalRoutesKeyboardAndStopsSlotInput() {
        Preview.render(427, 240, 1, WasherUi::open, session -> {
            var sim = new Simulation(session, id -> WasherUi.action(session, id));
            var input = sim.frame().view("input").bounds();
            sim.click("show-dialog");
            assertNull(sim.clickAt(input.x() + 1, input.y() + 1, 1).slotId());
            assertThrows(IllegalArgumentException.class, () -> sim.click("show-service"));
            assertTrue(sim.moveFocus(false));
            assertEquals("dialog-menu", session.focusedId());
            assertTrue(sim.activateFocused());
            assertEquals("popup", sim.frame().windows().getLast().id());
            assertTrue(sim.escape());
            assertTrue(sim.escape());
            assertEquals(WasherUi.INPUT, sim.click("input").slotId());
        }, Theme.VANILLA);
    }

    @Test
    void diffReportsAnAlphaChangeAndWritesTheArtifactBeforeFailing(@TempDir Path output) throws Exception {
        var expected = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        var actual = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
        expected.setRGB(0, 0, 0xffffffff);
        actual.setRGB(0, 0, 0x80ffffff);
        Path first = output.resolve("expected.png");
        Path second = output.resolve("actual.png");
        Path diff = output.resolve("diff.png");
        ImageIO.write(expected, "png", first.toFile());
        ImageIO.write(actual, "png", second.toFile());
        Preview.main(new String[] {"--diff", first.toString(), first.toString(), diff.toString()});
        assertThrows(IllegalStateException.class,
                () -> Preview.main(new String[] {"--diff", first.toString(), second.toString(), diff.toString()}));
        assertEquals(0xffff00ff, ImageIO.read(diff.toFile()).getRGB(0, 0));
        assertThrows(IllegalArgumentException.class,
                () -> SnapshotDiff.compare(expected, new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB)));
    }
}
