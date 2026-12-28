package View.game;

import View.ui.Theme;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.RoundRectangle2D;

/** The flat dice of iteration 3: a cream die with dots, and a colored one with a number. */
final class OldDie {
    private static final Color BOOST = new Color(0x9B7BFF);

    private OldDie() { }

    /**
     * @param face  the side that is up, 0 when nobody rolled yet
     * @param angle how far it is turned while it rolls
     */
    static void paint(Graphics2D g0, int face, double cx, double cy, double s, double angle) {
        Graphics2D g = body(g0, cx, cy, s, angle, new Color(0xFFFDF8), new Color(0xE3D9C6));
        if (face == 0) {
            number(g, "?", s, Theme.INK_3);
        }
        double r = s * 0.085;
        double o = s * 0.25;
        // the nine places of the dots, row by row
        for (int i = 0; i < 9; i++) {
            if (!isDot(face, i)) {
                continue;
            }
            double x = (i % 3 - 1) * o;
            double y = (i / 3 - 1) * o;
            g.setColor(face == 6 && angle == 0 ? new Color(0xC2263A) : Theme.INK_3); // a six that lies is red
            g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        g.dispose();
    }

    private static boolean isDot(int face, int place) {
        return switch (place) {
            case 4 -> face % 2 == 1;
            case 0, 8 -> face >= 2;
            case 2, 6 -> face >= 4;
            case 3, 5 -> face == 6;
            default -> false;
        };
    }

    static void paintBoost(Graphics2D g0, int number, double cx, double cy, double s, double angle) {
        Graphics2D g = body(g0, cx, cy, s, -angle, Theme.mix(BOOST, Color.WHITE, 0.25f), Theme.mix(BOOST, Color.BLACK, 0.25f));
        number(g, number == 0 ? "?" : String.valueOf(number), s, Color.WHITE);
        g.dispose();
    }

    private static Graphics2D body(Graphics2D g0, double cx, double cy, double s, double angle, Color light, Color dark) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(cx, cy);
        g.rotate(angle);
        double r = s * 0.24;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new RoundRectangle2D.Double(-s / 2 + 3, -s / 2 + 7, s, s, r, r));
        g.setPaint(new GradientPaint((float) (-s / 2), (float) (-s / 2), light, (float) (s / 2), (float) (s / 2), dark));
        g.fill(new RoundRectangle2D.Double(-s / 2, -s / 2, s, s, r, r));
        g.setColor(new Color(255, 255, 255, 110));
        g.setStroke(new BasicStroke(1.5f));
        g.draw(new RoundRectangle2D.Double(-s / 2 + 2, -s / 2 + 2, s - 4, s - 4, r * 0.9, r * 0.9));
        return g;
    }

    private static void number(Graphics2D g, String text, double s, Color color) {
        g.setFont(Theme.display(900, (float) (s * 0.48)));
        FontMetrics fm = g.getFontMetrics();
        g.setColor(color);
        g.drawString(text, (float) (-fm.stringWidth(text) / 2.0), (float) ((fm.getAscent() - fm.getDescent()) / 2.0));
    }
}
