package View.screens;

import Model.Scar;
import Model.Wounds;
import View.ui.Theme;
import View.ui.Words;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.List;

/**
 * The carved alligator over the gate after a hunt: the cuts of the players who wounded it are in the stone, one eye
 * opens and it says whom it remembers. All places are in the pixels of the gate picture.
 */
final class StoneEye {
    static final double X = 1520;
    static final double Y = 110.5;
    private static final double WIDE = 13;
    private static final double HIGH = 7;
    /** Where the cuts of every color begin on the back. */
    private static final double[][] CUTS = {{1432, 98}, {1392, 96}, {1352, 98}, {1312, 104}};
    private static final int STEPS = 12;
    private static final double TEXT_X = 1392;
    private static final double TEXT_Y = 290;

    private final List<Scar> scars;
    private final String words;

    StoneEye(List<Scar> scars) {
        this.scars = List.copyOf(scars);
        words = "I remember you, " + Wounds.deepest(scars).name();
    }

    String words() {
        return words;
    }

    /**
     * @param awake how far it woke up, for the words and the light in the cuts, 0 to 1
     * @param open  how far the eye is open now, 0 to 1
     * @param look  where the pupil is, -1 left to 1 right
     */
    void paint(Graphics2D g0, double awake, double open, double look) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        for (Scar scar : scars) {
            double[] at = CUTS[scar.color().ordinal()];
            for (int i = 0; i < cuts(scar.hits()); i++) {
                cut(g, at[0] + i * 10, at[1] + i * 2, Theme.player(scar.color()), awake);
            }
        }
        if (open > 0.02) {
            eye(g, open, look);
        }
        if (awake > 0) {
            g.setFont(Theme.display(900, 19f));
            FontMetrics fm = g.getFontMetrics();
            float x = (float) (TEXT_X - Words.width(fm, words) / 2.0);
            g.setColor(new Color(0, 0, 0, (int) (200 * awake)));
            Words.draw(g, words, x + 1.5f, (float) TEXT_Y + 1.5f);
            g.setColor(Theme.alpha(new Color(0xFFC25A), (float) awake));
            Words.draw(g, words, x, (float) TEXT_Y);
        }
        g.dispose();
    }

    /** One to three cuts next to each other. */
    static int cuts(int hits) {
        return hits < 3 ? 1 : hits < 6 ? 2 : 3;
    }

    /** A groove in the stone: thin at both ends, dark, one lit edge, and a little glow of the player's color inside. */
    private static void cut(Graphics2D g, double x, double y, Color color, double awake) {
        g.setColor(new Color(214, 160, 100, 90));
        g.fill(groove(x + 1.3, y + 0.6, 3.4));
        g.setColor(new Color(6, 3, 1, 235));
        g.fill(groove(x, y, 3.2));
        g.setColor(Theme.alpha(Theme.mix(color, new Color(0xFF7A2A), 0.30f), (float) (0.25 + 0.5 * awake)));
        g.fill(groove(x - 0.2, y, 1.1));
    }

    /** A bent, uneven line that is {@code wide} at its middle and goes out at its ends. */
    private static Path2D groove(double x, double y, double wide) {
        Path2D shape = new Path2D.Double();
        shape.moveTo(x, y);
        for (int side = 1; side >= -1; side -= 2) {
            for (int i = 1; i < STEPS; i++) {
                double t = (side > 0 ? i : STEPS - i) / (double) STEPS;
                double off = side * wide * Math.sin(Math.PI * t) * (0.8 + 0.2 * Math.sin(i * 2.4 + side));
                shape.lineTo(middleX(x, t) + off, y + 48 * t + off * 0.35);
            }
            shape.lineTo(side > 0 ? middleX(x, 1) : x, side > 0 ? y + 48 : y);
        }
        shape.closePath();
        return shape;
    }

    private static double middleX(double x, double t) {
        return x - 18 * t + 3.5 * Math.sin(Math.PI * t) + 0.8 * Math.sin(t * 17);
    }

    private static void eye(Graphics2D g0, double open, double look) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(X, Y);
        g.rotate(-0.06);
        double h = HIGH * open;
        Path2D lids = new Path2D.Double();
        lids.moveTo(-WIDE, 1);
        lids.quadTo(-WIDE * 0.2, -h * 2, WIDE, 0);
        lids.quadTo(-WIDE * 0.1, h * 1.7, -WIDE, 1);
        g.setColor(new Color(0xFFB02A));
        g.fill(lids);
        g.clip(lids);
        g.setColor(new Color(255, 236, 150, 170));
        g.fillOval(-6 + (int) (look * 4), -5, 12, 10);
        g.setColor(new Color(0x120702));
        double p = look * 4.5;
        Path2D pupil = new Path2D.Double();
        pupil.moveTo(p, -HIGH);
        pupil.quadTo(p + 3.4, 0, p, HIGH);
        pupil.quadTo(p - 3.4, 0, p, -HIGH);
        g.fill(pupil);
        g.dispose();
    }
}
