package View.ui;

import org.junit.jupiter.api.Test;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Things that are drawn once and then copied have to look like things that are drawn every time. */
class DrawnOnceTest {
    private static final Rectangle AREA = new Rectangle(10, 10, 40, 40);
    private final BufferedImage screen = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB);
    private final DrawnOnce ring = new DrawnOnce();
    private int drawn;

    private final Consumer<Graphics2D> painter = g -> {
        drawn++;
        g.setColor(Color.ORANGE);
        g.fill(new Ellipse2D.Double(10, 10, 40, 40));
    };

    private void paint(AffineTransform at, Object now, double strength) {
        Graphics2D g = Theme.quality(screen.createGraphics());
        g.setTransform(at);
        ring.paint(g, new AffineTransform(), now, AREA, strength, painter);
        g.dispose();
    }

    @Test
    void theSameShapeIsDrawnOnce() {
        paint(new AffineTransform(), "red", 1);
        paint(new AffineTransform(), "red", 0.5);
        paint(AffineTransform.getTranslateInstance(3, 2), "red", 1);
        assertEquals(1, drawn);
        paint(new AffineTransform(), "blue", 1);
        assertEquals(2, drawn);
    }

    @Test
    void theCopyLooksLikeTheShape() {
        paint(new AffineTransform(), "red", 0.6);
        BufferedImage wanted = new BufferedImage(200, 200, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = Theme.quality(wanted.createGraphics());
        g.setComposite(AlphaComposite.SrcOver.derive(0.6f));
        painter.accept(g);
        g.dispose();
        assertTrue(difference(wanted, screen) <= 2);
    }

    @Test
    void fromVeryNearTheShapeItselfIsDrawn() {
        paint(AffineTransform.getScaleInstance(2, 2), "red", 1);
        paint(AffineTransform.getScaleInstance(2, 2), "red", 1);
        assertEquals(2, drawn);
    }

    @Test
    void nothingIsDrawnWithoutStrength() {
        paint(new AffineTransform(), "red", 0);
        assertEquals(0, drawn);
    }

    /** The biggest difference of a color between two pictures, from 0 to 255. */
    static int difference(BufferedImage a, BufferedImage b) {
        int most = 0;
        for (int y = 0; y < a.getHeight(); y++) {
            for (int x = 0; x < a.getWidth(); x++) {
                for (int shift = 0; shift < 24; shift += 8) {
                    most = Math.max(most, Math.abs((a.getRGB(x, y) >> shift & 255) - (b.getRGB(x, y) >> shift & 255)));
                }
            }
        }
        return most;
    }
}
