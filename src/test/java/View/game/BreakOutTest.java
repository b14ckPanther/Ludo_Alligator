package View.game;

import View.ui.Movie;
import View.ui.Settings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BreakOutTest {
    private final BreakOut scene = new BreakOut();
    private final AtomicInteger done = new AtomicInteger();

    @AfterEach
    void putTheOptionBack() {
        scene.close();
        Settings.set(Settings.Flag.DESKTOP, true);
    }

    @Test
    void everyPictureAndSoundIsThere() {
        assertNotNull(getClass().getResource(BreakOut.CRAWL));
        assertNotNull(getClass().getResource(BreakOut.DRAG));
        assertNotNull(getClass().getResource(BreakOut.GLASS));
        for (String clip : BreakOut.CLIPS) {
            assertNotNull(getClass().getResource("/sounds/" + clip + ".wav"), clip);
        }
    }

    @Test
    void theFilmHasNoBackground() throws InterruptedException {
        Movie film = Movie.cutOut(BreakOut.CRAWL);
        for (int i = 0; i < 200 && !film.isReady(); i++) {
            Thread.sleep(20);
        }
        BufferedImage picture = new BufferedImage(1280, 720, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        assertTrue(film.paint(g, 1280, 720));
        g.dispose();
        film.close();
        assertEquals(0, picture.getRGB(20, 20) >>> 24, "the corner is see-through");
        assertEquals(255, picture.getRGB(1000, 330) >>> 24, "the alligator is not");
    }

    @Test
    void turnedOffTheHuntGoesOnAtOnce() {
        Settings.set(Settings.Flag.DESKTOP, false);
        scene.play(done::incrementAndGet);
        assertEquals(1, done.get());
        assertFalse(scene.isOpen());
    }

    @Test
    void skippingGoesOnWithTheHuntOnce() {
        scene.play(done::incrementAndGet);
        scene.skip();
        scene.skip();
        assertEquals(1, done.get());
        assertFalse(scene.isOpen());
        assertFalse(scene.isVisible());
    }

    @Test
    void theHoleIsInsideTheGame() {
        for (int[] size : new int[][] {{1120, 700}, {1512, 982}, {2560, 1080}, {900, 1200}}) {
            Rectangle2D hole = BreakOut.hole(size[0], size[1]);
            assertTrue(new Rectangle2D.Double(0, 0, size[0], size[1]).contains(hole));
        }
    }
}
