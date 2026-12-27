package View.game;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The clock of The Hunt: how it hangs on the wall, when it can be pressed, and the order of the scene. */
class TimeClockTest {
    private static final int X = 500;
    private static final int Y = 92;

    private final TimeClock clock = new TimeClock((w, h) -> new Rectangle2D.Double(200, 0, 600, 200), () -> { });

    @BeforeEach
    void size() {
        clock.setSize(1000, 700);
    }

    private BufferedImage picture() {
        BufferedImage picture = new BufferedImage(1000, 700, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        clock.paintOnWall(g);
        g.dispose();
        return picture;
    }

    /** How strong the colors of the glass are, all together. */
    private long color() {
        BufferedImage picture = picture();
        long sum = 0;
        for (int y = 0; y < 200; y++) {
            for (int x = 400; x < 600; x++) {
                int p = picture.getRGB(x, y);
                int r = p >> 16 & 255;
                int b = p & 255;
                sum += p >>> 24 == 0 ? 0 : Math.abs(r - b);
            }
        }
        return sum;
    }

    @Test
    void aHuntWithoutItShowsNothing() {
        clock.offer(true);
        assertEquals(TimeClock.State.NONE, clock.state());
        assertEquals(0, picture().getRGB(X, Y));
    }

    @Test
    void itHangsOverTheBoardAndNotOnIt() {
        clock.hang();
        BufferedImage picture = picture();
        assertTrue(picture.getRGB(X, Y) != 0);
        for (int y = 200; y < 700; y += 3) {
            for (int x = 0; x < 1000; x += 3) {
                assertEquals(0, picture.getRGB(x, y), "the board at " + x + ", " + y);
            }
        }
    }

    @Test
    void onlyTheLitClockCanBePressed() {
        clock.hang();
        assertFalse(clock.contains(X, Y));
        clock.offer(true);
        assertTrue(clock.contains(X, Y));
        assertFalse(clock.contains(X, 400), "the board");
        clock.offer(false);
        assertFalse(clock.contains(X, Y));
    }

    @Test
    void theGameGoesBackOnceAndGoesOnOnce() {
        clock.hang();
        clock.offer(true);
        long before = color();
        List<String> heard = new ArrayList<>();
        clock.play(bite -> heard.add("bite " + bite), () -> heard.add("back"), () -> heard.add("done"));
        clock.skip();
        clock.skip();
        assertEquals(1, heard.stream().filter("back"::equals).count());
        assertEquals("done", heard.get(heard.size() - 1));
        assertEquals(1, heard.stream().filter("done"::equals).count());
        assertFalse(clock.isOpen());

        assertEquals(TimeClock.State.SPENT, clock.state());
        assertTrue(color() < before / 3, "it is dark now");
        clock.offer(true);
        assertEquals(TimeClock.State.SPENT, clock.state(), "only once");
    }

    @Test
    void leavingForgetsWhatComesAfter() {
        clock.hang();
        List<String> heard = new ArrayList<>();
        clock.play(bite -> { }, () -> { }, () -> heard.add("done"));
        int soFar = heard.size(); // without scenes it is done at once
        clock.close();
        clock.skip();
        assertEquals(soFar, heard.size());
    }

    @Test
    void theHandGoesOnceRoundWhileTheClockIsBig() {
        assertEquals(0, TimeClock.swept(TimeClock.GROW));
        assertEquals(360, TimeClock.swept(TimeClock.GROW + TimeClock.SWEEP), 1e-9);
        assertEquals(0, TimeClock.grown(0));
        assertEquals(1, TimeClock.grown(TimeClock.GROW), 1e-9);
        assertEquals(1, TimeClock.grown(TimeClock.GROW + TimeClock.SWEEP), 1e-9);
        assertEquals(0, TimeClock.grown(TimeClock.GROW + TimeClock.SWEEP + TimeClock.BACK), 1e-9);
    }

    @Test
    void itHasASound() {
        for (String clip : TimeClock.CLIPS) {
            assertNotNull(getClass().getResource("/sounds/" + clip + ".wav"), clip);
        }
    }
}
