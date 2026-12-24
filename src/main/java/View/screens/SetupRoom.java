package View.screens;

import View.ui.Anim;
import View.ui.Theme;

import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.MultipleGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * The picture behind the Setup screen: the game room of the Home screen, out
 * of focus and darker, so the seats and the boards stand in front of it. The
 * four lanterns still glow and a few fireflies drift by.
 *
 * <p>The blurred room is made once, in the background. After that it is kept
 * as one picture in the size of the window, so a frame is only one copy.
 */
final class SetupRoom {
    /** Where the lanterns hang in the picture (0..1 of its width and height). */
    private static final double[][] LANTERNS = {{0.4125, 0.325}, {0.939, 0.315}, {0.7055, 0.330}, {0.260, 0.300}};
    private static final int[] LANTERN_COLORS = {0xFFA040, 0xFFA040, 0xFFB860, 0xFFB860};
    private static final int FIREFLY_COLOR = 0xFFE9A0;
    private static final int FIREFLIES = 16;
    /** Width of the small copy of the room that is blurred. Drawn big again, it looks out of focus. */
    private static final int SOFT_WIDTH = 512;

    /** The blurred room, shared by every Setup screen that is opened. */
    private static BufferedImage soft;
    private static BufferedImage[] glows;

    private final Runnable repaint;
    private final double[][] flies = new double[FIREFLIES][5]; // x, y, speed, phase, size
    /** The finished background in the size of the window. */
    private BufferedImage cache;
    private double cacheScale;
    /** The size that was asked for last; it differs from the picture's size while the window is resized. */
    private int wantW;
    private int wantH;
    private float shown;
    private boolean asked;
    /** Makes the background new a moment after the window stopped changing its size. */
    private final Timer settle;

    SetupRoom(Runnable repaint) {
        this.repaint = repaint;
        settle = new Timer(140, e -> {
            cache = null;
            repaint.run();
        });
        settle.setRepeats(false);
        shown = ready() == null ? 0 : 1;
        Random r = new Random(5);
        for (double[] f : flies) {
            f[0] = r.nextDouble();
            f[1] = r.nextDouble();
            f[2] = 0.008 + r.nextDouble() * 0.012;
            f[3] = r.nextDouble() * Math.PI * 2;
            f[4] = 1.6 + r.nextDouble() * 2;
        }
    }

    /** Makes the blurred room now. Slow: not on the Swing thread. */
    static void preload() {
        BufferedImage room = HomeRoom.picture();
        if (ready() == null && room != null) {
            keep(blur(room));
        }
    }

    /** Gets the blurred room ready. The first time this takes a moment, so it is done off the screen thread. */
    void start() {
        if (asked) {
            return;
        }
        asked = true;
        if (ready() != null) {
            shown = 1;
            return;
        }
        Thread maker = new Thread(() -> {
            BufferedImage room = HomeRoom.picture();
            if (room == null) {
                return;
            }
            BufferedImage made = blur(room);
            SwingUtilities.invokeLater(() -> {
                keep(made);
                cache = null;
                Anim.run(500, Anim.Ease.OUT_CUBIC, t -> {
                    shown = (float) t;
                    repaint.run();
                });
            });
        }, "setup-room");
        maker.setDaemon(true);
        maker.start();
    }

    /** Lets go of the big picture when another screen is shown. */
    void stop() {
        settle.stop();
        cache = null;
    }

    private static synchronized BufferedImage ready() {
        return soft;
    }

    private static synchronized void keep(BufferedImage made) {
        soft = made;
    }

    /** A small copy of the room with every point spread over its neighbours. */
    private static BufferedImage blur(BufferedImage room) {
        int w = SOFT_WIDTH;
        int h = Math.max(1, room.getHeight() * w / room.getWidth());
        BufferedImage small = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(room, 0, 0, w, h, null);
        g.dispose();

        int[] a = small.getRGB(0, 0, w, h, null, 0, w);
        int[] b = new int[a.length];
        for (int pass = 0; pass < 2; pass++) {
            spread(a, b, w, h, 3, true);
            spread(b, a, w, h, 3, false);
        }
        small.setRGB(0, 0, w, h, a, 0, w);
        return small;
    }

    /** One pass of a box blur along the rows or along the columns. */
    private static void spread(int[] from, int[] to, int w, int h, int radius, boolean rows) {
        int lines = rows ? h : w;
        int length = rows ? w : h;
        int step = rows ? 1 : w;
        for (int line = 0; line < lines; line++) {
            int start = rows ? line * w : line;
            for (int i = 0; i < length; i++) {
                int red = 0;
                int green = 0;
                int blue = 0;
                for (int k = -radius; k <= radius; k++) {
                    int rgb = from[start + Math.max(0, Math.min(length - 1, i + k)) * step];
                    red += (rgb >> 16) & 0xFF;
                    green += (rgb >> 8) & 0xFF;
                    blue += rgb & 0xFF;
                }
                int n = radius * 2 + 1;
                to[start + i * step] = ((red / n) << 16) | ((green / n) << 8) | (blue / n);
            }
        }
    }

    /**
     * Paints the room over the whole screen.
     *
     * @param t seconds since the screen was made, for the lanterns and fireflies; they stand still if negative
     */
    void paint(Graphics2D g0, int w, int h, double t) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double scale = Math.max(1, g.getTransform().getScaleX());
        BufferedImage room = ready();
        if (room == null || shown <= 0) {
            g.setPaint(new GradientPaint(0, 0, Theme.INK_2, 0, h, Theme.INK));
            g.fill(new Rectangle2D.Double(0, 0, w, h));
            g.dispose();
            return;
        }
        if (cache == null || cacheScale < scale) {
            cache = render(room, w, h, scale);
            cacheScale = scale;
            wantW = w;
            wantH = h;
        } else if (wantW != w || wantH != h) {
            // the window is being resized: the old picture is stretched for now and made new when the size stays
            wantW = w;
            wantH = h;
            settle.restart();
        }
        if (shown < 1) {
            g.setPaint(new GradientPaint(0, 0, Theme.INK_2, 0, h, Theme.INK));
            g.fill(new Rectangle2D.Double(0, 0, w, h));
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, shown));
        }
        g.drawImage(cache, 0, 0, w, h, null);
        if (t >= 0) {
            paintLights(g, w, h, t);
        }
        g.dispose();
    }

    /**
     * The room, darker towards the bottom and the corners, in the pixels of the screen.
     * Everything in it is soft, so it is first made small and then stretched once, which is much faster.
     */
    private static BufferedImage render(BufferedImage room, int w, int h, double scale) {
        int sw = Math.max(1, w / 2);
        int sh = Math.max(1, h / 2);
        BufferedImage small = new BufferedImage(sw, sh, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = small.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        // the picture covers the window, like on Home
        double cover = Math.max(sw / (double) room.getWidth(), sh / (double) room.getHeight()) * 1.05;
        double iw = room.getWidth() * cover;
        double ih = room.getHeight() * cover;
        g.drawImage(room, (int) ((sw - iw) / 2), (int) ((sh - ih) / 2), (int) iw, (int) ih, null);

        // night falls over the room, so text in front of it is easy to read
        g.setColor(new Color(21, 9, 4, 70));
        g.fillRect(0, 0, sw, sh);
        g.setPaint(new GradientPaint(0, sh * 0.35f, new Color(16, 7, 3, 0), 0, sh, new Color(16, 7, 3, 120)));
        g.fillRect(0, 0, sw, sh);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(sw / 2.0, sh * 0.42), (float) (Math.hypot(sw, sh) * 0.6),
                new float[]{0.4f, 1f}, new Color[]{new Color(0, 0, 0, 0), new Color(0, 0, 0, 110)},
                MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g.fillRect(0, 0, sw, sh);
        g.dispose();

        int pw = (int) Math.ceil(w * scale);
        int ph = (int) Math.ceil(h * scale);
        BufferedImage img = new BufferedImage(pw, ph, BufferedImage.TYPE_INT_RGB);
        g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(small, 0, 0, pw, ph, null);
        g.dispose();
        return img;
    }

    /** The lanterns breathe and the fireflies wander upwards. */
    private void paintLights(Graphics2D g, int w, int h, double t) {
        BufferedImage room = ready();
        double cover = Math.max(w / (double) room.getWidth(), h / (double) room.getHeight()) * 1.05;
        double iw = room.getWidth() * cover;
        double ih = room.getHeight() * cover;
        double ix = (w - iw) / 2;
        double iy = (h - ih) / 2;
        for (int i = 0; i < LANTERNS.length; i++) {
            double sway = Math.sin(t * 0.9 + i * 1.7) * iw * 0.003;
            double pulse = 0.20 + 0.09 * Math.sin(t * 1.6 + i * 2.1);
            glow(g, i, ix + LANTERNS[i][0] * iw + sway, iy + LANTERNS[i][1] * ih, iw * 0.085, pulse);
        }
        for (double[] f : flies) {
            double up = (f[1] - t * f[2] * 1.4) % 1.0;
            double fy = (up < 0 ? up + 1 : up) * h;
            double fx = (f[0] + Math.sin(t * 0.35 + f[3]) * 0.03) * w;
            double blink = Math.max(0, Math.sin(t * 1.9 + f[3] * 3));
            // they fade near the top and the bottom, so none pops in or out
            double edge = Math.min(1, Math.min(fy, h - fy) / (h * 0.12));
            glow(g, 4, fx, fy, f[4] * 5, (0.18 + 0.5 * blink) * edge);
            glow(g, 4, fx, fy, f[4] * 1.1, (0.5 + 0.5 * blink) * edge);
        }
    }

    /** A soft round light. The round pictures are made once and stretched to the size asked for. */
    private static void glow(Graphics2D g, int which, double cx, double cy, double r, double alpha) {
        if (alpha <= 0.01) {
            return;
        }
        if (glows == null) {
            glows = new BufferedImage[LANTERN_COLORS.length + 1];
            for (int i = 0; i < glows.length; i++) {
                glows[i] = makeGlow(i < LANTERN_COLORS.length ? LANTERN_COLORS[i] : FIREFLY_COLOR);
            }
        }
        Graphics2D gg = (Graphics2D) g.create();
        gg.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Math.min(1, alpha)));
        gg.drawImage(glows[which], (int) Math.round(cx - r), (int) Math.round(cy - r), (int) Math.round(r * 2),
                (int) Math.round(r * 2), null);
        gg.dispose();
    }

    private static BufferedImage makeGlow(int rgb) {
        int size = 96;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double d = Math.hypot(x - size / 2.0 + 0.5, y - size / 2.0 + 0.5) / (size / 2.0);
                double a = d >= 1 ? 0 : Math.pow(1 - d, 2.2);
                img.setRGB(x, y, ((int) Math.round(a * 255) << 24) | rgb);
            }
        }
        return img;
    }
}
