package View;

import org.junit.jupiter.api.Test;

import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The intro's skip hint, and how the film fills the window. */
class SkipHintTest {
    private static final long MS = 1_000_000L;
    private int repaints;

    private final SkipHint hint = new SkipHint(0) {
        @Override
        public void repaint() {
            repaints++;
        }
    };

    private boolean run(long fromMs, long toMs) {
        boolean skip = false;
        for (long t = fromMs; t < toMs; t += 16) {
            skip |= hint.tick(t * MS);
        }
        return skip;
    }

    @Test
    void theHintFadesAwayCompletelyAndThenRests() {
        assertFalse(run(0, 2900));
        assertEquals(0.4, hint.opacity(), 1e-9);
        run(2900, 5000);
        assertEquals(0, hint.opacity());
        repaints = 0;
        run(5000, 25000);
        assertEquals(0, repaints, "a hint that can't be seen must not make the film draw again");
    }

    @Test
    void holdingSpaceSkips() {
        hint.press(1000 * MS);
        assertFalse(run(1000, 1690));
        assertTrue(run(1696, 1720));
    }

    @Test
    void aTapDoesNotSkip() {
        hint.press(1000 * MS);
        run(1000, 1200);
        hint.release(1200 * MS);
        assertFalse(run(1200, 4000));
    }

    @Test
    void keyRepeatOnLinuxIsOneHold() {
        hint.press(0);
        boolean skip = false;
        for (long t = 0; t < 800; t += 40) {
            hint.release(t * MS);
            hint.press((t + 1) * MS);
            skip |= run(t + 2, t + 40);
        }
        assertTrue(skip);
    }

    @Test
    void theFilmCoversTheWindowAndStaysInTheMiddle() {
        for (int[] size : new int[][]{{1920, 1080}, {1512, 982}, {2560, 1080}, {1120, 700}}) {
            AffineTransform t = FilmScreen.cover(size[0], size[1]);
            Point2D from = t.transform(new Point2D.Double(0, 0), null);
            Point2D to = t.transform(new Point2D.Double(FilmScreen.WIDTH, FilmScreen.HEIGHT), null);
            assertTrue(from.getX() <= 1e-9 && from.getY() <= 1e-9);
            assertTrue(to.getX() >= size[0] - 1e-9 && to.getY() >= size[1] - 1e-9);
            assertEquals(size[0], from.getX() + to.getX(), 1e-6);
            assertEquals(size[1], from.getY() + to.getY(), 1e-6);
            assertEquals(t.getScaleX(), t.getScaleY());
        }
    }
}
