package View.ui;

import java.awt.image.BufferedImage;
import java.util.Arrays;

/**
 * A picture that waits for its next use in little memory: of pixels in a row with the same color only one is kept,
 * and how many there are. Letters and lines on a clear background get about twenty times smaller, nothing is lost,
 * and opening one takes less than a thousandth of a second.
 */
public final class Rolled {
    private final int width;
    private final int height;
    private final int type;
    /** A color, how many pixels have it, the next color, and so on. */
    private final int[] rows;

    /** Keeps this picture, which has one int for a pixel. */
    public Rolled(BufferedImage picture) {
        width = picture.getWidth();
        height = picture.getHeight();
        type = picture.getType();
        int[] pixels = (int[]) picture.getRaster().getDataElements(0, 0, width, height, null);
        int[] out = new int[1024];
        int n = 0;
        int i = 0;
        while (i < pixels.length) {
            int end = i + 1;
            while (end < pixels.length && pixels[end] == pixels[i]) {
                end++;
            }
            if (n == out.length) {
                out = Arrays.copyOf(out, n * 2);
            }
            out[n++] = pixels[i];
            out[n++] = end - i;
            i = end;
        }
        rows = Arrays.copyOf(out, n);
    }

    /** The same picture again, pixel for pixel. */
    public BufferedImage open() {
        int[] pixels = new int[width * height];
        int at = 0;
        for (int i = 0; i < rows.length; i += 2) {
            Arrays.fill(pixels, at, at + rows[i + 1], rows[i]);
            at += rows[i + 1];
        }
        // not straight into the array of the picture: Java would never keep that picture on the graphics card
        BufferedImage picture = new BufferedImage(width, height, type);
        picture.getRaster().setDataElements(0, 0, width, height, pixels);
        return picture;
    }

    /** The memory it takes, in bytes. */
    public long bytes() {
        return 4L * rows.length;
    }
}
