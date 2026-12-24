package View.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The glass card used by the Options panel and the "Leave Ludo?" question:
 * a dark see-through fill, light from the top and an edge that catches it.
 * In Low quality it is a flat see-through fill with a thin line.
 */
public final class Glass {
    private Glass() { }

    /** Paints a card of w x h at (0, 0) with rounded corners of {@code arc}. */
    public static void paint(Graphics2D g0, int w, int h, int arc) {
        Graphics2D g = (Graphics2D) g0.create();
        RoundRectangle2D shape = new RoundRectangle2D.Double(0, 0, w, h, arc, arc);
        if (Quality.low()) {
            g.setColor(new Color(35, 18, 10, 238));
            g.fill(shape);
            g.setColor(Theme.LINE_STRONG);
            g.draw(new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, arc, arc));
            g.dispose();
            return;
        }
        // a soft shadow under the card
        for (int i = 1; i <= 4; i++) {
            g.setColor(new Color(0, 0, 0, 34 - i * 6));
            g.fill(new RoundRectangle2D.Double(-i, i * 2.5, w + i * 2, h + i, arc + i * 2, arc + i * 2));
        }
        g.setColor(new Color(33, 17, 8, 212));
        g.fill(shape);
        g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 30), 0, h * 0.7f, new Color(255, 255, 255, 4)));
        g.fill(shape);
        g.setStroke(new BasicStroke(1.2f));
        g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 120), 0, h, new Color(255, 255, 255, 26)));
        g.draw(new RoundRectangle2D.Double(0.6, 0.6, w - 1.2, h - 1.2, arc - 1, arc - 1));
        g.dispose();
    }
}
