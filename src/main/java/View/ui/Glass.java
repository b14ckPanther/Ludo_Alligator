package View.ui;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The card used by the Options panel and the "Leave Ludo?" question: a plate
 * of walnut in a brass frame.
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
            g.fill(DamascusCard.plate(-i, i * 2.5, w + i * 2, h + i, DamascusCard.CUT));
        }
        DamascusCard.page(g, 0, 0, w, h);
        g.dispose();
    }
}
