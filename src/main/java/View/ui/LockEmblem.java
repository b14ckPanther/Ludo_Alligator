package View.ui;

import javax.accessibility.AccessibleRole;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * The round emblem above the admin cards: a padlock (sign-in), a shield
 * (new password) or a key (the admin area) on a dark disc with a ring
 * around it.
 *
 * <p>The ring tells the state: it turns slowly while the screen waits, shows
 * the tries that are left after a wrong try, runs down like a clock while
 * sign-in is locked, and fills up while the new password meets its rules.
 * The padlock shakes on a wrong try and opens when the sign-in worked.
 *
 * <p>The emblem has no timer of its own. The screen paints it again with
 * every frame of the room behind it, so one timer moves both.
 */
public final class LockEmblem extends A11yComponent {
    /** What is drawn in the middle. */
    public enum Glyph { LOCK, SHIELD, KEY }

    private static final int SIZE = 156;
    private static final double DISC = 44;
    private static final double RING = 57;

    private final Glyph glyph;
    private final long born = System.nanoTime();
    private double pop = 1;
    private double shake;
    private double flash;
    private double open;
    private double good;
    private double sparks = -1;
    /** Parts of the ring, one per try; 0 while the tries are not shown. */
    private int tries;
    private int triesLeft;
    /** How far the part of the last wrong try has gone out, 0 to 1. */
    private double burnt = 1;
    /** SHIELD: how much of the ring is filled, 0 to 1, and how much of that is drawn so far. */
    private double filled;
    private double filledShown;
    private Anim.Tween fillTween;
    /** While sign-in is locked: when the lock ends and how long it is in all, in milliseconds. */
    private long lockedUntil;
    private long lockLength;

    public LockEmblem(Glyph glyph) {
        super(AccessibleRole.ICON);
        this.glyph = glyph;
        setOpaque(false);
        setFocusable(false);
        getAccessibleContext().setAccessibleName(Words.say(switch (glyph) {
            case LOCK -> "Locked";
            case SHIELD -> "Password rules";
            case KEY -> "Signed in";
        }));
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(SIZE, SIZE);
    }

    /** The emblem grows into place when its screen opens. */
    public void enter() {
        if (Anim.reducedMotion()) {
            return;
        }
        pop = 0.55;
        Anim.delay(160, () -> Anim.run(560, Anim.Ease.OUT_BACK, t -> {
            pop = 0.55 + 0.45 * t;
            repaint();
        }));
    }

    /** A wrong try: the emblem shakes its head and turns red for a moment. */
    public void wrong() {
        Anim.run(560, Anim.Ease.LINEAR, t -> {
            shake = Anim.reducedMotion() ? 0 : Math.sin(t * Math.PI * 5) * (1 - t);
            flash = 1 - t * t;
            repaint();
        }, () -> {
            shake = 0;
            flash = 0;
            repaint();
        });
    }

    /** Shows the tries on the ring: {@code left} of {@code of} are still lit. */
    public void showTries(int left, int of) {
        boolean lost = tries == of && left < triesLeft;
        tries = of;
        triesLeft = left;
        if (lost) {
            Anim.run(420, Anim.Ease.OUT_CUBIC, t -> {
                burnt = t;
                repaint();
            });
        } else {
            burnt = 1;
            repaint();
        }
    }

    /** Sign-in is locked: the ring runs down and the middle counts the seconds. */
    public void lock(int seconds, int ofSeconds) {
        lockLength = Math.max(seconds, ofSeconds) * 1000L;
        lockedUntil = System.currentTimeMillis() + seconds * 1000L;
        tries = 0;
        getAccessibleContext().setAccessibleName(Words.say("Locked for " + seconds + " seconds"));
        repaint();
    }

    /** The lock is over: the padlock is back and waits for the next try. */
    public void release() {
        lockedUntil = 0;
        tries = 0;
        getAccessibleContext().setAccessibleName(Words.say("Locked"));
        if (!Anim.reducedMotion()) {
            Anim.run(420, Anim.Ease.OUT_BACK, t -> {
                pop = 0.8 + 0.2 * t;
                repaint();
            });
        }
        repaint();
    }

    /** The sign-in worked (or the password was saved): the padlock opens and the emblem turns green. */
    public void open() {
        lockedUntil = 0;
        tries = 0;
        getAccessibleContext().setAccessibleName(Words.say("Unlocked"));
        Anim.run(520, Anim.Ease.OUT_BACK, t -> {
            open = t;
            repaint();
        });
        Anim.run(380, Anim.Ease.OUT_CUBIC, t -> {
            good = t;
            repaint();
        });
        if (!Anim.reducedMotion()) {
            Anim.run(700, Anim.Ease.OUT_CUBIC, t -> {
                sparks = t;
                repaint();
            }, () -> {
                sparks = -1;
                repaint();
            });
        }
    }

    /** SHIELD: fills the ring up to {@code part} (0 to 1), for the rules a new password meets. */
    public void fill(double part) {
        double target = Anim.clamp01(part);
        if (target == filled) {
            return;
        }
        filled = target;
        if (fillTween != null) {
            fillTween.cancel();
        }
        double from = filledShown;
        fillTween = Anim.run(320, Anim.Ease.OUT_CUBIC, t -> {
            filledShown = Anim.lerp(from, target, t);
            repaint();
        });
    }

    /** The color of the emblem's light right now; the card behind it uses the same one. */
    public Color mood() {
        if (isLocked()) {
            return Theme.DANGER;
        }
        Color base = glyph == Glyph.SHIELD ? Theme.mix(Theme.GOLD, Theme.SUCCESS, (float) ready()) : Theme.GOLD;
        return Theme.mix(Theme.mix(base, Theme.DANGER, (float) flash), Theme.SUCCESS, (float) good);
    }

    private boolean isLocked() {
        return lockedUntil > 0;
    }

    /** SHIELD: 0 while rules are missing, 1 when the ring is full. */
    private double ready() {
        return Anim.clamp01((filledShown - 0.8) / 0.2);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        double time = Anim.reducedMotion() ? 0 : (System.nanoTime() - born) / 1e9;
        Color mood = mood();
        // from here on (0, 0) is the middle of the emblem
        g.translate(getWidth() / 2.0 + shake * 9, getHeight() / 2.0);
        g.scale(pop, pop);

        float light = (float) Anim.clamp01(0.22 + 0.05 * Math.sin(time * 1.7) + 0.2 * flash + 0.2 * good);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 0), SIZE / 2f, new float[]{0.3f, 1f},
                new Color[]{Theme.alpha(mood, light), Theme.alpha(mood, 0)}));
        g.fill(circle(0, 0, SIZE / 2.0));

        paintRing(g, time, mood);
        paintDisc(g, mood);
        if (isLocked()) {
            paintSeconds(g);
        } else if (glyph == Glyph.LOCK) {
            paintLock(g);
        } else if (glyph == Glyph.SHIELD) {
            paintShield(g);
        } else {
            paintKey(g);
        }
        if (sparks >= 0) {
            paintSparks(g);
        }
        g.dispose();
    }

    private void paintRing(Graphics2D g, double time, Color mood) {
        g.setStroke(new BasicStroke(4f));
        g.setColor(Theme.alpha(Color.WHITE, 0.10f));
        g.draw(circle(0, 0, RING));
        g.setStroke(new BasicStroke(4.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        if (isLocked()) {
            // runs down clockwise from the top, like a clock, and warms up as the end comes closer
            double part = Anim.clamp01((lockedUntil - System.currentTimeMillis()) / (double) Math.max(1, lockLength));
            g.setColor(Theme.mix(Theme.GOLD, Theme.DANGER, (float) Math.min(1, part * 1.6)));
            g.draw(arc(90, -360 * part));
        } else if (good > 0) {
            g.setColor(Theme.SUCCESS);
            g.draw(arc(90, -360 * good));
        } else if (glyph == Glyph.SHIELD) {
            if (filledShown > 0.004) {
                g.setColor(mood);
                g.draw(arc(90, -360 * filledShown));
            }
        } else if (tries > 0) {
            double step = 360.0 / tries;
            double gap = 13;
            for (int i = 0; i < tries; i++) {
                Color lit = Theme.alpha(Theme.CHALK, 0.92f);
                Color out = Theme.alpha(Theme.DANGER, 0.5f);
                g.setColor(i < triesLeft ? lit : i == triesLeft ? Theme.mix(lit, out, (float) burnt) : out);
                g.draw(arc(90 - i * step - gap / 2, -(step - gap)));
            }
        } else {
            // nothing to tell yet: two short lights go round slowly
            g.setColor(Theme.alpha(Theme.CHALK, 0.42f));
            double turn = -time * 26;
            g.draw(arc(turn, 44));
            g.draw(arc(turn + 180, 44));
        }
    }

    private void paintDisc(Graphics2D g, Color mood) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, 9), (float) (DISC + 12), new float[]{0.72f, 1f},
                new Color[]{new Color(0, 0, 0, 120), new Color(0, 0, 0, 0)}));
        g.fill(circle(0, 9, DISC + 12));
        Ellipse2D disc = circle(0, 0, DISC);
        g.setPaint(new GradientPaint(0, (float) -DISC, new Color(0x53311C), 0, (float) DISC, new Color(0x211007)));
        g.fill(disc);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(0, -DISC * 0.35), (float) (DISC * 1.25),
                new float[]{0f, 1f}, new Color[]{Theme.alpha(mood, 0.26f), Theme.alpha(mood, 0)}));
        g.fill(disc);
        g.setStroke(new BasicStroke(1.4f));
        g.setPaint(new GradientPaint(0, (float) -DISC, new Color(255, 255, 255, 140), 0, (float) DISC,
                new Color(255, 255, 255, 18)));
        g.draw(disc);
    }

    /** The padlock: a gold body with a keyhole, and a shackle that lifts and swings when it opens. */
    private void paintLock(Graphics2D g) {
        Color metal = Theme.mix(Theme.mix(Theme.GOLD, Theme.DANGER, (float) flash), Theme.SUCCESS, (float) good);

        Graphics2D gs = (Graphics2D) g.create();
        gs.translate(10, -2 - 5 * open); // the foot of the right leg; the shackle turns around it
        gs.rotate(Math.toRadians(30 * open));
        Path2D shackle = new Path2D.Double();
        shackle.moveTo(-20, 3);
        shackle.lineTo(-20, -8);
        shackle.curveTo(-20, -21.3, 0, -21.3, 0, -8);
        shackle.lineTo(0, 6);
        gs.setStroke(new BasicStroke(5.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        gs.setPaint(new GradientPaint(0, -20, Theme.CHALK, 0, 4, new Color(0xA9B8B4)));
        gs.draw(shackle);
        gs.dispose();

        RoundRectangle2D body = new RoundRectangle2D.Double(-18, -3, 36, 26, 9, 9);
        g.setPaint(new GradientPaint(0, -3, Theme.mix(metal, Color.WHITE, 0.38f), 0, 23,
                Theme.mix(metal, Color.BLACK, 0.2f)));
        g.fill(body);
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(255, 255, 255, 120));
        g.draw(new Line2D.Double(-12, -1.6, 12, -1.6));
        g.setColor(Theme.alpha(Theme.INK, 0.86f));
        g.fill(circle(0, 7.5, 3.9));
        g.fill(new RoundRectangle2D.Double(-1.7, 8, 3.4, 9, 2.4, 2.4));
    }

    /** The shield: gold with a keyhole while rules are missing, green with a check when all are met. */
    private void paintShield(Graphics2D g) {
        double ready = Math.max(ready(), good);
        Color metal = Theme.mix(Theme.mix(Theme.GOLD, Theme.DANGER, (float) flash), Theme.SUCCESS, (float) ready);
        Path2D shield = new Path2D.Double();
        shield.moveTo(0, -24);
        shield.lineTo(20, -16.5);
        shield.curveTo(20, 4, 12, 17, 0, 25);
        shield.curveTo(-12, 17, -20, 4, -20, -16.5);
        shield.closePath();
        g.setPaint(new GradientPaint(0, -24, Theme.mix(metal, Color.WHITE, 0.4f), 0, 25,
                Theme.mix(metal, Color.BLACK, 0.22f)));
        g.fill(shield);
        // the right half is a little darker, so the shield has two faces
        Graphics2D half = (Graphics2D) g.create();
        half.clip(shield);
        half.setColor(new Color(0, 0, 0, 34));
        half.fill(new java.awt.geom.Rectangle2D.Double(0, -26, 24, 54));
        half.dispose();
        g.setStroke(new BasicStroke(1f));
        g.setColor(new Color(255, 255, 255, 110));
        g.draw(shield);

        g.setColor(Theme.alpha(Theme.INK, 0.86f));
        if (ready > 0.5) {
            g.setStroke(new BasicStroke(4.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.draw(Icons.poly(-8.5, 0.5, -2.5, 6.5, 9, -6.5));
        } else {
            g.fill(circle(0, -3.5, 4.2));
            g.fill(new RoundRectangle2D.Double(-1.9, -3, 3.8, 11, 2.6, 2.6));
        }
    }

    /** The key of the admin area: gold, lying at a slant, with its two teeth down. */
    private void paintKey(Graphics2D g0) {
        Graphics2D g = (Graphics2D) g0.create();
        g.rotate(Math.toRadians(-38));
        Path2D key = new Path2D.Double();
        key.append(circle(-12.5, 0, 9.5), false);
        key.moveTo(-3, 0);
        key.lineTo(23, 0);
        key.moveTo(14, 0);
        key.lineTo(14, 8.5);
        key.moveTo(22, 0);
        key.lineTo(22, 6.5);
        // a dark line under the gold one, so the key stands out from the disc
        g.setStroke(new BasicStroke(8.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(0, 0, 0, 60));
        g.draw(key);
        g.setStroke(new BasicStroke(5.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setPaint(new GradientPaint(0, -12, Theme.mix(Theme.GOLD, Color.WHITE, 0.42f), 0, 12,
                Theme.mix(Theme.GOLD, Color.BLACK, 0.18f)));
        g.draw(key);
        g.dispose();
    }

    /** Seconds until sign-in opens again, in the middle of the ring. */
    private void paintSeconds(Graphics2D g) {
        long left = Math.max(0, (long) Math.ceil((lockedUntil - System.currentTimeMillis()) / 1000.0));
        String number = String.valueOf(left);
        Font big = Theme.display(700, 29f);
        g.setFont(big);
        FontMetrics fm = g.getFontMetrics();
        g.setColor(Theme.CHALK);
        Words.draw(g, number, (float) (-Words.width(fm, number) / 2.0), 7f);
        g.setFont(Theme.ui(700, 10.5f));
        fm = g.getFontMetrics();
        g.setColor(Theme.CHALK_DIM);
        String unit = "SECONDS";
        Words.draw(g, unit, (float) (-Words.width(fm, unit) / 2.0), 22f);
    }

    /** Short rays that fly out of the ring when the padlock opens. */
    private void paintSparks(Graphics2D g) {
        g.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6 + 0.26;
            double from = RING + 5 + sparks * 8;
            double to = from + 6 * (1 - sparks) + 1;
            g.setColor(Theme.alpha(i % 2 == 0 ? Theme.SUCCESS : Theme.GOLD, (float) (1 - sparks)));
            g.draw(new Line2D.Double(Math.cos(a) * from, Math.sin(a) * from, Math.cos(a) * to, Math.sin(a) * to));
        }
    }

    private static Ellipse2D circle(double cx, double cy, double r) {
        return new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
    }

    private static Arc2D arc(double start, double extent) {
        return new Arc2D.Double(-RING, -RING, RING * 2, RING * 2, start, extent, Arc2D.OPEN);
    }
}
