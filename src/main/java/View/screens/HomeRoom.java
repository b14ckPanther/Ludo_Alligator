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
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Random;

/**
 * The picture behind the Home screen: a game room at night with four lanterns in
 * the player colors. It moves a little with the mouse, the lanterns sway and
 * glow, the candle flickers and fireflies fly around, so the room feels alive.
 * The picture is loaded in the background, so Home opens at once.
 */
final class HomeRoom extends JComponent {
    /** Where the lanterns hang in the picture (0..1 of its width and height), red, green, yellow, blue. */
    private static final double[][] LANTERNS = {{0.438, 0.060}, {0.607, 0.093}, {0.777, 0.117}, {0.919, 0.125}};
    private static final Color[] LANTERN_COLORS = {
        new Color(0xFF5A4A), new Color(0x7BE07A), new Color(0xFFC24A), new Color(0x5AA8FF)};
    /** The candle lamp on the table. */
    private static final double[] CANDLE = {0.658, 0.555};
    private static final int FIREFLIES = 26;

    private final FrameClock timer = new FrameClock(this::tick);
    private final long born = System.nanoTime();
    private final double[][] flies = new double[FIREFLIES][5]; // x, y, speed, phase, size
    private volatile BufferedImage room;
    private double mouseX;
    private double mouseY;
    private float shown;
    private boolean loading;
    /** Who repaints when the picture changes: the room itself, or the screen that draws it (see {@link #drawnBy}). */
    private Runnable changed = this::repaint;

    HomeRoom() {
        setOpaque(true);
        Random r = new Random(11);
        for (double[] f : flies) {
            f[0] = r.nextDouble();
            f[1] = 0.25 + r.nextDouble() * 0.7;
            f[2] = 0.006 + r.nextDouble() * 0.012;
            f[3] = r.nextDouble() * Math.PI * 2;
            f[4] = 1.5 + r.nextDouble() * 2.2;
        }
    }

    /** The picture is read from the jar once and kept, so the Setup screen can use it too. */
    private static volatile BufferedImage picture;

    /** The room picture, or null if it is not in the jar. Slow the first time: call it from a background thread. */
    static synchronized BufferedImage picture() {
        if (picture == null) {
            try (InputStream in = HomeRoom.class.getResourceAsStream("/images/home-room.jpg")) {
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
            });
        });
    }

    void start() {
        // read before (by Home or another screen): show it at once
        BufferedImage kept = picture;
        if (room == null && kept != null) {
            room = kept;
            shown = 1;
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
        if (!Quality.still()) {
            timer.start();
        }
    }

    void stop() {
        still.clear();
        timer.stop();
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
        PointerInfo pointer = MouseInfo.getPointerInfo();
        if (pointer != null && isShowing()) {
            Point p = pointer.getLocation();
            SwingUtilities.convertPointFromScreen(p, this);
            double tx = Math.max(-1, Math.min(1, (p.x / (double) Math.max(1, getWidth())) * 2 - 1));
            double ty = Math.max(-1, Math.min(1, (p.y / (double) Math.max(1, getHeight())) * 2 - 1));
            mouseX += (tx - mouseX) * 0.06 * k;
            mouseY += (ty - mouseY) * 0.06 * k;
        }
        for (double[] f : flies) {
            f[0] += f[2] * 0.12 * Math.cos(f[3]) * k;
            f[1] -= f[2] * 0.05 * k;
            f[3] += 0.03 * k;
            if (f[1] < 0.15 || f[0] < -0.05 || f[0] > 1.05) {
                f[0] = Math.random();
                f[1] = 0.95;
            }
        }
        // the board in front repaints the room too; only ask again if it hasn't lately
        if (System.nanoTime() - lastPaint > 30_000_000L) {
            repaint();
        }
    }

    /** When the room was last painted, for whatever reason. */
    private long lastPaint;

    @Override
    protected void paintComponent(Graphics g0) {
        lastPaint = System.nanoTime();
        if (Quality.low() && room != null && shown >= 1) {
            // Low quality: nothing in the room moves, so it is drawn once and then copied
            still.paint(g0, getWidth(), getHeight(), this::paintRoom);
            return;
        }
        still.clear();
        paintRoom(g0);
    }

    /** Low quality keeps one picture of the room here. */
    private final View.ui.StillFrame still = new View.ui.StillFrame();

    private void paintRoom(Graphics g0) {
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        g.setPaint(new GradientPaint(0, 0, Theme.INK_2, 0, h, Theme.INK));
        g.fill(new Rectangle2D.Double(0, 0, w, h));
        BufferedImage img = room;
        if (img == null) {
            g.dispose();
            return;
        }
        double t = Quality.still() ? 0 : (System.nanoTime() - born) / 1e9;

        // the picture covers the window, a bit bigger so it can move with the mouse
        double scale = Math.max(w / (double) img.getWidth(), h / (double) img.getHeight()) * 1.05;
        double iw = img.getWidth() * scale;
        double ih = img.getHeight() * scale;
        double ix = (w - iw) / 2 - mouseX * w * 0.012;
        double iy = (h - ih) / 2 - mouseY * h * 0.012;
        Graphics2D gi = (Graphics2D) g.create();
        gi.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, shown));
        // the picture is scaled once per window size, then only copied (smooth on big screens)
        gi.drawImage(scaled(img, (int) iw, (int) ih), (int) ix, (int) iy, null);

        // lanterns: a soft glow that breathes and swings a little
        for (int i = 0; i < LANTERNS.length; i++) {
            double sway = Math.sin(t * 0.9 + i * 1.7) * iw * 0.003;
            double lx = ix + LANTERNS[i][0] * iw + sway;
            double ly = iy + LANTERNS[i][1] * ih;
            float pulse = (float) (0.30 + 0.12 * Math.sin(t * 1.6 + i * 2.1));
            glow(gi, lx, ly, iw * 0.07, LANTERN_COLORS[i], pulse);
        }
        // the candle on the table flickers
        float flicker = (float) (0.28 + 0.10 * Math.sin(t * 11) * Math.sin(t * 7.3 + 1));
        glow(gi, ix + CANDLE[0] * iw, iy + CANDLE[1] * ih, iw * 0.06, new Color(0xFFB547), flicker);

        // fireflies (not in Low quality)
        for (double[] f : Quality.low() ? new double[0][] : flies) {
            double fx = ix + f[0] * iw;
            double fy = iy + f[1] * ih;
            float a = (float) (0.35 + 0.65 * Math.max(0, Math.sin(t * 2.2 + f[3] * 3)));
            glow(gi, fx, fy, f[4] * 5, new Color(0xFFE9A0), a * 0.5f);
            gi.setColor(new Color(1f, 0.95f, 0.7f, a));
            gi.fill(new Ellipse2D.Double(fx - f[4] / 2, fy - f[4] / 2, f[4], f[4]));
        }
        gi.dispose();

        // darker on the left so the title and buttons are easy to read
        g.setPaint(new GradientPaint(0, 0, new Color(4, 14, 18, 225), (float) (w * 0.48), 0, new Color(4, 14, 18, 0)));
        g.fill(new Rectangle2D.Double(0, 0, w * 0.48, h));
        // and a little darker at the bottom, under the board
        g.setPaint(new GradientPaint(0, (float) (h * 0.6), new Color(4, 14, 18, 0), 0, h, new Color(4, 14, 18, 150)));
        g.fill(new Rectangle2D.Double(0, h * 0.6, w, h * 0.4));
        g.dispose();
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

    private static void glow(Graphics2D g, double cx, double cy, double r, Color c, float alpha) {
        alpha = Math.max(0f, Math.min(1f, alpha));
        if (alpha <= 0.01f || r < 0.5) {
            return;
        }
        Graphics2D gg = (Graphics2D) g.create();
        gg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER,
                alpha * (g.getComposite() instanceof AlphaComposite a ? a.getAlpha() : 1f)));
        gg.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        gg.drawImage(glowSprite(c), (int) (cx - r), (int) (cy - r), (int) (r * 2), (int) (r * 2), null);
        gg.dispose();
    }
}
