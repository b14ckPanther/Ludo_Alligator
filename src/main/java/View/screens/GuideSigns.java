package View.screens;

import View.ui.Anim;
import View.ui.Theme;
import View.ui.Words;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

/** The small things drawn over a scene of the guide: plates with words, the mouse pointer and sparks. */
final class GuideSigns {
    private GuideSigns() { }

    /** The dark see-through plate behind small displays, as on the Home screen. */
    static void plate(Graphics2D g, double x, double y, double w, double h, double round) {
        RoundRectangle2D.Double shape = new RoundRectangle2D.Double(x, y, w, h, round, round);
        g.setColor(new Color(27, 13, 6, 205));
        g.fill(shape);
        g.setColor(Theme.LINE_STRONG);
        g.setStroke(new BasicStroke(1f));
        g.draw(shape);
    }

    /**
     * A small display with a colored dot and a few words in capitals, with
     * its middle at (cx, cy). It slides up a little while it comes in.
     */
    static void chip(Graphics2D g0, double cx, double cy, String text, Color dot, double shown) {
        chip(g0, cx, cy, text, dot, shown, false);
    }

    /** The same display; with fromLeft it starts at x and is not centered on it. */
    static void chip(Graphics2D g0, double cx, double cy, String text, Color dot, double shown, boolean fromLeft) {
        if (shown <= 0.01) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(shown)));
        Font caps = Theme.drawn(700, 12f);
        FontMetrics fm = g.getFontMetrics(caps);
        double w = Words.width(fm, text) + 42;
        double h = 30;
        double x = fromLeft ? cx : cx - w / 2;
        double y = cy - h / 2 + (1 - Math.min(1, shown)) * 8;
        plate(g, x, y, w, h, h);
        g.setColor(Theme.alpha(dot, 0.35f));
        g.fill(new Ellipse2D.Double(x + 9, y + h / 2 - 8, 16, 16));
        g.setColor(dot);
        g.fill(new Ellipse2D.Double(x + 12, y + h / 2 - 5, 10, 10));
        g.setFont(caps);
        g.setColor(Theme.CHALK);
        Words.draw(g, text, (float) (x + 30), (float) (y + h / 2 + fm.getAscent() / 2.0 - 1.5));
        g.dispose();
    }

    /** Text with its middle at cx and its baseline at y. */
    static void centered(Graphics2D g, String text, double cx, double y) {
        Words.draw(g, text, (float) (cx - Words.width(g.getFontMetrics(), text) / 2.0), (float) y);
    }

    /** The mouse pointer; pressed is 0 to 1 while the button is down. */
    static void pointer(Graphics2D g0, double x, double y, double pressed, double alpha) {
        if (alpha <= 0.01) {
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(alpha)));
        if (pressed > 0) {
            double r = 8 + 14 * pressed;
            g.setColor(Theme.alpha(Color.WHITE, (float) (0.5 * (1 - pressed))));
            g.setStroke(new BasicStroke(2f));
            g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
        g.translate(x, y);
        double k = 1 - 0.12 * Math.sin(Math.PI * Anim.clamp01(pressed));
        g.scale(1.25 * k, 1.25 * k);
        Path2D.Double arrow = new Path2D.Double();
        arrow.moveTo(0, 0);
        arrow.lineTo(0, 17);
        arrow.lineTo(4.6, 13);
        arrow.lineTo(7.6, 19.6);
        arrow.lineTo(10.4, 18.3);
        arrow.lineTo(7.5, 11.9);
        arrow.lineTo(13, 11.6);
        arrow.closePath();
        g.setColor(new Color(0, 0, 0, 70));
        g.translate(1.2, 2);
        g.fill(arrow);
        g.translate(-1.2, -2);
        g.setColor(Color.WHITE);
        g.fill(arrow);
        g.setColor(Theme.INK);
        g.setStroke(new BasicStroke(1.3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(arrow);
        g.dispose();
    }

    /** A few sparks that fly out from (x, y); u is 0 at the start and 1 at the end. */
    static void burst(Graphics2D g, double x, double y, double reach, Color color, double u) {
        if (u <= 0 || u >= 1) {
            return;
        }
        double out = Anim.Ease.OUT_CUBIC.apply(u);
        g.setColor(Theme.alpha(color, (float) (0.8 * (1 - u))));
        g.setStroke(new BasicStroke((float) (3 * (1 - u) + 1), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Ellipse2D.Double(x - reach * out, y - reach * out * 0.6, reach * out * 2, reach * out * 1.2));
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2 / 10 + 0.3;
            double r1 = reach * (0.35 + 0.75 * out);
            double r2 = reach * (0.5 + 1.0 * out);
            g.setColor(Theme.alpha(i % 2 == 0 ? color : Color.WHITE, (float) (1 - u)));
            g.draw(new Line2D.Double(x + Math.cos(a) * r1, y + Math.sin(a) * r1 * 0.7 - out * reach * 0.2,
                    x + Math.cos(a) * r2, y + Math.sin(a) * r2 * 0.7 - out * reach * 0.2));
        }
    }
}
