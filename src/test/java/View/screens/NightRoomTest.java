package View.screens;

import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The blur that puts the room picture out of focus behind the admin cards. */
class NightRoomTest {

    private static BufferedImage picture(int w, int h, int leftColor, int rightColor) {
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                img.setRGB(x, y, x < w / 2 ? leftColor : rightColor);
            }
        }
        return img;
    }

    private static int red(BufferedImage img, int x, int y) {
        return (img.getRGB(x, y) >> 16) & 0xFF;
    }

    @Test
    void onePlainColorStaysTheSame() {
        BufferedImage out = NightRoom.blurred(picture(24, 12, 0x336699, 0x336699), 3);
        assertEquals(24, out.getWidth());
        assertEquals(12, out.getHeight());
        for (int y = 0; y < 12; y++) {
            for (int x = 0; x < 24; x++) {
                assertEquals(0x336699, out.getRGB(x, y) & 0xFFFFFF, "pixel " + x + "," + y);
            }
        }
    }

    @Test
    void aSharpEdgeBecomesSoft() {
        BufferedImage out = NightRoom.blurred(picture(40, 8, 0x000000, 0xFFFFFF), 2);
        int before = red(out, 19, 4);
        int after = red(out, 20, 4);
        assertTrue(before > 0 && before < 128, "the last black pixel got some light: " + before);
        assertTrue(after > 127 && after < 255, "the first white pixel got some dark: " + after);
        // from black to white the picture only gets lighter, step by step
        for (int x = 1; x < 40; x++) {
            assertTrue(red(out, x, 4) >= red(out, x - 1, 4), "column " + x);
        }
    }

    @Test
    void farFromTheEdgeNothingChanges() {
        BufferedImage out = NightRoom.blurred(picture(60, 8, 0x000000, 0xFFFFFF), 2);
        assertEquals(0, red(out, 0, 4));
        assertEquals(0, red(out, 10, 0));
        assertEquals(255, red(out, 59, 7));
        assertEquals(255, red(out, 50, 4));
    }
}
