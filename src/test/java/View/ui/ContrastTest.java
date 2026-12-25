package View.ui;

import org.junit.jupiter.api.Test;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every text color can be read on the dark backgrounds: at least 4.5 to 1, level AA of WCAG. */
class ContrastTest {
    private static double part(int value) {
        double v = value / 255.0;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    private static double light(Color c) {
        return 0.2126 * part(c.getRed()) + 0.7152 * part(c.getGreen()) + 0.0722 * part(c.getBlue());
    }

    private static double contrast(Color a, Color b) {
        double high = Math.max(light(a), light(b));
        double low = Math.min(light(a), light(b));
        return (high + 0.05) / (low + 0.05);
    }

    @Test
    void textCanBeReadOnEveryBackground() {
        Color[] texts = {Theme.CHALK, Theme.CHALK_DIM, Theme.CHALK_FAINT, Theme.DANGER, Theme.SUCCESS, Theme.GOLD};
        for (Color text : texts) {
            for (Color background : new Color[]{Theme.INK, Theme.INK_2, Theme.INK_3}) {
                assertTrue(contrast(text, background) >= 4.5, text + " on " + background + ": " + contrast(text, background));
            }
        }
        assertTrue(contrast(Theme.TILE_INK, Theme.TILE) >= 4.5);
    }
}
