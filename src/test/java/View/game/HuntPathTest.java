package View.game;

import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The way of the alligator round the board and onto it. */
class HuntPathTest {
    @Test
    void roundTheBoardItNeverStepsOnASquareOrJumps() {
        Point2D.Double before = HuntPath.round(-7);
        for (double s = -7; s < 5 * HuntPath.SIDE; s += 0.05) {
            Point2D.Double p = HuntPath.round(s);
            assertTrue(p.distance(before) < 0.06, "a jump at " + s);
            assertTrue(p.x < 0.01 || p.x > 14.99 || p.y < 0.01 || p.y > 14.99, "on the board at " + p);
            before = p;
        }
        Point2D.Double start = HuntPath.round(0);
        Point2D.Double again = HuntPath.round(4 * HuntPath.SIDE);
        assertEquals(0, start.distance(again), 1e-9);
    }

    @Test
    void anAttackStartsAtTheRestingPlaceAndEndsAtThePiece() {
        double[][] squares = {{6.5, 0.5}, {14.5, 8.5}, {8.5, 9.5}, {5.5, 6.5}};
        for (int side = 0; side < 12; side++) {
            Point2D.Double target = new Point2D.Double(squares[side % 4][0], squares[side % 4][1]);
            HuntPath way = new HuntPath(side, target);
            double rest = side * HuntPath.SIDE;
            assertEquals(0, way.at(rest + 1e-6).distance(HuntPath.round(rest)), 1e-3);
            assertEquals(0, way.at(rest + way.length()).distance(target), 1e-6);
            assertEquals(0, way.at(rest - 2).distance(HuntPath.round(rest - 2)), 1e-9);
        }
    }
}
