package View.ui;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * A picture of a part of the screen that does not move, drawn once and then
 * only copied. In Low quality the room and the demo board on Home stand
 * still, so they are painted this way and a repaint costs almost nothing.
 */
public final class StillFrame {
    private BufferedImage picture;
    private int width;
    private int height;
    private double sharp;

    /** Paints with {@code painter} the first time (or when the size changed), then copies the picture. */
    public void paint(Graphics g0, int w, int h, Consumer<Graphics2D> painter) {
        if (w <= 0 || h <= 0) {
            return;
        }
        double scale = Math.max(1, Math.min(3, ((Graphics2D) g0).getTransform().getScaleX()));
        if (picture == null || w != width || h != height || scale != sharp) {
            picture = new BufferedImage((int) Math.ceil(w * scale), (int) Math.ceil(h * scale),
                    BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D gi = picture.createGraphics();
            gi.scale(scale, scale);
            painter.accept(gi);
            gi.dispose();
            width = w;
            height = h;
            sharp = scale;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.drawImage(picture, AffineTransform.getScaleInstance(1 / scale, 1 / scale), null);
        g.dispose();
    }

    /** Forgets the picture, so the next paint draws it again. */
    public void clear() {
        picture = null;
    }
}
