package View.game;

import org.junit.jupiter.api.Test;

import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The 3D alligator of The Hunt. */
class AlligatorPainterTest {
    private static final double[][] FROM_ABOVE = {{40, 0, 0, 0}, {0, 40, -10, 0}, {0, 0, -0.01, 1}};

    private static AlligatorPainter draw(double under, double jaw) {
        AlligatorPainter painter = new AlligatorPainter(AlligatorModel.load());
        painter.draw(new AlligatorPainter.Pose(u -> new Point2D.Double(u, 0), 7, under, 0, 0, 0, jaw, 0, 0, 0),
                FROM_ABOVE, 1);
        return painter;
    }

    private static int painted(BufferedImage picture) {
        int count = 0;
        for (int y = 0; y < picture.getHeight(); y++) {
            for (int x = 0; x < picture.getWidth(); x++) {
                count += picture.getRGB(x, y) >>> 24 > 0 ? 1 : 0;
            }
        }
        return count;
    }

    @Test
    void theBodyAndItsShadowAreDrawn() {
        AlligatorPainter painter = draw(0, 0);
        assertTrue(painted(painter.picture()) > 5000, "the body is big enough to see");
        assertTrue(painted(painter.shadow()) > 300, "it throws a shadow");
        assertEquals((7 - AlligatorModel.LENGTH * AlligatorModel.SIZE) * 40, painter.left(), 12, "the tail is behind the nose");
    }

    @Test
    void underTheWaterNothingIsSeen() {
        assertEquals(0, painted(draw(1, 0).picture()));
        assertTrue(painted(draw(0.4, 0).picture()) < painted(draw(0, 0).picture()));
    }

    @Test
    void theCameraWithHeightsAgreesWithTheBoardOnTheGround() {
        Projection board = Projection.flat(20, 30, 40);
        double[][] m = board.withHeight(300);
        Point2D.Double p = board.at(3, 5);
        assertEquals(p.x, (m[0][0] * 3 + m[0][1] * 5 + m[0][3]) / (m[2][0] * 3 + m[2][1] * 5 + m[2][3]), 1e-6);
        assertEquals(p.y, (m[1][0] * 3 + m[1][1] * 5 + m[1][3]) / (m[2][0] * 3 + m[2][1] * 5 + m[2][3]), 1e-6);
    }
}
