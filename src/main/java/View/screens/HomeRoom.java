package View.screens;

import View.ui.Quality;
import View.ui.Anim;
import View.ui.FrameClock;
import View.ui.Theme;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.function.BooleanSupplier;

/**
 * The picture behind the Home screen: the gate of an old Damascus quarter at night,
 * without people. It moves a little with the mouse, the lanterns sway and
 * glow and the candle flickers, so the room feels alive.
 * The picture is loaded in the background, so Home opens at once.
 */
final class HomeRoom extends JComponent {
    /** Where the lanterns hang in the picture (0..1 of its width and height). */
    private static final double[][] LANTERNS = {{0.4125, 0.325}, {0.939, 0.315}, {0.7055, 0.330}, {0.260, 0.300}};
    private static final Color[] LANTERN_COLORS = {
        new Color(0xFFA040), new Color(0xFFA040), new Color(0xFFB860), new Color(0xFFB860)};
    /** The candle lamp on the table. */
    private static final double[] CANDLE = {0.675, 0.715};

    private final FrameClock timer = new FrameClock(this::tick);
    private long born = System.nanoTime();
    private volatile BufferedImage room;
    private double mouseX;
    private double mouseY;
    private float shown;
    private boolean loading;
    /** Who repaints when the picture changes: the room itself, or the screen that draws it (see {@link #drawnBy}). */
    private Runnable changed = this::repaint;
    /** The picture's offset from the mouse when the room was last painted in full, in points. */
    private double paintedX = Double.NaN;
    private double paintedY = Double.NaN;

    HomeRoom() {
        setOpaque(true);
    }

    /** The picture is read from the jar once and kept, so the Setup screen can use it too. */
    private static volatile BufferedImage picture;

    /** The room picture, or null if it is not in the jar. Slow the first time: call it from a background thread. */
    static synchronized BufferedImage picture() {
        if (picture == null) {
            try (InputStream in = HomeRoom.class.getResourceAsStream("/damascus/gate/gate.jpg")) {
                if (in != null) {
                    picture = ImageIO.read(in);
                }
            } catch (Exception ignored) {
                // no picture: the plain dark background stays
            }
        }
        return picture;
    }

    private void load() {
        BufferedImage img = picture();
        if (img == null) {
            return;
        }
        // scale it for the window here too, so the first frame with it doesn't have to
        int w = getWidth();
        int h = getHeight();
        BufferedImage ready = null;
        if (w > 0 && h > 0) {
            double scale = Math.max(w / (double) img.getWidth(), h / (double) img.getHeight()) * 1.05;
            ready = scaleTo(img, (int) (img.getWidth() * scale), (int) (img.getHeight() * scale));
        }
        BufferedImage prepared = ready;
        SwingUtilities.invokeLater(() -> {
            room = img;
            if (prepared != null && scaledImage == null) {
                scaledImage = prepared;
            }
            Anim.run(900, Anim.Ease.OUT_CUBIC, t -> {
                shown = (float) t;
                changed.run();
                if (t >= 1) {
                    giveBackMemory();
                }
            });
        });
    }

    /** True once the memory of the start has been given back (see giveBackMemory). */
    private static boolean gaveBack;

    /**
     * Starting the game (the intro, reading and scaling the big room picture, making the
     * pawns) leaves a lot of memory behind that is no longer used. Java keeps it for itself
     * until it cleans up fully, which it may not do for a long time. So once, a moment after
     * Home is ready, it is asked to clean up: the game then keeps about 200 MB less.
     */
    private static void giveBackMemory() {
        if (!gaveBack) {
            gaveBack = true;
            Anim.delay(1500, System::gc);
        }
    }

    /** Read before, by Home or another screen: it is there at once. */
    void takeKept() {
        BufferedImage kept = picture;
        if (room == null && kept != null) {
            room = kept;
            shown = 1;
        }
    }

    void start() {
        takeKept();
        if (room != null && shown >= 1) {
            giveBackMemory();
        }
        // the picture is read a moment after Home opens, so it does not slow down the first frame
        if (!loading && room == null) {
            loading = true;
            Anim.delay(300, () -> {
                Thread loader = new Thread(this::load, "home-room");
                loader.setDaemon(true);
                loader.start();
            });
        }
        if (!Quality.roomsStill()) {
            timer.start();
        }
    }

    void stop() {
        still.clear();
        timer.stop();
        pausedAt = 0;
    }

    /** When the room was paused (see {@link #pause}), or 0 while it moves. */
    private long pausedAt;

    /** The lanterns and the candle stop where they are (Home has not been used for a while). */
    void pause() {
        if (pausedAt == 0 && timer.isRunning()) {
            timer.stop();
            pausedAt = System.nanoTime();
        }
    }

    /** They go on from the same place, without a jump. */
    void resume() {
        if (pausedAt != 0) {
            born += System.nanoTime() - pausedAt;
            lastTick = 0;
            pausedAt = 0;
            timer.start();
        }
    }

    /**
     * For a screen that keeps the room as a still picture and paints it
     * itself: it is told when the picture changes (while it fades in).
     */
    void drawnBy(Runnable repaint) {
        changed = repaint;
    }


    /** True once the picture is in and fully faded in, so a copy of it stays right. */
    boolean settled() {
        return room != null && shown >= 1f;
    }

    private long lastTick;

    private void tick() {
        // the steps below were made for 30 ticks a second: k scales them to the time that really passed
        long nowTick = System.nanoTime();
        double k = lastTick == 0 ? 1 : Math.min(3, (nowTick - lastTick) / 1e9 * 30);
        lastTick = nowTick;
        followMouse(k);
        BufferedImage img = room;
        int w = getWidth();
        int h = getHeight();
        if (img == null || w <= 0 || h <= 0) {
            return;
        }
        double scale = Math.max(w / (double) img.getWidth(), h / (double) img.getHeight()) * 1.05;
        double iw = img.getWidth() * scale;
        double ih = img.getHeight() * scale;
        double ox = mouseX * w * 0.012;
        double oy = mouseY * h * 0.012;
        if (Quality.roomsStill()) {
            return; // nothing in the room moves
        }
        if (shown < 1 || Double.isNaN(paintedX)
                || Math.abs(ox - paintedX) >= 0.25 || Math.abs(oy - paintedY) >= 0.25) {
            // the picture moved with the mouse (or is fading in): all of it
            paintedX = ox;
            paintedY = oy;
            repaint();
            return;
        }
        // otherwise only the lanterns and the candle change: just around them
        repaintLights(lightsAt(w, h, iw, ih));
    }

    private void followMouse(double k) {
        PointerInfo pointer = MouseInfo.getPointerInfo();
        if (pointer != null && isShowing()) {
            Point p = pointer.getLocation();
            SwingUtilities.convertPointFromScreen(p, this);
            double tx = Math.max(-1, Math.min(1, (p.x / (double) Math.max(1, getWidth())) * 2 - 1));
            double ty = Math.max(-1, Math.min(1, (p.y / (double) Math.max(1, getHeight())) * 2 - 1));
            mouseX += (tx - mouseX) * 0.06 * k;
            mouseY += (ty - mouseY) * 0.06 * k;
        }
    }

    /** The part of the window with the lanterns and the candle, for a picture of iw x ih. */
    private java.awt.Rectangle lightsAt(int w, int h, double iw, double ih) {
        double ix = (w - iw) / 2 - paintedX;
        double iy = (h - ih) / 2 - paintedY;
        double r = iw * 0.07 + iw * 0.003 + 2;
        java.awt.Rectangle lights = null;
        for (double[] at : LANTERNS) {
            java.awt.Rectangle one = new java.awt.Rectangle((int) (ix + at[0] * iw - r), (int) (iy + at[1] * ih - r),
                    (int) (2 * r) + 2, (int) (2 * r) + 2);
            lights = lights == null ? one : lights.union(one);
        }
        double c = iw * 0.06 + 2;
        java.awt.Rectangle candle = new java.awt.Rectangle((int) (ix + CANDLE[0] * iw - c), (int) (iy + CANDLE[1] * ih - c),
                (int) (2 * c) + 2, (int) (2 * c) + 2);
        return lights.union(candle);
    }

    private void repaintLights(java.awt.Rectangle lights) {
        if (board != null && board.getAsBoolean()) {
            // the board repaints this part together with its own, as one area: two areas
            // would each be painted (and shown) on their own, which costs twice
            this.lights = lights;
        } else {
            this.lights = null;
            repaint(lights);
        }
    }

    /** Where the lanterns and the candle are, for the board to repaint with its own part (see {@link #lights()}). */
    private java.awt.Rectangle lights;
    /** True while the board in front repaints every frame (see {@link #lightsRepaintedBy}). */
    private BooleanSupplier board;

    /**
     * The board in front repaints every frame while {@code running} is true: the
     * room then leaves the repaint of its lanterns and candle to the board,
     * which gets where they are from {@link #lights()}.
     */
    void lightsRepaintedBy(BooleanSupplier running) {
        board = running;
    }

    /** Where the lanterns and the candle need a repaint this frame, or null when the room does it itself. */
    java.awt.Rectangle lights() {
        return lights;
    }


    @Override
    protected void paintComponent(Graphics g0) {
        if (Quality.roomsStill() && room != null && shown >= 1) {
            // nothing in the room moves, so it is drawn once and then copied
            still.paint(g0, getWidth(), getHeight(), this::paintRoom);
            return;
        }
        still.clear();
        paintRoom(g0);
    }

    /** One picture of the room, for when it stands still. */
    private final View.ui.StillFrame still = new View.ui.StillFrame();

    private void paintRoom(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        BufferedImage img = room;
        if (img == null || shown < 1) {
            // only while the picture is not there or still fading in: after that it covers all of this
            g.setPaint(new GradientPaint(0, 0, Theme.INK_2, 0, h, Theme.INK));
            g.fillRect(0, 0, w, h);
        }
        if (img == null) {
            g.dispose();
            return;
        }
        double t = Quality.roomsStill() ? 0 : (System.nanoTime() - born) / 1e9;

        // the picture covers the window, a bit bigger so it can move with the mouse
        double scale = Math.max(w / (double) img.getWidth(), h / (double) img.getHeight()) * 1.05;
        double iw = img.getWidth() * scale;
        double ih = img.getHeight() * scale;
        // where the mouse had moved the picture when it was last repainted in full (see tick):
        // a repaint of only the lanterns must put the picture in exactly the same place
        double ix = (w - iw) / 2 - (Double.isNaN(paintedX) ? mouseX * w * 0.012 : paintedX);
        double iy = (h - ih) / 2 - (Double.isNaN(paintedY) ? mouseY * h * 0.012 : paintedY);
        Graphics2D gi = (Graphics2D) g.create();
        gi.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, shown));
        // the picture is scaled once per window size, then only copied (smooth on big screens)
        gi.drawImage(scaled(img, (int) iw, (int) ih), (int) ix, (int) iy, null);

        // the lights are drawn in screen pixels, all with the same settings (see GlowAtlas)
        Graphics2D gl = View.ui.GlowAtlas.pixels(gi);
        double px = View.ui.GlowAtlas.scale(gi);
        // lanterns: a soft glow that breathes and swings a little
        for (int i = 0; i < LANTERNS.length; i++) {
            double sway = Math.sin(t * 0.9 + i * 1.7) * iw * 0.003;
            double lx = ix + LANTERNS[i][0] * iw + sway;
            double ly = iy + LANTERNS[i][1] * ih;
            float pulse = (float) (0.30 + 0.12 * Math.sin(t * 1.6 + i * 2.1));
            glow(gl, px, lx, ly, iw * 0.07, LANTERN_COLORS[i], pulse);
        }
        // the candle on the table flickers
        float flicker = (float) (0.28 + 0.10 * Math.sin(t * 11) * Math.sin(t * 7.3 + 1));
        glow(gl, px, ix + CANDLE[0] * iw, iy + CANDLE[1] * ih, iw * 0.06, CANDLE_COLOR, flicker);

        gl.dispose();
        gi.dispose();

        paintShades(g, w, h);
        g.dispose();
    }

    /**
     * Darker on the left so the title and buttons are easy to read, and a little darker at
     * the bottom, under the board. Each shade only changes in one direction, so it is a picture
     * one pixel high (or wide), made once and stretched over its part: a copy for the graphics
     * card, where filling with a gradient was worked out again for every frame.
     */
    private void paintShades(Graphics2D g, int w, int h) {
        int left = (int) Math.ceil(w * 0.48);
        int bottom = (int) (h * 0.6);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(shade(true, left), 0, 0, left, h, null);
        g.drawImage(shade(false, h - bottom), 0, bottom, w, h - bottom, null);
    }

    /** The two shades, kept for the size they were made for (see paintShades). */
    private BufferedImage leftShade;
    private BufferedImage bottomShade;

    /** The left shade, {@code size} pixels wide, or the bottom shade, {@code size} pixels high. */
    private BufferedImage shade(boolean onLeft, int size) {
        BufferedImage have = onLeft ? leftShade : bottomShade;
        int n = Math.max(1, size);
        if (have != null && (onLeft ? have.getWidth() : have.getHeight()) == n) {
            return have;
        }
        BufferedImage made = new BufferedImage(onLeft ? n : 1, onLeft ? 1 : n, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < n; i++) {
            // the same as a GradientPaint from 225 to 0 (left) or from 0 to 150 (bottom)
            double t = (i + 0.5) / n;
            int alpha = (int) Math.round(onLeft ? 225 * (1 - t) : 150 * t);
            int argb = alpha << 24 | 0x120804;
            if (onLeft) {
                made.setRGB(i, 0, argb);
            } else {
                made.setRGB(0, i, argb);
            }
        }
        if (onLeft) {
            leftShade = made;
        } else {
            bottomShade = made;
        }
        return made;
    }

    /** The room picture at the size last asked for; made again only when the window size changes. */
    private BufferedImage scaledImage;

    private BufferedImage scaled(BufferedImage img, int w, int h) {
        if (scaledImage == null || scaledImage.getWidth() != w || scaledImage.getHeight() != h) {
            scaledImage = scaleTo(img, w, h);
        }
        return scaledImage;
    }

    private static BufferedImage scaleTo(BufferedImage img, int w, int h) {
        BufferedImage out = new BufferedImage(Math.max(1, w), Math.max(1, h), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(img, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /** One soft white glow, made once and tinted per color; drawing it is much cheaper than a gradient. */
    private static final java.util.Map<Integer, BufferedImage> GLOWS = new java.util.HashMap<>();

    private static BufferedImage glowSprite(Color c) {
        return GLOWS.computeIfAbsent(c.getRGB(), k -> {
            int size = 64;
            BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setPaint(new RadialGradientPaint(new Point2D.Double(size / 2.0, size / 2.0), size / 2f,
                    new float[]{0f, 1f}, new Color[]{new Color(c.getRed(), c.getGreen(), c.getBlue(), 255),
                        new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)}));
            g.fillRect(0, 0, size, size);
            g.dispose();
            return img;
        });
    }

    private static final Color CANDLE_COLOR = new Color(0xFFB547);

    /** A soft round light of radius {@code r} around {@code cx, cy} (points), on {@code g} in screen pixels. */
    private static void glow(Graphics2D g, double px, double cx, double cy, double r, Color c, float alpha) {
        View.ui.GlowAtlas.of(glowSprite(c)).draw(g, (cx - r) * px, (cy - r) * px, r * 2 * px, r * 2 * px, alpha);
    }
}
