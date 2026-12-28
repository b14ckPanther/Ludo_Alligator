package View.game;

import org.junit.jupiter.api.Test;

import java.awt.Rectangle;
import java.awt.geom.Point2D;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The die that leaves the window always stays where everybody can see it. */
class EscapePlaceTest {
    private static final Rectangle SCREEN = new Rectangle(0, 25, 1512, 900);

    private static Rectangle inTheMiddle(int w, int h) {
        return new Rectangle(SCREEN.x + (SCREEN.width - w) / 2, 141, w, h);
    }

    @Test
    void theDieNeedsRoomAtTheLeft() {
        assertTrue(EscapePlace.hasRoom(inTheMiddle(1120, 700), SCREEN));
        assertFalse(EscapePlace.hasRoom(inTheMiddle(1400, 700), SCREEN));
        assertFalse(EscapePlace.hasRoom(new Rectangle(20, 100, 880, 700), SCREEN));
    }

    @Test
    void theDieFallsNextToTheWindowAndStaysOnTheScreen() {
        for (int w : new int[] {880, 1000, 1120}) {
            Rectangle game = inTheMiddle(w, 700);
            EscapePlace place = EscapePlace.beside(game, SCREEN);
            for (double t = 0; t <= 1; t += 0.01) {
                Point2D.Double at = place.falling(t);
                assertTrue(SCREEN.contains(at.x - place.size() / 2, at.y - place.size() / 2, place.size(), place.size()),
                        w + " wide, at " + t + ": " + at);
            }
            assertTrue(game.getMinX() - place.falling(1).x > place.size() / 2);
            assertEquals(place.floor(), place.falling(1).y, 1e-6);
        }
    }

    @Test
    void withoutADesktopItStaysInsideTheGame() {
        for (int[] size : new int[][] {{1120, 700}, {1512, 982}, {2560, 1080}, {900, 1200}}) {
            Rectangle game = new Rectangle(0, 0, size[0], size[1]);
            EscapePlace place = EscapePlace.inside(game);
            assertTrue(game.contains(place.hole().getBounds()));
            for (double t = 0; t <= 1; t += 0.01) {
                Point2D.Double at = place.falling(t);
                assertTrue(game.contains(at.x - place.size() / 2, at.y - place.size() / 2, place.size(), place.size()));
            }
        }
    }

    @Test
    void eachBounceIsLowerAndEndsOnTheFloor() {
        double[] hits = EscapePlace.hits();
        double before = 1.01;
        for (int i = 0; i < hits.length; i++) {
            assertEquals(0, EscapePlace.height(hits[i]), 1e-9);
            double top = EscapePlace.height(i == 0 ? 0 : (hits[i - 1] + hits[i]) / 2);
            assertTrue(top < before);
            before = top;
        }
        assertEquals(1, hits[hits.length - 1], 1e-9);
    }

    @Test
    void theAlligatorReachesTheDie() {
        for (EscapePlace place : new EscapePlace[] {EscapePlace.inside(new Rectangle(1440, 900)),
            EscapePlace.beside(inTheMiddle(880, 650), SCREEN), EscapePlace.beside(inTheMiddle(1120, 700), SCREEN)}) {
            Point2D.Double mouth = place.mouth(place.reach());
            assertTrue(mouth.distance(place.falling(1)) < place.size());
        }
    }
}
