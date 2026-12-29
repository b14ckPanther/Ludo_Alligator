package View.ui;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.GraphicsDevice;
import java.awt.Transparency;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.VolatileImage;
import java.util.Arrays;
import java.util.List;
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
    /** The picture has the {@link OldLook}. */
    private boolean old;
    /** What was seen on the picture when it was drawn. */
    private Object seen;
    /** The same picture kept on the graphics card, for {@link #paintOnCard}. */
    private VolatileImage onCard;

    /**
     * Like {@link #paint}, but the graphics card draws the picture when there is one. For pictures as big
     * as the window: drawing them without the card can take longer than a click may wait (PER-2).
     */
    public void paintOnCard(Graphics g0, int w, int h, Consumer<Graphics2D> painter) {
        if (w <= 0 || h <= 0) {
            return;
        }
        Graphics2D g = (Graphics2D) g0;
        double scale = g.getTransform().getScaleX();
        GraphicsConfiguration screen = g.getDeviceConfiguration();
        // at 125% or 150% the card would have to stretch the picture a little, so it is not used there
        if (scale != Math.rint(scale) || screen.getDevice().getType() != GraphicsDevice.TYPE_RASTER_SCREEN
                || !drawnOnCard(g, screen, w, h, painter)) {
            forgetCard();
            paint(g0, w, h, painter);
        }
    }

    /** False when there is no graphics card, or it keeps losing the picture. */
    private boolean drawnOnCard(Graphics2D g, GraphicsConfiguration screen, int w, int h, Consumer<Graphics2D> painter) {
        for (int tries = 0; tries < 3; tries++) {
            boolean fresh = onCard == null || onCard.getWidth() != w || onCard.getHeight() != h;
            if (fresh) {
                forgetCard();
                onCard = screen.createCompatibleVolatileImage(w, h, Transparency.TRANSLUCENT);
            }
            int state = onCard.validate(screen);
            if (state == VolatileImage.IMAGE_INCOMPATIBLE) {
                forgetCard();
                continue;
            }
            if (!onCard.getCapabilities(screen).isAccelerated()) {
                return false;
            }
            if (fresh || state == VolatileImage.IMAGE_RESTORED) {
                Graphics2D gi = onCard.createGraphics();
                painter.accept(gi);
                gi.dispose();
            }
            g.drawImage(onCard, 0, 0, null);
            if (!onCard.contentsLost()) {
                return true;
            }
            forgetCard();
        }
        return false;
    }

    private void forgetCard() {
        if (onCard != null) {
            onCard.flush();
            onCard = null;
        }
    }

    /** Paints with {@code painter} the first time (or when the size changed), then copies the picture. */
    public void paint(Graphics g0, int w, int h, Consumer<Graphics2D> painter) {
        if (w <= 0 || h <= 0) {
            return;
        }
        double scale = Math.max(1, Math.min(3, ((Graphics2D) g0).getTransform().getScaleX()));
        if (picture == null || w != width || h != height || scale != sharp || old != OldLook.on()) {
            picture = new BufferedImage((int) Math.ceil(w * scale), (int) Math.ceil(h * scale),
                    BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D gi = picture.createGraphics();
            gi.scale(scale, scale);
            painter.accept(gi);
            gi.dispose();
            width = w;
            height = h;
            sharp = scale;
            old = OldLook.on();
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.drawImage(picture, AffineTransform.getScaleInstance(1 / scale, 1 / scale), null);
        g.dispose();
    }

    /**
     * Like {@link #paint}, for a part that changes now and then: it is drawn again when {@code now}, everything
     * that can be seen on it, is not equal to the last one.
     */
    public void paint(Graphics g0, int w, int h, Object now, Consumer<Graphics2D> painter) {
        List<Object> all = Arrays.asList(now, Settings.language(), Settings.textSize());
        if (!all.equals(seen)) {
            clear();
            seen = all;
        }
        paint(g0, w, h, painter);
    }

    /** Forgets the picture, so the next paint draws it again. */
    public void clear() {
        picture = null;
        forgetCard();
    }
}
