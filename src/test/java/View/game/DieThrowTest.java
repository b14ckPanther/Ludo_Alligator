package View.game;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The die flies where the hand threw it, and always ends on the board. */
class DieThrowTest {
    private static final int SIZE = 17;
    private static final double MARGIN = 0.7;

    private static DieThrow thrown(double x, double y, double vx, double vy) {
        return new DieThrow(x, y, vx, vy, SIZE, MARGIN);
    }

    @Test
    void everyThrowEndsOnTheBoardAndLiesStill() {
        Random random = new Random(5);
        for (int i = 0; i < 3000; i++) {
            DieThrow way = thrown(random.nextDouble() * 40 - 10, random.nextDouble() * 30 - 8,
                    random.nextGaussian() * 60, random.nextGaussian() * 60);
            DieThrow.Moment end = way.end();
            assertTrue(end.x() >= MARGIN && end.x() <= SIZE - MARGIN && end.y() >= MARGIN && end.y() <= SIZE - MARGIN,
                    "ended at " + end);
            assertEquals(0, end.height());
            assertTrue(way.seconds() <= DieThrow.MOST_SECONDS + 0.01, "took " + way.seconds());
        }
    }

    @Test
    void twoDiceNeverLieOnEachOther() {
        Random random = new Random(8);
        for (int i = 0; i < 2000; i++) {
            double x = random.nextDouble() * SIZE;
            double y = random.nextDouble() * SIZE;
            double vx = random.nextGaussian() * 40;
            double vy = random.nextGaussian() * 40;
            DieThrow first = thrown(x, y, vx, vy);
            DieThrow second = DieThrow.beside(first, x + 1.8, y, vx, vy, SIZE, MARGIN);
            double apart = Math.hypot(first.end().x() - second.end().x(), first.end().y() - second.end().y());
            assertTrue(apart >= 2 * MARGIN, "only " + apart + " apart, thrown from " + x + ", " + y + " with " + vx + ", " + vy);
        }
    }

    @Test
    void itFliesTheWayItWasThrown() {
        assertTrue(thrown(8, 8, 12, 0).end().x() > 9);
        assertTrue(thrown(8, 8, -12, 0).end().x() < 7);
        assertTrue(thrown(8, 8, 0, -12).end().y() < 7);
        assertTrue(thrown(8, 8, 0, 12).end().y() > 9);
    }

    @Test
    void aHarderThrowRollsLonger() {
        assertTrue(thrown(2, 8, 30, 0).seconds() > thrown(2, 8, 4, 0).seconds() + 0.2);
    }

    @Test
    void itNeverJumpsFromOnePlaceToAnother() {
        DieThrow way = thrown(20, 9, -80, 35);
        for (double t = 0.01; t < way.seconds(); t += 0.01) {
            DieThrow.Moment a = way.at(t - 0.01);
            DieThrow.Moment b = way.at(t);
            assertTrue(Math.hypot(b.x() - a.x(), b.y() - a.y()) < 1.2, "at " + t);
            assertTrue(b.height() >= 0);
        }
    }

    @Test
    void everyBounceIsHeardAndTheFirstIsTheHardest() {
        DieThrow way = thrown(16, 9, -20, 0);
        assertTrue(way.knocks().size() >= 2);
        double first = way.knocks().get(0).force();
        way.knocks().forEach(k -> {
            assertTrue(k.force() <= first + 1e-9);
            assertTrue(k.seconds() <= way.seconds());
        });
    }
}
