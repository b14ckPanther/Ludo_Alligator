package View.game;

import Model.Difficulty;
import Model.PlayerColor;
import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The pieces in the finish: for 1 to 4 pieces of a color, on every board size
 * and for every color, they never stand on each other and stay inside their
 * triangle.
 */
class FinishLayoutTest {

    /** The triangle of a color, the same way the board draws it. */
    private static Point2D.Double[] triangle(PlayerColor color, int n) {
        double off = (n - 15) / 2.0;
        return new Point2D.Double[]{FinishLayout.turn(off + 6, off + 6, color.quadrant(), n),
            FinishLayout.turn(off + 6, off + 9, color.quadrant(), n), new Point2D.Double(n / 2.0, n / 2.0)};
    }

    /** How far p is inside the triangle: its distance to the nearest side (less than 0 when outside). */
    private static double inside(Point2D.Double p, Point2D.Double[] t) {
        double nearest = Double.MAX_VALUE;
        double area = (t[1].x - t[0].x) * (t[2].y - t[0].y) - (t[2].x - t[0].x) * (t[1].y - t[0].y);
        for (int i = 0; i < 3; i++) {
            Point2D.Double a = t[i];
            Point2D.Double b = t[(i + 1) % 3];
            double cross = (b.x - a.x) * (p.y - a.y) - (b.y - a.y) * (p.x - a.x);
            nearest = Math.min(nearest, Math.signum(area) * cross / a.distance(b));
        }
        return nearest;
    }

    @Test
    void piecesNeverStandOnEachOther() {
        for (Difficulty level : Difficulty.values()) {
            int n = level.gridSize();
            for (PlayerColor color : PlayerColor.values()) {
                for (int count = 1; count <= 4; count++) {
                    double diameter = FinishLayout.PIECE * FinishLayout.scale(count);
                    for (int i = 0; i < count; i++) {
                        for (int j = i + 1; j < count; j++) {
                            double apart = FinishLayout.spot(color, i, count, n).distance(FinishLayout.spot(color, j, count, n));
                            assertTrue(apart >= diameter, level + " " + color + " " + count + " pieces: " + i + " and " + j
                                    + " are " + apart + " apart, a piece is " + diameter + " wide");
                        }
                    }
                }
            }
        }
    }

    @Test
    void piecesStayInsideTheirTriangle() {
        for (Difficulty level : Difficulty.values()) {
            int n = level.gridSize();
            for (PlayerColor color : PlayerColor.values()) {
                Point2D.Double[] tri = triangle(color, n);
                for (int count = 1; count <= 4; count++) {
                    double radius = FinishLayout.PIECE * FinishLayout.scale(count) / 2;
                    for (int i = 0; i < count; i++) {
                        Point2D.Double at = FinishLayout.spot(color, i, count, n);
                        // the foot of the pawn is drawn a little lower than its point
                        Point2D.Double foot = new Point2D.Double(at.x, at.y + radius * 0.4);
                        for (Point2D.Double p : new Point2D.Double[]{at, foot}) {
                            double room = inside(p, tri);
                            assertTrue(room >= radius, level + " " + color + " " + count + " pieces: piece " + i
                                    + " is " + room + " from the side of its triangle, it needs " + radius);
                        }
                    }
                }
            }
        }
    }
}
