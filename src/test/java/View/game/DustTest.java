package View.game;

import org.junit.jupiter.api.Test;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The dust between the two looks of a game. */
class DustTest {
    private static final int W = 480;
    private static final int H = 300;
    private final BufferedImage red = plain(new Color(160, 20, 30));
    private final BufferedImage blue = plain(new Color(20, 40, 170));

    private static BufferedImage plain(Color color) {
        BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setColor(color);
        g.fillRect(0, 0, W, H);
        g.dispose();
        return out;
    }

    private static int[] at(Dust dust, double t) {
        BufferedImage out = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        dust.paint(g, t, W, H);
        g.dispose();
        return out.getRGB(0, 0, W, H, null, 0, W);
    }

    private static double blueIn(int[] picture, int fromX, int toX) {
        int count = 0;
        for (int y = 0; y < H; y++) {
            for (int x = fromX; x < toX; x++) {
                int p = picture[y * W + x];
                if ((p & 255) > (p >> 16 & 255)) {
                    count++;
                }
            }
        }
        return count / (double) (H * (toX - fromX));
    }

    @Test
    void itBeginsWithOnePictureAndEndsWithTheOther() {
        Dust dust = new Dust(red, blue, W, H);
        assertEquals(0, blueIn(at(dust, 0), 0, W));
        assertArrayEquals(blue.getRGB(0, 0, W, H, null, 0, W), at(dust, Dust.SECONDS), "nothing of the dust stays");
    }

    @Test
    void itWipesFromTheLeftToTheRight() {
        int[] half = at(new Dust(red, blue, W, H), 0.52);
        assertTrue(blueIn(half, 0, W / 5) > 0.5, "the left is over");
        assertEquals(0, blueIn(half, W * 9 / 10, W), "the right did not begin");
    }

    @Test
    void theEdgeOnlyGoesForward() {
        double before = -1;
        for (double t = 0; t <= Dust.SECONDS; t += 0.05) {
            assertTrue(Dust.front(t) >= before);
            before = Dust.front(t);
        }
        assertTrue(before > 1);
    }

    @Test
    void everyMomentIsTheSameInBothDirections() {
        Dust dust = new Dust(red, blue, W, H);
        int[] there = at(dust, 0.6);
        at(dust, 1.2);
        at(dust, 0.2);
        assertArrayEquals(there, at(dust, 0.6));
    }

    @Test
    void theWindowMayBeAnySize() {
        for (int[] size : new int[][]{{1, 1}, {33, 7}, {2600, 1500}}) {
            BufferedImage out = new BufferedImage(size[0], size[1], BufferedImage.TYPE_INT_RGB);
            Graphics2D g = out.createGraphics();
            Dust dust = new Dust(red, blue, size[0], size[1]);
            dust.paint(g, 0.7, size[0], size[1]);
            dust.paint(g, Dust.SECONDS, size[0], size[1]);
            g.dispose();
            assertEquals(blue.getRGB(0, 0), out.getRGB(size[0] / 2, size[1] / 2));
        }
    }
}
