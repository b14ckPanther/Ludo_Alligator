package View.ui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Consumer;

/**
 * Icons drawn with Java2D shapes instead of image files, so they look sharp
 * at any size. Each icon is drawn in a size x size box at (x, y).
 */
public final class Icons {
    /** The icons; each one knows how it is drawn in a box of 24 x 24. */
    public enum Icon {
        PLAY(Icons::play),
        HISTORY(Icons::history),
        LOCK(g -> Icons.lock(g, true)),
        UNLOCK(g -> Icons.lock(g, false)),
        STAR(Icons::star),
        GIFT(Icons::gift),
        HASH(Icons::hash),
        ARROW(Icons::arrow),
        PAUSE(Icons::pause),
        SOUND(g -> Icons.sound(g, true)),
        SOUND_OFF(g -> Icons.sound(g, false)),
        MUSIC(g -> Icons.music(g, true)),
        MUSIC_OFF(g -> Icons.music(g, false)),
        CLOSE(Icons::close),
        CHECK(Icons::check),
        TRASH(Icons::trash),
        PLUS(Icons::plus),
        BOT(Icons::bot),
        USER(Icons::user),
        BACK(Icons::back),
        SEARCH(Icons::search),
        CROWN(Icons::crown),
        CLOCK(Icons::clock),
        QUESTION(Icons::question),
        EDIT(Icons::edit),
        LOGOUT(Icons::logout),
        KEY(Icons::key),
        FLAG(Icons::flag),
        SHIELD(Icons::shield),
        DICE(Icons::dice),
        GEAR(Icons::gear),
        ALLIGATOR(Icons::alligator),
        BLADES(Icons::blades),
        GUARD(Icons::guard),
        RUN(Icons::run),
        EYE(Icons::eye);

        private final Consumer<Graphics2D> painter;

        Icon(Consumer<Graphics2D> painter) {
            this.painter = painter;
        }
    }

    private Icons() { }

    public static void draw(Graphics2D g0, Icon icon, double x, double y, double size, Color color) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(x, y);
        // in a drawing that is turned round, only signs that point somewhere are turned with it
        if (Words.isTurned(g) && icon != Icon.BACK && icon != Icon.PLAY && icon != Icon.LOGOUT) {
            g.translate(size, 0);
            g.scale(-1, 1);
        }
        g.scale(size / 24.0, size / 24.0);
        g.setColor(color);
        g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        icon.painter.accept(g);
        g.dispose();
    }

    private static void play(Graphics2D g) {
        g.fill(poly(8, 5, 19, 12, 8, 19));
    }

    private static void history(Graphics2D g) {
        g.draw(new Arc2D.Double(3, 3, 18, 18, 110, 300, Arc2D.OPEN));
        g.draw(poly(3, 6, 4.2, 10.6, 8.6, 9.4));
        g.draw(new Line2D.Double(12, 7.5, 12, 12));
        g.draw(new Line2D.Double(12, 12, 15.5, 14));
    }

    private static void lock(Graphics2D g, boolean closed) {
        g.fill(new RoundRectangle2D.Double(4.5, 10.5, 15, 10.5, 3, 3));
        Path2D shackle = new Path2D.Double();
        shackle.moveTo(8, 10.5);
        shackle.lineTo(8, 7.5);
        shackle.curveTo(8, 2.5, 16, 2.5, 16, 7.5);
        if (closed) shackle.lineTo(16, 10.5);
        g.draw(shackle);
    }

    private static void star(Graphics2D g) {
        g.fill(star(12, 12.6, 10.5, 4.6));
    }

    private static void gift(Graphics2D g) {
        g.fill(new RoundRectangle2D.Double(3.5, 9, 17, 4.5, 1.5, 1.5));
        g.fill(new RoundRectangle2D.Double(5, 13, 14, 8, 1.5, 1.5));
        Color c = g.getColor();
        g.setColor(new Color(255, 255, 255, 210));
        g.fill(new java.awt.geom.Rectangle2D.Double(11, 9, 2, 12));
        g.setColor(c);
        g.draw(new Arc2D.Double(6.5, 4, 6, 6, 0, 230, Arc2D.OPEN));
        g.draw(new Arc2D.Double(11.5, 4, 6, 6, -50, 230, Arc2D.OPEN));
    }

    private static void hash(Graphics2D g) {
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(9.5, 4, 8, 20));
        g.draw(new Line2D.Double(16, 4, 14.5, 20));
        g.draw(new Line2D.Double(4.5, 9, 19.5, 9));
        g.draw(new Line2D.Double(4, 15.5, 19, 15.5));
    }

    private static void arrow(Graphics2D g) {
        g.setStroke(new BasicStroke(3f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(4, 12, 19, 12));
        g.draw(poly(13, 6, 19.5, 12, 13, 18));
    }

    private static void pause(Graphics2D g) {
        g.fill(new RoundRectangle2D.Double(6, 5, 4, 14, 2, 2));
        g.fill(new RoundRectangle2D.Double(14, 5, 4, 14, 2, 2));
    }

    private static void sound(Graphics2D g, boolean on) {
        g.fill(poly(4, 9, 8, 9, 13, 4.5, 13, 19.5, 8, 15, 4, 15));
        if (on) {
            g.draw(new Arc2D.Double(11, 8, 7, 8, -55, 110, Arc2D.OPEN));
            g.draw(new Arc2D.Double(11, 5, 10, 14, -55, 110, Arc2D.OPEN));
        } else {
            g.draw(new Line2D.Double(16, 9, 21, 15));
            g.draw(new Line2D.Double(21, 9, 16, 15));
        }
    }

    private static void music(Graphics2D g, boolean on) {
        g.fill(new Ellipse2D.Double(4, 15, 6, 5));
        g.fill(new Ellipse2D.Double(14, 13, 6, 5));
        g.draw(new Line2D.Double(9.5, 17, 9.5, 6));
        g.draw(new Line2D.Double(19.5, 15, 19.5, 4));
        g.draw(new Line2D.Double(9.5, 6, 19.5, 4));
        if (!on) {
            g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(new Line2D.Double(3, 3, 21, 21));
        }
    }

    private static void close(Graphics2D g) {
        g.draw(new Line2D.Double(6, 6, 18, 18));
        g.draw(new Line2D.Double(18, 6, 6, 18));
    }

    private static void check(Graphics2D g) {
        g.setStroke(new BasicStroke(2.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(poly(5, 12.5, 10, 17.5, 19, 7));
    }

    private static void trash(Graphics2D g) {
        g.draw(new Line2D.Double(4, 7, 20, 7));
        g.draw(poly(9, 7, 9.5, 4, 14.5, 4, 15, 7));
        g.draw(poly(6, 7, 7, 20, 17, 20, 18, 7));
        g.draw(new Line2D.Double(10, 11, 10, 16));
        g.draw(new Line2D.Double(14, 11, 14, 16));
    }

    private static void plus(Graphics2D g) {
        g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(12, 5, 12, 19));
        g.draw(new Line2D.Double(5, 12, 19, 12));
    }

    private static void bot(Graphics2D g) {
        g.draw(new RoundRectangle2D.Double(4.5, 8, 15, 11.5, 4, 4));
        g.draw(new Line2D.Double(12, 8, 12, 4.5));
        g.fill(new Ellipse2D.Double(10.5, 2.5, 3, 3));
        g.fill(new Ellipse2D.Double(8, 12, 2.6, 2.6));
        g.fill(new Ellipse2D.Double(13.4, 12, 2.6, 2.6));
        g.draw(new Line2D.Double(2.5, 12, 2.5, 15.5));
        g.draw(new Line2D.Double(21.5, 12, 21.5, 15.5));
    }

    private static void user(Graphics2D g) {
        g.fill(new Ellipse2D.Double(8, 3.5, 8, 8));
        Path2D body = new Path2D.Double();
        body.moveTo(4, 21);
        body.curveTo(4, 14, 20, 14, 20, 21);
        body.closePath();
        g.fill(body);
    }

    private static void back(Graphics2D g) {
        g.draw(new Line2D.Double(20, 12, 5, 12));
        g.draw(poly(11, 6, 5, 12, 11, 18));
    }

    private static void search(Graphics2D g) {
        g.draw(new Ellipse2D.Double(4, 4, 12, 12));
        g.draw(new Line2D.Double(14.5, 14.5, 20, 20));
    }

    /** Two crossed swords. */
    private static void blades(Graphics2D g) {
        g.draw(new Line2D.Double(4, 4, 17, 17));
        g.draw(new Line2D.Double(20, 4, 7, 17));
        g.draw(new Line2D.Double(13, 20, 20, 13));
        g.draw(new Line2D.Double(11, 20, 4, 13));
    }

    /** The outline of a shield. */
    private static void guard(Graphics2D g) {
        Path2D s = new Path2D.Double();
        s.moveTo(12, 2.5);
        s.lineTo(20, 5.5);
        s.curveTo(20, 13, 17, 18.5, 12, 21.5);
        s.curveTo(7, 18.5, 4, 13, 4, 5.5);
        s.closePath();
        g.draw(s);
        g.draw(new Line2D.Double(12, 8, 12, 15.5));
    }

    private static void run(Graphics2D g) {
        for (int i = 0; i < 3; i++) {
            Path2D p = new Path2D.Double();
            p.moveTo(3 + i * 6.5, 5);
            p.lineTo(9 + i * 6.5, 12);
            p.lineTo(3 + i * 6.5, 19);
            g.draw(p);
        }
    }

    private static void eye(Graphics2D g) {
        Path2D e = new Path2D.Double();
        e.moveTo(1.5, 12);
        e.quadTo(12, 1, 22.5, 12);
        e.quadTo(12, 23, 1.5, 12);
        g.draw(e);
        g.fill(new Ellipse2D.Double(8.3, 8.3, 7.4, 7.4));
    }

    /** Its head from the side, with an open mouth. */
    private static void alligator(Graphics2D g) {
        g.fill(poly(1, 9, 4, 7, 12, 7, 15, 4, 18, 5, 23, 9, 23, 19, 4, 19, 3, 17, 15, 14, 14, 11, 12.5, 13.5, 11, 11,
                9.5, 13.5, 8, 11, 6.5, 13.5, 5, 11, 2, 11));
    }

    private static void crown(Graphics2D g) {
        g.fill(poly(3, 8, 8, 12, 12, 5, 16, 12, 21, 8, 19, 18, 5, 18));
        g.fill(new RoundRectangle2D.Double(5, 19, 14, 2.4, 1, 1));
    }

    private static void clock(Graphics2D g) {
        g.draw(new Ellipse2D.Double(3.5, 3.5, 17, 17));
        g.draw(new Line2D.Double(12, 7.5, 12, 12));
        g.draw(new Line2D.Double(12, 12, 15, 14.5));
    }

    private static void question(Graphics2D g) {
        g.setStroke(new BasicStroke(2.8f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D q = new Path2D.Double();
        q.moveTo(7.5, 8.5);
        q.curveTo(7.5, 3, 16.5, 3, 16.5, 8.5);
        q.curveTo(16.5, 12, 12, 11.5, 12, 15);
        g.draw(q);
        g.fill(new Ellipse2D.Double(10.4, 18, 3.2, 3.2));
    }

    private static void edit(Graphics2D g) {
        g.draw(poly(4, 20, 5, 15, 16, 4, 20, 8, 9, 19));
        g.draw(new Line2D.Double(13.5, 6.5, 17.5, 10.5));
    }

    private static void logout(Graphics2D g) {
        g.draw(poly(10, 4, 4, 4, 4, 20, 10, 20));
        g.draw(new Line2D.Double(9, 12, 20, 12));
        g.draw(poly(16, 8, 20, 12, 16, 16));
    }

    private static void key(Graphics2D g) {
        g.draw(new Ellipse2D.Double(3, 9, 8, 8));
        g.draw(new Line2D.Double(11, 13, 21, 13));
        g.draw(new Line2D.Double(17.5, 13, 17.5, 16.5));
        g.draw(new Line2D.Double(20.5, 13, 20.5, 15.5));
    }

    private static void flag(Graphics2D g) {
        g.draw(new Line2D.Double(5, 21, 5, 3.5));
        g.fill(poly(5, 4, 19, 4, 15.5, 8.5, 19, 13, 5, 13));
    }

    private static void shield(Graphics2D g) {
        Path2D s = new Path2D.Double();
        s.moveTo(12, 2.5);
        s.lineTo(20, 5.5);
        s.curveTo(20, 13, 17, 18.5, 12, 21.5);
        s.curveTo(7, 18.5, 4, 13, 4, 5.5);
        s.closePath();
        g.fill(s);
    }

    private static void gear(Graphics2D g) {
        // a cog: a round body with eight teeth and a hole in the middle
        java.awt.geom.Area cog = new java.awt.geom.Area(new Ellipse2D.Double(5, 5, 14, 14));
        for (int i = 0; i < 8; i++) {
            java.awt.geom.AffineTransform turn = java.awt.geom.AffineTransform.getRotateInstance(
                    i * Math.PI / 4, 12, 12);
            cog.add(new java.awt.geom.Area(turn.createTransformedShape(
                    new RoundRectangle2D.Double(10, 1.8, 4, 5, 1.4, 1.4))));
        }
        cog.subtract(new java.awt.geom.Area(new Ellipse2D.Double(8.6, 8.6, 6.8, 6.8)));
        g.fill(cog);
    }

    private static void dice(Graphics2D g) {
        g.draw(new RoundRectangle2D.Double(3.5, 3.5, 17, 17, 5, 5));
        g.fill(new Ellipse2D.Double(6.6, 6.6, 3.2, 3.2));
        g.fill(new Ellipse2D.Double(10.4, 10.4, 3.2, 3.2));
        g.fill(new Ellipse2D.Double(14.2, 14.2, 3.2, 3.2));
    }

    public static GeneralPath poly(double... pts) {
        GeneralPath p = new GeneralPath();
        p.moveTo(pts[0], pts[1]);
        for (int i = 2; i < pts.length; i += 2) p.lineTo(pts[i], pts[i + 1]);
        if (pts.length > 4 && !(pts[0] == pts[pts.length - 2] && pts[1] == pts[pts.length - 1])) {
            // Polylines used for strokes stay open; filled shapes close implicitly.
        }
        return p;
    }

    /** Five-point star centered on (cx, cy). */
    public static GeneralPath star(double cx, double cy, double outer, double inner) {
        GeneralPath p = new GeneralPath();
        for (int i = 0; i < 10; i++) {
            double r = i % 2 == 0 ? outer : inner;
            double a = -Math.PI / 2 + i * Math.PI / 5;
            double px = cx + Math.cos(a) * r;
            double py = cy + Math.sin(a) * r;
            if (i == 0) p.moveTo(px, py);
            else p.lineTo(px, py);
        }
        p.closePath();
        return p;
    }
}
