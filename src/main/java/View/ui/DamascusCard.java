package View.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Shape;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.util.Random;

/**
 * The look of the cards over the Damascus board: a plate of dark walnut in a
 * brass frame, with a band of mother-of-pearl stars like on the old boxes of
 * the city.
 */
public final class DamascusCard {
    public static final Color BRASS = Theme.live(new Color(0xD9A441), new Color(0xD9A441), new Color(0x5C777B));
    private static final Color PEARL = new Color(0xE9DCC3);
    /** How much is cut from the corners of a page. */
    public static final double CUT = 26;
    /** Height of the band of stars. */
    public static final double BAND = 22;

    private DamascusCard() { }

    /** A plate with cut corners. */
    public static Shape plate(double x, double y, double w, double h, double cut) {
        if (OldLook.on()) {
            return OldLook.plate(x, y, w, h, cut);
        }
        Path2D.Double p = new Path2D.Double();
        p.moveTo(x + cut, y);
        p.lineTo(x + w - cut, y);
        p.lineTo(x + w, y + cut);
        p.lineTo(x + w, y + h - cut);
        p.lineTo(x + w - cut, y + h);
        p.lineTo(x + cut, y + h);
        p.lineTo(x, y + h - cut);
        p.lineTo(x, y + cut);
        p.closePath();
        return p;
    }

    /** A star with eight points round (cx, cy). */
    public static Shape star(double cx, double cy, double r) {
        if (OldLook.on()) {
            return OldLook.dot(cx, cy, r);
        }
        Path2D.Double p = new Path2D.Double();
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * i / 8;
            double d = i % 2 == 0 ? r : r * 0.66;
            if (i == 0) {
                p.moveTo(cx + Math.cos(a) * d, cy + Math.sin(a) * d);
            } else {
                p.lineTo(cx + Math.cos(a) * d, cy + Math.sin(a) * d);
            }
        }
        p.closePath();
        return p;
    }

    /** The whole card: shadow, wood, frame and the bands of stars at the top and the bottom. */
    public static void paint(Graphics2D g0, double x, double y, double w, double h, Color accent) {
        if (OldLook.on()) {
            OldLook.card(g0, x, y, w, h, accent);
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        for (int i = 6; i >= 1; i--) {
            g.setColor(new Color(0, 0, 0, 22));
            g.fill(plate(x - i * 2, y - i * 2 + 10, w + i * 4, h + i * 4, 24 + i));
        }
        Shape card = plate(x, y, w, h, 22);
        g.setPaint(new GradientPaint(0, (float) y, new Color(0x3A2213), 0, (float) (y + h), new Color(0x1C0F08)));
        g.fill(card);
        Graphics2D gw = (Graphics2D) g.create();
        gw.clip(card);
        // the grain of the wood
        Random r = new Random(11);
        for (double at = y; at < y + h; at += 2 + r.nextDouble() * 5) {
            gw.setColor(r.nextBoolean() ? new Color(255, 190, 120, 8) : new Color(0, 0, 0, 34));
            gw.setStroke(new BasicStroke((float) (0.6 + r.nextDouble() * 1.4)));
            double bend = r.nextDouble() * 6 - 3;
            gw.draw(new java.awt.geom.QuadCurve2D.Double(x, at, x + w * (0.3 + 0.4 * r.nextDouble()), at + bend, x + w, at));
        }
        // lantern light from above
        gw.setPaint(new RadialGradientPaint((float) (x + w / 2), (float) y, (float) (w * 0.7), new float[]{0f, 1f},
                new Color[]{Theme.alpha(accent, 0.24f), Theme.alpha(accent, 0f)}));
        gw.fill(card);
        band(gw, x + 10, y + 10, w - 20);
        band(gw, x + 10, y + h - 10 - BAND, w - 20);
        gw.dispose();

        g.setStroke(new BasicStroke(3f));
        g.setPaint(new LinearGradientPaint((float) x, (float) y, (float) (x + w), (float) (y + h), new float[]{0f, 0.3f, 0.55f, 1f},
                new Color[]{new Color(0xF6DA92), new Color(0xA96F22), new Color(0xEFC66C), new Color(0x8A5718)}));
        g.draw(plate(x + 1.5, y + 1.5, w - 3, h - 3, 21));
        g.setStroke(new BasicStroke(1f));
        g.setColor(Theme.alpha(BRASS, 0.55f));
        g.draw(plate(x + 7, y + 7, w - 14, h - 14, 18));
        g.dispose();
    }

    /**
     * A big plate for a whole page: walnut in a brass frame with a star in every
     * corner, and no bands, so the page can use all of it. What is behind it
     * shines through a little.
     */
    public static void page(Graphics2D g0, double x, double y, double w, double h) {
        if (OldLook.on()) {
            OldLook.card(g0, x, y, w, h, Theme.LINE_STRONG);
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        Shape card = plate(x + 1, y + 1, w - 2, h - 2, CUT);
        g.setPaint(new GradientPaint(0, (float) y, new Color(0x36, 0x1F, 0x11, 226), 0, (float) (y + h), new Color(0x17, 0x0C, 0x06, 238)));
        g.fill(card);
        Graphics2D gw = (Graphics2D) g.create();
        gw.clip(card);
        Random r = new Random(5);
        for (double at = y; at < y + h; at += 3 + r.nextDouble() * 6) {
            gw.setColor(r.nextBoolean() ? new Color(255, 190, 120, 7) : new Color(0, 0, 0, 30));
            gw.setStroke(new BasicStroke((float) (0.6 + r.nextDouble() * 1.4)));
            gw.draw(new java.awt.geom.QuadCurve2D.Double(x, at, x + w * (0.3 + 0.4 * r.nextDouble()),
                    at + r.nextDouble() * 6 - 3, x + w, at));
        }
        gw.setPaint(new RadialGradientPaint((float) (x + w / 2), (float) y, (float) (w * 0.6), new float[]{0f, 1f},
                new Color[]{new Color(255, 170, 80, 40), new Color(255, 170, 80, 0)}));
        gw.fill(card);
        gw.dispose();
        g.setStroke(new BasicStroke(2.6f));
        g.setPaint(new LinearGradientPaint((float) x, (float) y, (float) (x + w), (float) (y + h), new float[]{0f, 0.3f, 0.55f, 1f},
                new Color[]{new Color(0xF6DA92), new Color(0xA96F22), new Color(0xEFC66C), new Color(0x8A5718)}));
        g.draw(plate(x + 1.5, y + 1.5, w - 3, h - 3, CUT));
        g.setStroke(new BasicStroke(1f));
        g.setColor(Theme.alpha(BRASS, 0.42f));
        g.draw(plate(x + 7, y + 7, w - 14, h - 14, CUT - 2));
        g.setColor(BRASS);
        for (int i = 0; i < 4; i++) {
            g.fill(star(i % 2 == 0 ? x + 15 : x + w - 15, i < 2 ? y + 15 : y + h - 15, 5));
        }
        g.dispose();
    }

    /** A small plate for one line or one number on a page. */
    public static void tile(Graphics2D g0, double w, double h, Color accent, boolean light, boolean focus) {
        Graphics2D g = (Graphics2D) g0.create();
        Shape shape = plate(0.5, 0.5, w - 1, h - 1, 10);
        g.setColor(new Color(255, 214, 160, light ? 30 : 14));
        g.fill(shape);
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(accent, light ? 0.22f : 0.13f), (float) (w * 0.55), 0, Theme.alpha(accent, 0f)));
        g.fill(shape);
        g.setStroke(new BasicStroke(focus ? 1.8f : 1f));
        g.setColor(focus ? Theme.CHALK : Theme.alpha(BRASS, light ? 0.85f : 0.42f));
        g.draw(shape);
        g.dispose();
    }

    /** The plate behind a part of the side panel: dark walnut with a thin line of brass. */
    public static void quiet(Graphics2D g0, double w, double h) {
        Graphics2D g = (Graphics2D) g0.create();
        Shape shape = plate(1, 1, w - 2, h - 2, 12);
        g.setColor(OldLook.or(new Color(6, 23, 27, 150), new Color(27, 13, 6, 178)));
        g.fill(shape);
        g.setColor(Theme.alpha(BRASS, 0.55f));
        g.setStroke(new BasicStroke(1.2f));
        g.draw(shape);
        g.dispose();
    }

    /** One band: stars of pearl with small diamonds between them. */
    private static void band(Graphics2D g, double x, double y, double w) {
        double from = x + 16;
        double wide = w - 32;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new java.awt.geom.Rectangle2D.Double(from, y, wide, BAND));
        g.setColor(Theme.alpha(BRASS, 0.6f));
        g.setStroke(new BasicStroke(1f));
        g.draw(new Line2D.Double(from, y, from + wide, y));
        g.draw(new Line2D.Double(from, y + BAND, from + wide, y + BAND));
        int n = (int) Math.max(1, Math.round(wide / 30));
        double step = wide / n;
        double cy = y + BAND / 2;
        for (int i = 0; i < n; i++) {
            double cx = from + step * (i + 0.5);
            g.setColor(Theme.mix(PEARL, new Color(0xB9A78A), i % 3 / 3f));
            g.fill(star(cx, cy, 7.5));
            g.setColor(new Color(0x5A3216));
            g.fill(star(cx, cy, 3.2));
            if (i > 0) {
                g.setColor(Theme.alpha(PEARL, 0.75f));
                g.fill(plate(cx - step / 2 - 2.6, cy - 2.6, 5.2, 5.2, 2.6));
            }
        }
    }

    /** A round brass seal, for an icon or a letter. */
    public static void seal(Graphics2D g, double cx, double cy, double r, Color accent) {
        g.setPaint(new RadialGradientPaint((float) (cx - r * 0.3), (float) (cy - r * 0.4), (float) (r * 1.6), new float[]{0f, 1f},
                new Color[]{Theme.mix(accent, Color.BLACK, 0.45f), new Color(0x170C06)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(BRASS);
        g.setStroke(new BasicStroke((float) Math.max(1.4, r * 0.06)));
        g.draw(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }
}
