package View.ui;

import java.awt.AlphaComposite;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;

/**
 * A smooth shape that looks the same in every frame, or only gets weaker and stronger. The processor draws
 * it once, in the pixels of the screen, and then it is only copied. A big smooth line that was drawn again in every
 * frame was most of the work of the whole board.
 */
public final class DrawnOnce {
    /** From this zoom on the picture would look soft, so the shape itself is drawn. */
    private static final double CLOSE = 1.4;

    private BufferedImage picture;
    private Rectangle place;
    private Object seen;
    private AffineTransform madeFor;

    /**
     * Draws what {@code painter} draws, with this strength from 0 to 1.
     *
     * @param rest    how the screen lies when nothing moves. While {@code g} differs from it, because a camera moves or
     *                the board shakes, the same picture is moved along
     * @param now     everything the drawing depends on; when it is not equal to the last one, it is drawn again
     * @param area    where the painter draws
     * @param painter draws in the coordinates of {@code g}
     */
    public void paint(Graphics2D g, AffineTransform rest, Object now, Shape area, double strength, Consumer<Graphics2D> painter) {
        float seenBy = (float) Math.max(0, Math.min(1, strength));
        if (seenBy <= 0) {
            return;
        }
        Graphics2D c = (Graphics2D) g.create();
        Composite before = g.getComposite();
        float whole = before instanceof AlphaComposite a ? a.getAlpha() : 1;
        c.setComposite(AlphaComposite.SrcOver.derive(seenBy * whole));
        AffineTransform at = g.getTransform();
        if (at.getDeterminant() > rest.getDeterminant() * CLOSE * CLOSE) {
            painter.accept(c);
        } else {
            if (picture == null || !now.equals(seen) || !rest.equals(madeFor)) {
                make(g, rest, area, painter);
                seen = now;
            }
            if (at.equals(rest)) {
                c.setTransform(new AffineTransform());
            } else {
                c.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                c.transform(back(rest));
            }
            c.drawImage(picture, place.x, place.y, null);
        }
        c.dispose();
    }

    private static AffineTransform back(AffineTransform rest) {
        try {
            return rest.createInverse();
        } catch (java.awt.geom.NoninvertibleTransformException e) {
            return new AffineTransform(); // a window without a size: nothing is seen anyway
        }
    }

    private void make(Graphics2D g, AffineTransform rest, Shape area, Consumer<Graphics2D> painter) {
        madeFor = new AffineTransform(rest);
        place = rest.createTransformedShape(area).getBounds();
        place.grow(2, 2);
        picture = new BufferedImage(place.width, place.height, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D p = picture.createGraphics();
        p.setRenderingHints(g.getRenderingHints());
        p.translate(-place.x, -place.y);
        p.transform(rest);
        painter.accept(p);
        p.dispose();
    }
}
