package View.game;

import Model.Player;
import Model.PlayerColor;
import View.ui.Settings;
import View.ui.Sfx;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The scenes of a game with teams: both can be skipped, and what comes after them always runs once. */
class TeamSceneTest {
    private final Player red = new Player("Aya", PlayerColor.RED);
    private final Player green = new Player("Nour", PlayerColor.GREEN);
    private final Player yellow = new Player("Lama", PlayerColor.YELLOW);
    private final Player blue = new Player("Sleeman", PlayerColor.BLUE);
    private final List<String> after = new ArrayList<>();
    private final TeamScene scene = new TeamScene();
    private boolean effectsWereOn;
    private boolean scenesWereOn;

    @BeforeEach
    void ready() {
        effectsWereOn = Sfx.get().effectsOn();
        scenesWereOn = Settings.on(Settings.Flag.SCENES);
        Sfx.get().setEffectsOn(false);
        Settings.set(Settings.Flag.SCENES, true);
        scene.setSize(900, 600);
    }

    @AfterEach
    void back() throws Exception {
        SwingUtilities.invokeAndWait(scene::close);
        Sfx.get().setEffectsOn(effectsWereOn);
        Settings.set(Settings.Flag.SCENES, scenesWereOn);
    }

    private BufferedImage paint() {
        BufferedImage picture = new BufferedImage(900, 600, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = picture.createGraphics();
        scene.paintComponent(g);
        g.dispose();
        return picture;
    }

    @Test
    void spaceGoesOnFromTwoAgainstTwo() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            scene.face(List.of(red, yellow, green, blue), () -> after.add("done"));
            assertEquals(TeamScene.Film.FACING, scene.film());
            assertTrue(scene.isVisible());
            paint();
            scene.skip();
            scene.skip();
            assertFalse(scene.isOpen());
            assertFalse(scene.isVisible());
        });
        assertEquals(List.of("done"), after);
    }

    @Test
    void aClickGoesOnFromTheWinners() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            scene.won(yellow, red, () -> after.add("done"));
            assertEquals(TeamScene.Film.WON, scene.film());
            BufferedImage picture = paint();
            Color middle = new Color(picture.getRGB(250, 300));
            assertTrue(middle.getRed() + middle.getGreen() + middle.getBlue() > 0, "something is drawn");
            scene.dispatchEvent(new MouseEvent(scene, MouseEvent.MOUSE_PRESSED, 0, 0, 10, 10, 1, false));
            assertFalse(scene.isOpen());
        });
        assertEquals(List.of("done"), after);
    }

    @Test
    void closingForgetsWhatComesAfter() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            scene.won(green, blue, () -> after.add("done"));
            scene.close();
            scene.skip();
        });
        assertEquals(List.of(), after);
    }

    @Test
    void withoutScenesTheGameGoesOnAtOnce() throws Exception {
        Settings.set(Settings.Flag.SCENES, false);
        SwingUtilities.invokeAndWait(() -> {
            scene.face(List.of(red, yellow, green, blue), () -> after.add("faced"));
            scene.won(red, yellow, () -> after.add("won"));
            assertFalse(scene.isOpen());
        });
        assertEquals(List.of("faced", "won"), after);
    }
}
