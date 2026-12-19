package View.screens;

import View.ui.Theme;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The moving pictures of the guide: every chapter has one, and it can be drawn at any moment. */
class GuideSceneTest {

    @BeforeAll
    static void noWindow() {
        // the scenes are only drawn into images here
        System.setProperty("java.awt.headless", "true");
    }

    @Test
    void everyChapterHasASceneWithAPosterInside() {
        for (GuideChapter chapter : GuideChapter.values()) {
            GuideScene scene = GuideScene.of(chapter);
            assertTrue(scene.length() >= 6, chapter + " is long enough to follow");
            assertTrue(scene.poster() > 0 && scene.poster() < scene.length(), chapter + " poster");
        }
    }

    @Test
    void everySceneShowsAllThreeSteps() {
        for (GuideChapter chapter : GuideChapter.values()) {
            GuideScene scene = GuideScene.of(chapter);
            Set<Integer> shown = new HashSet<>();
            for (int round = 0; round < 6; round++) {
                for (double t = 0; t < scene.length(); t += 0.1) {
                    int step = scene.step(t, round);
                    assertTrue(step >= -1 && step <= 2, chapter + " step " + step);
                    shown.add(step);
                }
            }
            assertTrue(shown.containsAll(Set.of(0, 1, 2)), chapter + " shows steps " + shown);
        }
    }

    @Test
    void everySceneCanBeDrawnAtAnyMoment() {
        int w = (int) GuideScene.WIDTH / 2;
        int h = (int) GuideScene.HEIGHT / 2;
        for (GuideChapter chapter : GuideChapter.values()) {
            GuideScene scene = GuideScene.of(chapter);
            for (int round = 0; round < 2; round++) {
                for (double t = 0; t <= scene.length(); t += scene.length() / 16) {
                    BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = Theme.quality(image.getGraphics());
                    g.translate(w / 2.0, h / 2.0);
                    g.scale(0.5, 0.5);
                    scene.paint(g, t, round, 0.5);
                    g.dispose();
                    assertTrue(painted(image), chapter + " at " + t + " s draws something");
                }
            }
            scene.forget();
        }
    }

    private static boolean painted(BufferedImage image) {
        for (int y = 0; y < image.getHeight(); y += 4) {
            for (int x = 0; x < image.getWidth(); x += 4) {
                if ((image.getRGB(x, y) >>> 24) != 0) {
                    return true;
                }
            }
        }
        return false;
    }

    @Test
    void hopStartsAndEndsOnItsSquares() {
        double[][] way = {{0.5, 0.5}, {1.5, 0.5}, {2.5, 0.5}};
        assertArrayEquals(new double[]{0.5, 0.5, 0, 0}, GuideArt.hop(way, -1, 0.5), 1e-9);
        double[] middle = GuideArt.hop(way, 0.5, 0.5);
        assertEquals(1.0, middle[0], 1e-9);
        assertEquals(0.5, middle[2], 1e-9, "highest in the middle of a hop");
        double[] end = GuideArt.hop(way, 5, 0.5);
        assertArrayEquals(new double[]{2.5, 0.5, 0, 0}, end, 1e-9);
    }

    @Test
    void boardFitsTheSpaceItIsGiven() {
        double cell = GuideArt.Plane.fit(15.7, 15.7, 600, 396);
        assertTrue(GuideArt.Plane.width(15.7, 15.7, cell) <= 600 + 1e-6);
        assertTrue(GuideArt.Plane.height(15.7, 15.7, cell) <= 396 + 1e-6);
    }

    @Test
    void windowComesInAndGoesOut() {
        assertEquals(0, GuideArt.window(0.9, 1, 3, 0.2), 1e-9);
        assertEquals(1, GuideArt.window(2, 1, 3, 0.2), 1e-9);
        assertEquals(0.5, GuideArt.window(1.1, 1, 3, 0.2), 1e-9);
        assertEquals(0, GuideArt.window(3.1, 1, 3, 0.2), 1e-9);
    }
}
