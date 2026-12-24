package View.game;

import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** From squares to pixels and back, from above and at an angle. */
class ProjectionTest {
    private static final double[] CORNERS = {130, 220, 600, 220, 652, 914, 77, 914};

    private static void near(double x, double y, Point2D p) {
        assertEquals(x, p.getX(), 1e-6);
        assertEquals(y, p.getY(), 1e-6);
    }

    @Test
    void theCornersLandOnTheCornersOfThePicture() {
        Projection p = Projection.through(CORNERS, 17);
        near(130, 220, p.at(0, 0));
        near(600, 220, p.at(17, 0));
        near(652, 914, p.at(17, 17));
        near(77, 914, p.at(0, 17));
        assertFalse(p.isFlat());
    }

    @Test
    void aPixelFindsItsSquareAgain() {
        for (Projection p : new Projection[]{Projection.through(CORNERS, 19), Projection.flat(12, 30, 41)}) {
            for (double x = 0.5; x < 19; x += 3) {
                for (double y = 0.5; y < 19; y += 3) {
                    Point2D.Double pixel = p.at(x, y);
                    near(x, y, p.toBoard(pixel.x, pixel.y));
                }
            }
        }
    }

    @Test
    void squaresFurtherAwayAreSmaller() {
        Projection p = Projection.through(CORNERS, 15);
        assertTrue(p.cell(7.5, 1) < p.cell(7.5, 14));
        assertEquals(41, Projection.flat(0, 0, 41).cell(3, 9), 1e-9);
    }

    @Test
    void shapesLieOnTheBoard() {
        Rectangle2D square = new Rectangle2D.Double(0, 0, 1, 1);
        assertEquals(new Rectangle2D.Double(10, 20, 40, 40), Projection.flat(10, 20, 40).lay(square).getBounds2D());
        Rectangle2D whole = Projection.through(CORNERS, 15).lay(new Rectangle2D.Double(0, 0, 15, 15)).getBounds2D();
        assertEquals(77, whole.getMinX(), 1e-6);
        assertEquals(914, whole.getMaxY(), 1e-6);
    }
}
