package View.ui;

import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The films of the game play to their end, and a missing one never stops the game. */
class MovieTest {
    private final BufferedImage screen = new BufferedImage(320, 200, BufferedImage.TYPE_INT_RGB);

    @Test
    void theAttackPlaysToItsEnd() throws Exception {
        Movie film = new Movie("/damascus/movies/attack.reel");
        Graphics2D g = screen.createGraphics();
        waitUntil(film::isReady);
        assertTrue(film.paint(g, 320, 200));
        assertFalse(film.isOver());
        waitUntil(() -> {
            film.paint(g, 320, 200);
            return film.isOver();
        });
        assertTrue(film.isOver());
        assertFalse(film.isBroken());
        film.close();
        g.dispose();
    }

    @Test
    void aMissingFilmIsOverAtOnce() throws Exception {
        Movie film = new Movie("/damascus/movies/none.reel");
        waitUntil(film::isBroken);
        assertTrue(film.isOver());
    }

    private static void waitUntil(java.util.function.BooleanSupplier done) throws InterruptedException {
        long until = System.currentTimeMillis() + 10_000;
        while (!done.getAsBoolean() && System.currentTimeMillis() < until) {
            Thread.sleep(20);
        }
    }
}
