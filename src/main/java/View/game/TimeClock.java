package View.game;

import View.ui.Anim;
import View.ui.DamascusCard;
import View.ui.Quality;
import View.ui.Sfx;
import View.ui.Theme;
import View.ui.Words;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;

/**
 * The clock of The Hunt (art/damascus/clock.py). It hangs on the wall over the board and lights up when time can be
 * turned back. Then it grows over the board, and its hand sweeps backwards: where it has passed, everything is
 * as before the bite. After that it hangs there dark.
 */
final class TimeClock extends JComponent {
    /** What the clock on the wall looks like. */
    enum State { NONE, WAITS, OFFERED, SPENT }

    static final List<String> CLIPS = List.of("hunt/clock");
    /** The parts of the scene, in seconds. */
    static final double GROW = 0.45;
    static final double SWEEP = 1.55;
    static final double BACK = 0.55;
    /** The ring of glass begins here, as a part of the radius of the clock. */
    private static final double DIAL = 0.775;
    /** The radius of the brass, as a part of half the picture. The rest is the crown on top. */
    private static final double BRASS_IN_PICTURE = 0.872;
    private static final Color GOLD = new Color(0xFFC85A);

    private final Countdown.Wall wall;
    private State state = State.NONE;
    private BufferedImage clock;
    /** The clock in the size of the wall, colored and dark. */
    private BufferedImage small;
    private BufferedImage smallDark;
    private double light;
    private Consumer<Graphics2D> under;
    private BufferedImage now;
    private BufferedImage bite;
    private BufferedImage before;
    private double seconds;
    private boolean flying;
    private Anim.Tween running;
    private Runnable after;

    TimeClock(Countdown.Wall wall, Runnable onPress) {
        this.wall = wall;
        setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (isOpen()) {
                    skip();
                } else {
                    onPress.run();
                }
            }
        });
    }

    /** What lies under the scene. It is painted when the clock starts to grow. */
    void behind(Consumer<Graphics2D> painter) {
        under = painter;
    }

    State state() {
        return state;
    }

    boolean isOpen() {
        return after != null;
    }

    /** From now on the clock hangs on the wall. */
    void hang() {
        clock = read();
        state = State.WAITS;
        repaint();
    }

    /** Lights up when time can be turned back now, and goes dark again when it can't. */
    void offer(boolean on) {
        State next = on ? State.OFFERED : State.WAITS;
        if (state == State.NONE || state == State.SPENT || state == next) {
            return;
        }
        state = next;
        repaint(onWall());
        if (on) {
            Anim.run(420, Anim.Ease.OUT_CUBIC, t -> {
                light = t;
                repaint(onWall());
            });
        }
    }

    /**
     * Turns back time.
     *
     * @param asItBit shows the moment of the bite, or takes it away again
     * @param change  puts everything back to where it was before
     * @param done    always runs, also without the scene
     */
    void play(Consumer<Boolean> asItBit, Runnable change, Runnable done) {
        close();
        state = State.SPENT;
        if (!Quality.scenes()) {
            change.run();
            repaint();
            done.run();
            return;
        }
        flying = true; // the pictures are without the clock on the wall
        now = CaptureCutIn.pictureOf(this, under);
        asItBit.accept(true);
        bite = old(CaptureCutIn.pictureOf(this, under));
        asItBit.accept(false);
        change.run();
        before = CaptureCutIn.pictureOf(this, under);
        after = done;
        seconds = 0;
        setOpaque(before != null);
        Sfx.get().playClip(CLIPS.get(0), 0.9f);
        double all = GROW + SWEEP + BACK;
        running = Anim.run((int) (all * 1000), Anim.Ease.LINEAR, t -> {
            seconds = t * all;
            repaint();
        }, this::skip);
    }

    /** Ends the scene now; the hunt goes on. */
    void skip() {
        Runnable next = after;
        close();
        if (next != null) {
            next.run();
        }
    }

    /** Ends the scene and forgets what comes after it. */
    void close() {
        after = null;
        if (running != null) {
            running.cancel();
            running = null;
        }
        flying = false;
        now = null;
        bite = null;
        before = null;
        setOpaque(false);
        repaint();
    }

    /** Only the lit clock can be pressed; everywhere else the mouse goes through to the board. */
    @Override
    public boolean contains(int x, int y) {
        if (isOpen()) {
            return super.contains(x, y);
        }
        return state == State.OFFERED && center().distance(x, y) < radius() * 1.15;
    }

    // ------------------------------------------------------------------ the pictures

    private static BufferedImage read() {
        try {
            return ImageIO.read(TimeClock.class.getResource("/damascus/hunt/clock.png"));
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Missing picture of the clock", e);
        }
    }

    /** The same picture as an old photo. */
    private static BufferedImage old(BufferedImage picture) {
        if (picture != null) {
            int[] pixels = ((DataBufferInt) picture.getRaster().getDataBuffer()).getData();
            for (int i = 0; i < pixels.length; i++) {
                int p = pixels[i];
                int grey = Math.min(255, ((p >> 16 & 255) * 34 + (p >> 8 & 255) * 66 + (p & 255) * 13) / 100);
                pixels[i] = grey << 16 | grey * 85 / 100 << 8 | grey * 64 / 100;
            }
        }
        return picture;
    }

    private Point2D.Double center() {
        Rectangle2D.Double free = wall.in(getWidth(), getHeight());
        return new Point2D.Double(free.getCenterX(), free.height * 0.46);
    }

    private double radius() {
        return wall.in(getWidth(), getHeight()).height * 0.255;
    }

    private Rectangle onWall() {
        Point2D.Double c = center();
        double r = radius() * 2.3;
        return new Rectangle2D.Double(c.x - r, c.y - r, 2 * r, 2 * r).getBounds();
    }

    /** Paints the clock where it hangs. The room calls it, so the clock moves with the camera. */
    void paintOnWall(Graphics2D g0) {
        if (state == State.NONE || flying || getHeight() == 0) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        Point2D.Double c = center();
        double r = radius();
        if (r > 4) {
            paintChain(g, c, r);
            boolean lit = state == State.OFFERED;
            if (lit) {
                glow(g, c.x, c.y, r * 2.1, 0.75 * light);
            }
            paintSmall(g, c, r, state == State.SPENT);
            if (lit) {
                paintKey(g, c, r);
            }
        }
        g.dispose();
    }

    private void paintSmall(Graphics2D g, Point2D.Double c, double r, boolean dark) {
        double scale = g.getTransform().getScaleX();
        int size = (int) Math.ceil(2 * r / BRASS_IN_PICTURE * scale);
        if (small == null || small.getWidth() != size) {
            small = smaller(size);
            smallDark = null;
        }
        if (dark && smallDark == null) {
            smallDark = darker(small);
        }
        AffineTransform at = AffineTransform.getTranslateInstance(c.x, c.y);
        at.scale(1 / scale, 1 / scale);
        at.translate(-size / 2.0, -size / 2.0);
        g.drawImage(dark ? smallDark : small, at, null);
    }

    /** The clock with its hands in this size, made in steps of one half, so that nothing flickers. */
    private BufferedImage smaller(int size) {
        BufferedImage from = clock;
        while (from.getWidth() > 2 * size) {
            from = stretched(from, from.getWidth() / 2);
        }
        BufferedImage to = stretched(from, size);
        Graphics2D g = Theme.quality(to.createGraphics());
        double r = size / 2.0 * BRASS_IN_PICTURE;
        hands(g, size / 2.0, size / 2.0, r * 0.62, 1, -28, -118);
        g.dispose();
        return to;
    }

    private static BufferedImage stretched(BufferedImage from, int size) {
        BufferedImage to = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = to.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(from, 0, 0, size, size, null);
        g.dispose();
        return to;
    }

    private static BufferedImage darker(BufferedImage from) {
        BufferedImage to = new BufferedImage(from.getWidth(), from.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < from.getHeight(); y++) {
            for (int x = 0; x < from.getWidth(); x++) {
                int p = from.getRGB(x, y);
                int grey = ((p >> 16 & 255) * 30 + (p >> 8 & 255) * 59 + (p & 255) * 11) * 55 / 10000;
                to.setRGB(x, y, p & 0xFF000000 | grey << 16 | grey * 86 / 100 << 8 | grey * 72 / 100);
            }
        }
        return to;
    }

    private static void paintChain(Graphics2D g, Point2D.Double c, double r) {
        double link = r * 0.13;
        for (double y = c.y - r * 1.17 - link; y > -link; y -= link * 0.9) {
            Shape one = new Ellipse2D.Double(c.x - link * 0.3, y, link * 0.6, link);
            g.setColor(new Color(0x5A370E));
            g.setStroke(new BasicStroke((float) (r * 0.04)));
            g.draw(one);
            g.setColor(DamascusCard.BRASS);
            g.setStroke(new BasicStroke((float) (r * 0.018)));
            g.draw(one);
        }
    }

    private static void paintKey(Graphics2D g, Point2D.Double c, double r) {
        double size = Math.max(18, r * 0.34);
        RoundRectangle2D key = new RoundRectangle2D.Double(c.x - size / 2, c.y + r * 0.92, size, size, 8, 8);
        g.setColor(new Color(20, 11, 6));
        g.fill(key);
        g.setColor(GOLD);
        g.setStroke(new BasicStroke(2f));
        g.draw(key);
        g.setFont(Theme.ui(700, (float) (size * 0.62)));
        g.drawString("T", (float) (c.x - g.getFontMetrics().stringWidth("T") / 2.0), (float) (key.getCenterY() + size * 0.22));
    }

    private static void glow(Graphics2D g, double x, double y, double r, double strength) {
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x, y), (float) r, new float[]{0, 0.5f, 1},
                new Color[]{Theme.alpha(GOLD, (float) strength), Theme.alpha(GOLD, (float) (strength * 0.6)), Theme.alpha(GOLD, 0)}));
        g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
    }

    private static void hands(Graphics2D g, double x, double y, double length, double wide, double minutes, double hours) {
        hand(g, x, y, length * 0.62, length * 0.095 * wide, hours);
        hand(g, x, y, length, length * 0.07 * wide, minutes);
        double r = length * 0.12 * wide;
        g.setPaint(new RadialGradientPaint(new Point2D.Double(x - r * 0.3, y - r * 0.3), (float) (r * 1.4), new float[]{0, 1},
                new Color[]{new Color(0xFFE9B8), new Color(0x7A4C12)}));
        g.fill(new Ellipse2D.Double(x - r, y - r, 2 * r, 2 * r));
    }

    /** @param degrees clockwise from twelve o'clock */
    private static void hand(Graphics2D g0, double x, double y, double length, double wide, double degrees) {
        Graphics2D g = (Graphics2D) g0.create();
        g.translate(x, y);
        g.rotate(Math.toRadians(degrees));
        Path2D.Double shape = new Path2D.Double();
        shape.moveTo(0, length * 0.16);
        shape.lineTo(wide * 0.6, 0);
        shape.lineTo(wide, -length * 0.62);
        shape.lineTo(0, -length);
        shape.lineTo(-wide, -length * 0.62);
        shape.lineTo(-wide * 0.6, 0);
        shape.closePath();
        g.setPaint(new LinearGradientPaint(new Point2D.Double(-wide, 0), new Point2D.Double(wide, 0),
                new float[]{0, 0.48f, 0.52f, 1},
                new Color[]{new Color(0xFFE2A0), new Color(0xE9B04A), new Color(0xA9701E), new Color(0x6E430E)}));
        g.fill(shape);
        g.dispose();
    }

    // ------------------------------------------------------------------ the scene

    /** How far the hand has gone back, in degrees. */
    static double swept(double seconds) {
        double t = Anim.clamp01((seconds - GROW) / SWEEP);
        return 360 * t * t * (3 - 2 * t);
    }

    /** 0 is on the wall, 1 is over the board. */
    static double grown(double seconds) {
        double t = seconds < GROW + SWEEP ? seconds / GROW : 1 - (seconds - GROW - SWEEP) / BACK;
        t = Anim.clamp01(t);
        return t * t * (3 - 2 * t);
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (before == null) {
            return;
        }
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        double u = grown(seconds);
        double swept = swept(seconds);
        boolean over = seconds >= GROW + SWEEP;
        g.drawImage(over ? before : now, 0, 0, w, h, null);
        g.setComposite(AlphaComposite.SrcOver.derive((float) u));
        g.drawImage(bite, 0, 0, w, h, null);
        g.setColor(new Color(12, 6, 3, 110));
        g.fillRect(0, 0, w, h);
        g.setComposite(AlphaComposite.SrcOver);

        Point2D.Double small = center();
        double r = Anim.lerp(radius(), h * 0.48, u);
        double x = small.x;
        double y = Anim.lerp(small.y, h * 0.513, u);
        double d = r * DIAL;
        Shape dial = new Ellipse2D.Double(x - d, y - d, 2 * d, 2 * d);
        inside(g, dial, over ? before : bite, w, h);
        if (!over && swept > 0) {
            inside(g, new Arc2D.Double(x - d, y - d, 2 * d, 2 * d, 90, swept, Arc2D.PIE), before, w, h);
        }
        glowRound(g, x, y, r, u, dial);
        paintRing(g, x, y, r, dial, 1 - u);
        for (int i = 14; i > 0 && swept > 0 && !over; i--) {
            g.setComposite(AlphaComposite.SrcOver.derive(0.012f * (15 - i)));
            hand(g, x, y, d * 0.97, r * 0.026, -swept + i * 2.6 * Math.min(1, swept / 40));
        }
        g.setComposite(AlphaComposite.SrcOver);
        hands(g, x, y, Anim.lerp(r * 0.62, d * 0.97, u), 1 - 0.5 * u, -swept, -swept / 12 - 60);
        paintWords(g, x, u, w, h);
        g.dispose();
    }

    /** The words lie at the bottom of the window, on the side where the panel is. */
    private static void paintWords(Graphics2D g, double x, double u, int w, int h) {
        if (u <= 0) {
            return;
        }
        String words = Words.say("TURN BACK TIME");
        Font font = Theme.manga(h * 0.125f);
        Rectangle2D box = font.getStringBounds(words, g.getFontRenderContext());
        double k = Math.min(1, w * 0.42 / box.getWidth());
        double slide = (1 - u) * h * 0.2;
        AffineTransform at = AffineTransform.getTranslateInstance(
                x < w / 2.0 ? w - h * 0.07 - box.getWidth() * k : h * 0.07, h * 0.95 + slide);
        at.scale(k, k);
        Shape letters = at.createTransformedShape(new TextLayout(words, font, g.getFontRenderContext()).getOutline(null));
        g.setComposite(AlphaComposite.SrcOver.derive((float) u));
        g.setStroke(new BasicStroke(h * 0.014f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(16, 8, 4));
        g.draw(letters);
        g.setColor(GOLD);
        g.fill(letters);
        g.setComposite(AlphaComposite.SrcOver);
    }

    private static void inside(Graphics2D g0, Shape part, BufferedImage picture, int w, int h) {
        Graphics2D g = (Graphics2D) g0.create();
        g.clip(part);
        g.drawImage(picture, 0, 0, w, h, null);
        g.dispose();
    }

    private void glowRound(Graphics2D g0, double x, double y, double r, double u, Shape dial) {
        Graphics2D g = (Graphics2D) g0.create();
        Area outside = new Area(new Rectangle(0, 0, getWidth(), getHeight()));
        outside.subtract(new Area(dial));
        g.clip(outside);
        glow(g, x, y, r * 1.25, 0.5 * u);
        g.dispose();
    }

    /** The ring of brass and glass. Its dial is a window onto the board, and closes as the clock gets small. */
    private void paintRing(Graphics2D g0, double x, double y, double r, Shape dial, double closed) {
        double half = r / BRASS_IN_PICTURE;
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        Area ring = new Area(new Rectangle2D.Double(x - half, y - half, 2 * half, 2 * half));
        ring.subtract(new Area(dial));
        Shape all = g.getClip();
        g.clip(ring);
        g.drawImage(clock, (int) (x - half), (int) (y - half), (int) (2 * half), (int) (2 * half), null);
        g.setClip(all);
        g.clip(dial);
        g.setComposite(AlphaComposite.SrcOver.derive((float) closed));
        g.drawImage(clock, (int) (x - half), (int) (y - half), (int) (2 * half), (int) (2 * half), null);
        g.dispose();
        g0.setColor(new Color(0xF2C46A));
        g0.setStroke(new BasicStroke((float) (r * 0.011)));
        g0.draw(dial);
    }
}
