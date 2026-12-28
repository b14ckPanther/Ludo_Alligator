package View.game;

import org.junit.jupiter.api.Test;

import java.awt.Graphics2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 3, 2, 1 at the end of a turn in Blitz. */
class CountdownTest {
    private final Countdown countdown = new Countdown((w, h) -> new Rectangle2D.Double(200, 0, 600, 200));

    @Test
    void onlyTheLastThreeSecondsAreShown() {
        for (int seconds : new int[]{10, 4, 0, -1}) {
            countdown.show(seconds);
            assertFalse(countdown.isVisible(), seconds + " seconds");
        }
        for (int seconds = 3; seconds > 0; seconds--) {
            countdown.show(seconds);
            assertTrue(countdown.isVisible());
            assertEquals(seconds, countdown.number());
        }
        countdown.show(10); // the next player
        assertFalse(countdown.isVisible());
    }

    @Test
    void theBoardStaysFreeAndTheMouseGoesThrough() {
        countdown.setSize(1000, 700);
        countdown.show(3);
        assertFalse(countdown.contains(500, 100));
        BufferedImage picture = new BufferedImage(1000, 700, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = picture.createGraphics();
        countdown.paint(g);
        g.dispose();
        assertNotEquals(0, picture.getRGB(2, 350), "the red edge");
        int onTheWall = 0;
        for (int y = 0; y < 700; y++) {
            for (int x = 60; x < 940; x++) {
                if (y > 60 && y < 200) {
                    onTheWall += picture.getRGB(x, y) != 0 ? 1 : 0;
                } else if (y > 330 && y < 640) {
                    assertEquals(0, picture.getRGB(x, y), "the board at " + x + ", " + y);
                }
            }
        }
        assertTrue(onTheWall > 2000);
    }
}
