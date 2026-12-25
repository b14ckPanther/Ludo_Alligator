package View.game;

import Model.PlayerColor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/**
 * A sign for every color, so the pieces can be told apart without seeing the
 * colors: red a diamond, green a ring, yellow a triangle, blue a square.
 */
final class PieceMark {
    private static final Color PLATE = new Color(0xEBD3A0);
    private static final Color SIGN = new Color(0x1E120B);

    private PieceMark() { }

    /** The sign alone, with its middle at (cx, cy). */
    static Shape sign(PlayerColor color, double cx, double cy, double r) {
        return switch (color) {
            case RED -> lines(cx, cy - r, cx + r, cy, cx, cy + r, cx - r, cy);
            case GREEN -> ring(cx, cy, r);
            case YELLOW -> lines(cx, cy - r, cx + r * 0.95, cy + r * 0.7, cx - r * 0.95, cy + r * 0.7);
            case BLUE -> new Rectangle2D.Double(cx - r * 0.74, cy - r * 0.74, r * 1.48, r * 1.48);
        };
    }

    /** The sign in the dark on a small light plate. */
    static void paint(Graphics2D g0, PlayerColor color, double cx, double cy, double r) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Shape plate = new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
        g.setColor(PLATE);
        g.fill(plate);
        g.setColor(SIGN);
        g.setStroke(new BasicStroke((float) (r * 0.14)));
        g.draw(plate);
        g.fill(sign(color, cx, cy, r * 0.66));
        g.dispose();
    }

    private static Shape ring(double cx, double cy, double r) {
        Area ring = new Area(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        ring.subtract(new Area(new Ellipse2D.Double(cx - r * 0.52, cy - r * 0.52, r * 1.04, r * 1.04)));
        return ring;
    }

    private static Shape lines(double... xy) {
        Path2D path = new Path2D.Double();
        path.moveTo(xy[0], xy[1]);
        for (int i = 2; i < xy.length; i += 2) {
            path.lineTo(xy[i], xy[i + 1]);
        }
        path.closePath();
        return path;
    }
}
