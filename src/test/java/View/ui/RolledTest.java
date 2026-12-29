package View.ui;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A picture that waits in little memory comes back as it was. */
class RolledTest {
    private static BufferedImage ring(int type) {
        BufferedImage picture = new BufferedImage(300, 200, type);
        Graphics2D g = Theme.quality(picture.createGraphics());
        g.setColor(new Color(255, 180, 40, 200));
        g.draw(new Ellipse2D.Double(20.5, 10.2, 240, 170));
        g.dispose();
        return picture;
    }

    @Test
    void everyPixelComesBack() {
        for (int type : new int[]{BufferedImage.TYPE_INT_ARGB_PRE, BufferedImage.TYPE_INT_RGB}) {
            BufferedImage picture = ring(type);
            BufferedImage opened = new Rolled(picture).open();
            assertEquals(type, opened.getType());
            for (int y = 0; y < 200; y++) {
                for (int x = 0; x < 300; x++) {
                    assertEquals(picture.getRGB(x, y), opened.getRGB(x, y));
                }
            }
        }
    }

    @Test
    void linesOnAClearPictureTakeLittleMemory() {
        assertTrue(new Rolled(ring(BufferedImage.TYPE_INT_ARGB_PRE)).bytes() < 300 * 200 * 4 / 5);
    }

    @Test
    void aPictureOfOnePixelWorks() {
        BufferedImage dot = new BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB);
        dot.setRGB(0, 0, 0xFF123456);
        assertEquals(0xFF123456, new Rolled(dot).open().getRGB(0, 0));
    }
}
