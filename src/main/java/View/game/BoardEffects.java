package View.game;

import View.ui.Anim;
import View.ui.Theme;
import View.ui.Words;

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The short effects over the board: sparks and dust, the glowing trail
 * behind a moving piece, the flash of a capture and the message at the top.
 * Each one keeps its own state here, moves on in {@link #update} and is
 * drawn by its paint method.
 */
final class BoardEffects {
    private static final double TRAIL_TIME = 0.34;
    private static final double TOAST_TIME = 2.4;
    private static final Color DUST_COLOR = new Color(0xCDBFA6);

    private final BoardView view;
    private final List<Spark> sparks = new ArrayList<>();
    /** Last places of the moving piece: x, y, time. Drawn as a fading trail. */
    private final ArrayDeque<double[]> trail = new ArrayDeque<>();
    private Color trailColor = Color.WHITE;
    private Point2D.Double captureAt;
    private Color captureColor;
    private double captureT;
    private double shake;
    private String toastText;
    private Color toastColor = Color.WHITE;
    private double toastAt = -10;
    private boolean toastLow;
    private final Random random = new Random();

    BoardEffects(BoardView view) {
        this.view = view;
    }

    /** Moves the sparks on by dt seconds and drops the old ones and the old trail points. */
    void update(double dt, double t) {
        for (Spark s : sparks) {
            s.age += dt;
            s.x += s.vx * dt;
            s.y += s.vy * dt;
            s.vy += s.gravity * dt;
            s.vx *= 1 - s.drag * dt;
            s.vy *= 1 - s.drag * dt;
            s.rot += s.spin * dt;
        }
        sparks.removeIf(s -> s.age >= s.life);
        while (!trail.isEmpty() && t - trail.peekFirst()[2] > TRAIL_TIME) {
            trail.removeFirst();
        }
    }

    /** True while some effect is still on the screen at time t. */
    boolean busy(double t) {
        return !sparks.isEmpty() || !trail.isEmpty() || t - toastAt < TOAST_TIME;
    }

    /** How much the board shakes right now (0 when still). */
    double shake() {
        return shake;
    }

    /** A short message over the top of the board. */
    void toast(String text, Color color, double t) {
        toastText = text;
        toastColor = color;
        toastAt = t;
        toastLow = false;
    }

    /** The message that is shown now goes to the lower edge of the board. */
    void lowerToast() {
        toastLow = true;
    }

    void hideToast() {
        toastText = null;
    }

    void clearTrail() {
        trail.clear();
    }

    /** Adds a place of the moving piece to the trail. */
    void addTrail(Color color, double x, double y, double t) {
        trailColor = color;
        trail.addLast(new double[]{x, y, t});
    }

    /** A little dust where a piece comes down at p. */
    void dust(Point2D.Double p) {
        for (int i = 0; i < 7; i++) {
            double a = Math.PI + (i / 6.0) * Math.PI;
            Spark s = new Spark(Spark.DUST, p.x + Math.cos(a) * 0.18, p.y + 0.24, DUST_COLOR);
            s.vx = Math.cos(a) * (0.9 + random.nextDouble() * 0.8);
            s.vy = Math.sin(a) * 0.35 - 0.1;
            s.drag = 3.2;
            s.life = 0.38 + random.nextDouble() * 0.16;
            s.size = 0.13 + random.nextDouble() * 0.09;
            sparks.add(s);
        }
    }

    /** Gold and colored sparkles at the finish, in the color c of the piece that arrived. */
    void finishBurst(Point2D.Double at, Color c) {
        Spark ring = new Spark(Spark.RING, at.x, at.y, Theme.GOLD);
        ring.life = 0.7;
        ring.size = 1.9;
        sparks.add(ring);
        for (int i = 0; i < 26; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double v = 1.6 + random.nextDouble() * 3.4;
            Color color = i % 3 == 0 ? Color.WHITE : i % 3 == 1 ? Theme.GOLD : Theme.mix(c, Color.WHITE, 0.25f);
            Spark s = new Spark(Spark.STAR, at.x, at.y, color);
            s.vx = Math.cos(a) * v;
            s.vy = Math.sin(a) * v - 0.6;
            s.gravity = 2.2;
            s.drag = 1.8;
            s.life = 0.7 + random.nextDouble() * 0.6;
            s.size = 0.16 + random.nextDouble() * 0.2;
            s.spin = (random.nextDouble() - 0.5) * 9;
            sparks.add(s);
        }
    }

    /** A soft ring of light round a piece that is safe now. */
    void guardRing(Point2D.Double at, Color c) {
        for (int i = 0; i < 2; i++) {
            Spark ring = new Spark(Spark.RING, at.x, at.y, Theme.mix(c, Color.WHITE, 0.35f + 0.3f * i));
            ring.life = 0.75 + 0.2 * i;
            ring.size = 1.0 + 0.25 * i;
            sparks.add(ring);
        }
    }

    /** The captured piece breaks into bits of its own color, with a ring in the attacker's color. */
    void captureBurst(Point2D.Double at, Color own, Color attacker) {
        for (int i = 0; i < 22; i++) {
            double a = random.nextDouble() * Math.PI * 2;
            double v = 1.4 + random.nextDouble() * 3.6;
            Spark s = new Spark(i % 4 == 0 ? Spark.STAR : Spark.DOT, at.x, at.y,
                    i % 4 == 0 ? Color.WHITE : Theme.mix(own, Color.WHITE, random.nextFloat() * 0.4f));
            s.vx = Math.cos(a) * v;
            s.vy = Math.sin(a) * v - 1.2;
            s.gravity = 5;
            s.drag = 2.2;
            s.life = 0.45 + random.nextDouble() * 0.45;
            s.size = 0.09 + random.nextDouble() * 0.12;
            s.spin = (random.nextDouble() - 0.5) * 12;
            sparks.add(s);
        }
        Spark ring = new Spark(Spark.RING, at.x, at.y, attacker);
        ring.life = 0.62;
        ring.size = 2.3;
        sparks.add(ring);
    }

    /** Starts the capture flash at this place, in the attacker's color. */
    void startCapture(Point2D.Double at, Color color) {
        captureAt = at;
        captureColor = color;
    }

    /** How far the capture flash is, from 0 to 1. The shake dies out with it. */
    void captureStep(double t) {
        captureT = t;
        shake = (1 - t) * 0.1;
    }

    void endCapture() {
        captureAt = null;
        shake = 0;
    }

    /** The glowing tail behind a piece that is moving. */
    void paintTrail(Graphics2D g) {
        if (trail.isEmpty()) {
            return;
        }
        double t = view.time();
        Color c = Theme.mix(trailColor, Color.WHITE, 0.3f);
        for (double[] p : trail) {
            double k = 1 - (t - p[2]) / TRAIL_TIME;
            if (k <= 0) {
                continue;
            }
            Point2D.Double at = view.at(p[0], p[1]);
            double cell = view.cellAt(p[0], p[1]);
            double r = cell * 0.3 * (0.3 + 0.7 * k);
            g.setColor(Theme.alpha(c, (float) (0.2 * k * k)));
            g.fill(new Ellipse2D.Double(at.x - r, at.y - cell * 0.3 - r, r * 2, r * 2));
        }
    }

    void paintCapture(Graphics2D g) {
        if (captureAt == null) {
            return;
        }
        double cell = view.cellAt(captureAt.x, captureAt.y);
        double x = view.at(captureAt.x, captureAt.y).x;
        double y = view.at(captureAt.x, captureAt.y).y;
        // a white flash first, then the ring
        double flash = cell * (0.6 + captureT * 0.9);
        float fa = (float) Math.pow(1 - captureT, 2.4);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) flash, new float[]{0f, 0.45f, 1f},
                new Color[]{Theme.alpha(Color.WHITE, 0.9f * fa), Theme.alpha(captureColor, 0.45f * fa),
                        Theme.alpha(captureColor, 0f)}));
        g.fill(new Ellipse2D.Double(x - flash, y - flash, flash * 2, flash * 2));
        g.setColor(Theme.alpha(captureColor, (float) (1 - captureT)));
        g.setStroke(new BasicStroke((float) (cell * 0.12 * (1 - captureT) + 1)));
        g.draw(view.disc(captureAt.x, captureAt.y, 0.4 + captureT * 0.9));
    }

    void paintSparks(Graphics2D g) {
        for (Spark s : sparks) {
            double k = s.age / s.life;
            double cell = view.cellAt(s.x, s.y);
            Point2D.Double at = view.at(s.x, s.y);
            double x = at.x;
            double y = at.y;
            switch (s.kind) {
                case Spark.DOT -> {
                    double r = cell * s.size * (1 - 0.5 * k) / 2;
                    g.setColor(Theme.alpha(s.color, (float) (1 - k * k)));
                    g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
                }
                case Spark.STAR -> {
                    double r = cell * s.size * (1 - 0.6 * k);
                    // soft glow under the sparkle
                    g.setColor(Theme.alpha(s.color, (float) (0.22 * (1 - k))));
                    g.fill(new Ellipse2D.Double(x - r * 0.9, y - r * 0.9, r * 1.8, r * 1.8));
                    g.setColor(Theme.alpha(s.color, (float) (1 - k * k)));
                    g.fill(sparkle(x, y, r, s.rot));
                }
                case Spark.DUST -> {
                    double r = cell * s.size * (0.6 + 1.3 * k) / 2;
                    g.setColor(Theme.alpha(s.color, (float) (0.5 * (1 - k))));
                    g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
                }
                default -> {
                    double e = Anim.Ease.OUT_CUBIC.apply(k);
                    double r = 0.3 + s.size / 2 * e;
                    g.setColor(Theme.alpha(s.color, (float) (0.9 * (1 - k))));
                    g.setStroke(new BasicStroke((float) (cell * 0.16 * (1 - k) + 0.6)));
                    g.draw(view.disc(s.x, s.y, r));
                    g.setColor(Theme.alpha(Color.WHITE, (float) (0.6 * (1 - k))));
                    g.setStroke(new BasicStroke((float) (cell * 0.05 * (1 - k) + 0.4)));
                    g.draw(view.disc(s.x, s.y, r * 0.72));
                }
            }
        }
    }

    void paintToast(Graphics2D g0) {
        double age = view.time() - toastAt;
        if (toastText == null || age >= TOAST_TIME) {
            return;
        }
        double cell = view.cell();
        // drops in with a small overshoot, stays, then fades
        double in = Anim.reducedMotion() ? 1 : Anim.Ease.OUT_BACK.apply(Anim.clamp01(age / 0.3));
        float out = (float) Anim.clamp01((TOAST_TIME - age) / 0.35);
        Graphics2D g = (Graphics2D) g0.create();
        java.awt.Font font = Theme.ui(700, 16f);
        java.awt.FontMetrics fm = g.getFontMetrics(font);
        double w = Words.width(fm, toastText) + 58;
        double h = 42;
        double x = (view.getWidth() - w) / 2;
        double y = toastLow ? view.at(view.n / 2.0, view.n).y - h - cell * 0.3 + (1 - in) * 30
                : view.at(view.n / 2.0, 0).y + cell * 0.3 - (1 - in) * 30;
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, out * (float) Anim.clamp01(age / 0.12)));
        g.setColor(new Color(0, 0, 0, 60));
        g.fill(new RoundRectangle2D.Double(x - 2, y + 4, w + 4, h, h, h));
        g.setColor(new Color(27, 13, 6, 240));
        g.fill(new RoundRectangle2D.Double(x, y, w, h, h, h));
        g.setColor(Theme.alpha(toastColor, 0.9f));
        g.setStroke(new BasicStroke(2f));
        g.draw(new RoundRectangle2D.Double(x + 1, y + 1, w - 2, h - 2, h - 2, h - 2));
        Words.turn(g, view.getWidth()); // the pill is in the middle, so only its inside changes sides
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x + 24, y + h / 2), 14f, new float[]{0f, 1f},
                new Color[]{Theme.mix(toastColor, Color.WHITE, 0.5f), toastColor}));
        g.fill(new Ellipse2D.Double(x + 15, y + h / 2 - 8, 16, 16));
        g.setFont(font);
        g.setColor(Theme.CHALK);
        Words.draw(g, toastText, (float) (x + 42), (float) (y + (h - fm.getHeight()) / 2 + fm.getAscent()));
        g.dispose();
    }

    /** A four-point sparkle with thin arms. */
    static GeneralPath sparkle(double cx, double cy, double r, double angle) {
        GeneralPath p = new GeneralPath();
        p.moveTo(cx + Math.cos(angle) * r, cy + Math.sin(angle) * r);
        for (int i = 1; i <= 4; i++) {
            double a = angle + i * Math.PI / 2;
            p.quadTo(cx, cy, cx + Math.cos(a) * r, cy + Math.sin(a) * r);
        }
        p.closePath();
        return p;
    }

    /** One short-lived bit of an effect: a dot, a sparkle, a dust puff or a growing ring. Sizes are in squares. */
    private static final class Spark {
        static final int DOT = 0;
        static final int STAR = 1;
        static final int DUST = 2;
        static final int RING = 3;

        final int kind;
        final Color color;
        double x;
        double y;
        double vx;
        double vy;
        double gravity;
        double drag;
        double age;
        double life = 0.5;
        double size = 0.1;
        double rot;
        double spin;

        Spark(int kind, double x, double y, Color color) {
            this.kind = kind;
            this.x = x;
            this.y = y;
            this.color = color;
        }
    }
}
