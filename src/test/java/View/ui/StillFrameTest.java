package View.ui;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;

class StillFrameTest {
    private final StillFrame still = new StillFrame();
    private int drawn;
    private final Consumer<Graphics2D> painter = g -> {
        drawn++;
        g.setColor(Color.ORANGE);
        g.fillRect(2, 2, 5, 5);
    };

    /** Paints on a picture in memory, as on a computer without a graphics card. */
    private BufferedImage paint(int size, double scale) {
        BufferedImage out = new BufferedImage(60, 60, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.scale(scale, scale);
        still.paintOnCard(g, size, size, painter);
        g.dispose();
        return out;
    }

    @Test
    void withoutAGraphicsCardThePictureIsDrawnOnceAndThenCopied() {
        BufferedImage first = paint(20, 1);
        BufferedImage second = paint(20, 1);
        assertEquals(1, drawn);
        for (BufferedImage image : new BufferedImage[]{first, second}) {
            assertEquals(Color.ORANGE.getRGB(), image.getRGB(4, 4));
            assertEquals(0, image.getRGB(12, 12));
        }
    }

    @Test
    void anotherSizeOrAnotherScreenScaleDrawsItAgain() {
        paint(20, 1);
        paint(24, 1);
        assertEquals(2, drawn);
        assertEquals(Color.ORANGE.getRGB(), paint(24, 1.5).getRGB(8, 8));
        assertEquals(3, drawn);
    }

    @Test
    void afterClearItIsDrawnAgain() {
        paint(20, 1);
        still.clear();
        paint(20, 1);
        assertEquals(2, drawn);
    }

    @Test
    void aPartWithoutASizeIsNotDrawn() {
        paint(0, 1);
        assertEquals(0, drawn);
    }
}
