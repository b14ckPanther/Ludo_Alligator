package View.ui;


import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * Keeps a finished drawing as a picture. Cards with soft lights and round
 * corners are slow to draw again in every frame, so each one is drawn once
 * and only copied to the screen after that. It is drawn again when its size
 * or its key (what it shows) changes.
 */
public final class Skin {
    private BufferedImage image;
    private String key;
    private int width;
    private int height;
    private int pixels;

    /**
     * Copies the picture to g at (0, 0), making it first if needed.
     *
     * @param shows   says what is drawn; a new name means a new picture
     * @param painter draws the picture in a space of w by h
     */
    public void paint(Graphics2D g, int w, int h, String shows, Consumer<Graphics2D> painter) {
        String key = OldLook.on() ? "old/" + shows : shows;
        if (w <= 0 || h <= 0) {
            return;
        }
        // as many pixels as the screen has for one point: 2 on sharp screens
        AffineTransform at = g.getTransform();
        int need = (int) Math.max(1, Math.min(3, Math.ceil(Math.hypot(at.getScaleX(), at.getShearY()) - 0.01)));
        if (image == null || !key.equals(this.key) || w != width || h != height || need > pixels) {
            image = new BufferedImage(w * need, h * need, BufferedImage.TYPE_INT_ARGB);
            Graphics2D gi = Theme.quality(image.createGraphics());
            gi.scale(need, need);
            painter.accept(gi);
            gi.dispose();
            this.key = key;
            width = w;
            height = h;
            pixels = need;
        }
        g.drawImage(image, 0, 0, w, h, null);
    }

    /** Lets go of the picture; it is made again when it is needed. */
    void clear() {
        image = null;
    }
}
