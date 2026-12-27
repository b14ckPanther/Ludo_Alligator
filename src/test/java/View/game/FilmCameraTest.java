package View.game;

import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The film camera: a board part of 1000 in a window of 1400 x 900. */
class FilmCameraTest {
    private final FilmCamera camera = new FilmCamera();
    private final Point2D.Double corner = new Point2D.Double(20, 30);

    private void pass(double seconds) {
        for (int i = 0; i < seconds * 60; i++) {
            camera.update(1 / 60.0);
        }
    }

    private AffineTransform moved() {
        Graphics2D g = new BufferedImage(4, 4, BufferedImage.TYPE_INT_RGB).createGraphics();
        camera.apply(g, 0, 0, 1000, 1400, 900);
        AffineTransform t = g.getTransform();
        g.dispose();
        return t;
    }

    /** Every corner of the part that is seen lies on the picture. */
    private void seesOnlyThePicture(double width) throws Exception {
        AffineTransform back = moved().createInverse();
        for (double[] c : new double[][]{{0, 0}, {width, 0}, {width, 900}, {0, 900}}) {
            Point2D p = back.transform(new Point2D.Double(c[0], c[1]), null);
            assertTrue(p.getX() > -0.5 && p.getX() < width + 0.5 && p.getY() > -0.5 && p.getY() < 900.5, "sees " + p);
        }
    }

    @Test
    void atRestItChangesNothing() {
        assertTrue(camera.atRest());
        assertEquals(new AffineTransform(), moved());
        camera.follow(() -> corner);
        // the first moment is the old picture too, so nothing jumps
        AffineTransform first = moved();
        assertEquals(1, first.getScaleX(), 1e-9);
        assertEquals(0, first.getTranslateX(), 1e-6);
        assertEquals(0, first.getTranslateY(), 1e-6);
    }

    @Test
    void itFollowsButNeverLooksOverTheEdge() throws Exception {
        camera.follow(() -> corner);
        for (int i = 0; i < 60; i++) {
            camera.update(1 / 60.0);
            seesOnlyThePicture(1000);
        }
        assertEquals(FilmCamera.FOLLOW, camera.zoom(), 0.02);
        assertEquals(0, camera.wide(), "the side panel stays");
        assertFalse(camera.isClose());
    }

    @Test
    void aClosePictureTakesTheWholeWindow() throws Exception {
        camera.follow(() -> corner);
        pass(0.4);
        camera.close(() -> new Point2D.Double(980, 890), -0.06);
        assertTrue(camera.isClose());
        pass(1.5);
        assertEquals(FilmCamera.CLOSE, camera.zoom(), 0.02);
        assertEquals(1, camera.wide(), 0.01);
        seesOnlyThePicture(1400);
    }

    @Test
    void whoWaitsGoesOnWhenItIsBack() {
        List<String> said = new ArrayList<>();
        camera.whenStill(() -> said.add("now"));
        assertEquals(List.of("now"), said);
        camera.close(() -> corner, 0.06);
        pass(1);
        camera.back();
        camera.whenStill(() -> said.add("back"));
        pass(0.1);
        assertEquals(1, said.size());
        pass(1);
        assertEquals(List.of("now", "back"), said);
        assertTrue(camera.atRest());
        assertEquals(new AffineTransform(), moved());
    }

    @Test
    void aLateFrameDoesNotThrowItOut() {
        camera.close(() -> corner, 0.06);
        camera.update(0.1);
        camera.update(0.1);
        assertTrue(camera.zoom() > 1.1 && camera.zoom() <= FilmCamera.CLOSE);
    }

    @Test
    void leavingForgetsWhoWaits() {
        List<String> said = new ArrayList<>();
        camera.close(() -> corner, 0.06);
        camera.whenStill(() -> said.add("late"));
        camera.rest();
        assertTrue(camera.atRest());
        pass(1);
        assertTrue(said.isEmpty());
    }
}
