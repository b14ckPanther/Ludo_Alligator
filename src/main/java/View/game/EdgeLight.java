package View.game;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;

/**
 * A line that glows weaker and stronger but stays where it is. It is drawn once, in the pixels of the screen, and
 * then only copied: a big smooth line drawn again in every frame was the most work of the whole board.
 */
final class EdgeLight {
    private BufferedImage picture;
    private Rectangle place;
    private Rectangle2D shape;
    private AffineTransform madeFor;
    private Color color;
    private float width;

    /** Draws the line this strong, from 0 to 1. */
    void paint(Graphics2D g, Shape line, BasicStroke stroke, Color c, float strength) {
        AffineTransform now = g.getTransform();
        Rectangle2D bounds = line.getBounds2D();
        if (picture == null || !bounds.equals(shape) || !now.equals(madeFor) || !c.equals(color)
                || stroke.getLineWidth() != width) {
            shape = bounds;
            madeFor = now;
            color = c;
            width = stroke.getLineWidth();
            make(g, line, stroke);
        }
        Composite old = g.getComposite();
        g.setTransform(new AffineTransform());
        g.setComposite(AlphaComposite.SrcOver.derive(strength));
        g.drawImage(picture, place.x, place.y, null);
        g.setComposite(old);
        g.setTransform(now);
    }

    private void make(Graphics2D g, Shape line, BasicStroke stroke) {
        place = madeFor.createTransformedShape(stroke.createStrokedShape(line)).getBounds();
        place.grow(2, 2);
        picture = new BufferedImage(place.width, place.height, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D p = picture.createGraphics();
        for (RenderingHints.Key key : new RenderingHints.Key[]{RenderingHints.KEY_ANTIALIASING,
                RenderingHints.KEY_STROKE_CONTROL, RenderingHints.KEY_RENDERING}) {
            Object hint = g.getRenderingHint(key);
            if (hint != null) {
                p.setRenderingHint(key, hint);
            }
        }
        p.translate(-place.x, -place.y);
        p.transform(madeFor);
        p.setColor(color);
        p.setStroke(stroke);
        p.draw(line);
        p.dispose();
    }
}
