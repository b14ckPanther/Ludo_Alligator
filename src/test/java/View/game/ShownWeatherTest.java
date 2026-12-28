package View.game;

import Model.BoardFactory;
import Model.Difficulty;
import Model.Game;
import Model.GameConfig;
import Model.PlayerColor;
import View.ui.Sfx;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The show turns the weather on when the board is already on the screen. */
class ShownWeatherTest {
    private final BufferedImage picture = new BufferedImage(1280, 800, BufferedImage.TYPE_INT_RGB);
    private BoardView view;

    @BeforeAll
    static void noWindow() {
        System.setProperty("java.awt.headless", "true");
    }

    /** How blue the wall is. */
    private int wall() {
        Graphics2D g = picture.createGraphics();
        view.paintRoom(g, 1280, 800);
        g.dispose();
        int blue = 0;
        for (int y = 20; y < 200; y += 10) {
            for (int x = 20; x < 800; x += 10) {
                Color c = new Color(picture.getRGB(x, y));
                blue += c.getBlue() - c.getRed();
            }
        }
        return blue;
    }

    @Test
    void theRainComesOverABoardThatWasSeenBefore() throws Exception {
        boolean effects = Sfx.get().effectsOn();
        Sfx.get().setEffectsOn(false);
        int[] seen = new int[2];
        SwingUtilities.invokeAndWait(() -> {
            Game game = new Game(GameConfig.builder().difficulty(Difficulty.EASY).seat("Aya", PlayerColor.RED)
                    .seat("Sleeman", PlayerColor.BLUE).build(), BoardFactory.create(Difficulty.EASY, new Random(1)), new Random(1));
            view = new BoardView(game);
            view.setSize(1280, 800);
            seen[0] = wall();
            view.showWeather();
            view.setAmbient(true);
        });
        Thread.sleep(8000);
        SwingUtilities.invokeAndWait(() -> {
            seen[1] = wall();
            view.setAmbient(false);
        });
        Sfx.get().setEffectsOn(effects);
        assertTrue(seen[0] < 0, "the courtyard is warm");
        assertTrue(seen[1] > seen[0] / 4, "and blue in the rain: " + seen[0] + " " + seen[1]);
    }
}
