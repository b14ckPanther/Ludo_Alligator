package View.screens;

import View.ui.Quality;
import View.ui.Anim;
import View.ui.Theme;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The picture behind the admin sign-in screens: the game room of the Home
 * screen late at night, out of focus and dark, with the four lanterns still
 * glowing and a few fireflies. It also makes the frosted glass of the card
 * that lies on top of it.
 *
 * <p>The parts that never move are drawn once and kept as pictures, so a
 * frame only costs the glows and the fireflies. The room picture is read and
 * blurred once, in the background, and kept for the next admin screen.
 */
final class NightRoom {
    /** Where the lanterns hang in the picture (0..1 of its width and height). */
    private static final double[][] LANTERNS = {{0.4125, 0.325}, {0.939, 0.315}, {0.7055, 0.330}, {0.260, 0.300}};
    private static final Color[] LANTERN_COLORS = {
        new Color(0xFFA040), new Color(0xFFA040), new Color(0xFFB860), new Color(0xFFB860)};
    /** The candle lamp on the table. */
    private static final double[] CANDLE = {0.675, 0.715};
    /** Size of the room picture, to know where its lanterns are in the window. */
    private static final double PICTURE_W = 2048;
    private static final double PICTURE_H = 1152;
    private static final int FIREFLIES = 16;
    static final int CARD_ARC = 34;

    /** The room a little out of focus, and the room as seen through frosted glass. */
    private static volatile BufferedImage soft;
    private static volatile BufferedImage frost;
    private static boolean asked;
    private static final List<Runnable> WAITING = new ArrayList<>();

    private final Runnable repaint;
    private final Timer timer = new Timer(1000 / 30, e -> tick());
    private final long born = System.nanoTime();
    private final double[][] flies = new double[FIREFLIES][5]; // x, y, speed, phase, size
    /** How far the room picture has come in, 0 to 1. */
    private float shown;
    private boolean fading;
    /** The room and the card's glass, with the picture and without it (for the time before it is there). */
    private BufferedImage back;
    private BufferedImage plainBack;
    private BufferedImage glass;
    private BufferedImage plainGlass;
    private int keptW;
    private int keptH;
    private Rectangle keptCard;
    private double keptSharp;
    private final Runnable ready = this::pictureReady;

    NightRoom(Runnable repaint) {
        this.repaint = repaint;
        Random r = new Random(7);
        for (double[] f : flies) {
            f[0] = r.nextDouble();
            f[1] = 0.2 + r.nextDouble() * 0.75;
            f[2] = 0.005 + r.nextDouble() * 0.01;
            f[3] = r.nextDouble() * Math.PI * 2;
            f[4] = 1.4 + r.nextDouble() * 2;
        }
        if (soft != null) {
            // the picture is there already from an earlier admin screen
            shown = 1;
            fading = true;
        }
    }

    void start() {
        ask(ready);
        if (!Quality.still()) {
            timer.start();
        }
    }

    void stop() {
        timer.stop();
        synchronized (NightRoom.class) {
            WAITING.remove(ready);
        }
    }

    /** Reads the picture once, on its own thread; every screen that waits for it is told when it is there. */
    private static synchronized void ask(Runnable whenReady) {
        if (soft != null) {
            return;
        }
        WAITING.add(whenReady);
        if (asked) {
            return;
        }
        asked = true;
        Thread loader = new Thread(NightRoom::load, "night-room");
        loader.setDaemon(true);
        loader.start();
    }

    /** Reads and blurs the room now. Slow: not on the Swing thread. */
    static void preload() {
        synchronized (NightRoom.class) {
            if (asked) {
                return;
            }
            asked = true;
        }
        load();
    }

    private static void load() {
        try (InputStream in = NightRoom.class.getResourceAsStream("/damascus/gate/gate.jpg")) {
            if (in != null) {
                BufferedImage picture = ImageIO.read(in);
                BufferedImage small = scaled(picture, 800, 450);
                frost = blurred(scaled(scaled(small, 400, 225), 192, 108), 5);
                soft = blurred(small, 1);
            }
        } catch (Exception ignored) {
            // no picture: the plain dark background stays
        }
        List<Runnable> waiting;
        synchronized (NightRoom.class) {
            waiting = new ArrayList<>(WAITING);
            WAITING.clear();
        }
        if (soft != null) {
            waiting.forEach(SwingUtilities::invokeLater);
        }
    }

    private void pictureReady() {
        if (fading) {
            return;
        }
        fading = true;
        Anim.run(800, Anim.Ease.OUT_CUBIC, t -> {
            shown = (float) t;
            repaint.run();
        });
    }

    /** True once the room's picture has come in fully; from then on only the lights change. */
    boolean settled() {
        return shown >= 1;
    }

    private void tick() {
        for (double[] f : flies) {
            f[0] += f[2] * 0.12 * Math.cos(f[3]);
            f[1] -= f[2] * 0.05;
            f[3] += 0.03;
            if (f[1] < 0.12 || f[0] < -0.05 || f[0] > 1.05) {
                f[0] = Math.random();
                f[1] = 0.97;
            }
        }
        repaint.run();
    }

    /**
     * Paints the room for a window of w x h; the card's place is needed for
     * its shadow. Until the picture has come in fully, the plain dark room is
     * painted first and the room with the picture fades in over it.
     */
    void paint(Graphics2D g, int w, int h, Rectangle card) {
        if (w <= 0 || h <= 0) {
            return;
        }
        keep(g, w, h, card);
        if (!Quality.glass()) {
            // Low quality: a plain see-through card, no frosted picture behind it
            if (plainGlass == null) {
                plainGlass = glass(w, h, card, false);
            }
            g.drawImage(plainGlass, 0, 0, card.width, card.height, null);
            return;
        }
        if (shown < 1) {
            if (plainBack == null) {
                plainBack = still(w, h, card, false);
            }
            g.drawImage(plainBack, 0, 0, w, h, null);
        }
        if (shown > 0) {
            if (back == null) {
                back = still(w, h, card, true);
            }
            Graphics2D gp = (Graphics2D) g.create();
            gp.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, shown));
            gp.drawImage(back, 0, 0, w, h, null);
            gp.dispose();
            paintLights(g, w, h);
        }
        if (shown >= 1) {
            plainBack = null;
        }
    }

    /** Paints the glass of the card at (0, 0); it fades from plain dark glass to frosted glass with the picture. */
    void paintGlass(Graphics2D g, int w, int h, Rectangle card) {
        if (card.width <= 0 || card.height <= 0) {
            return;
        }
        keep(g, w, h, card);
        if (!Quality.glass()) {
            // Low quality: a plain see-through card, no frosted picture behind it
            if (plainGlass == null) {
                plainGlass = glass(w, h, card, false);
            }
            g.drawImage(plainGlass, 0, 0, card.width, card.height, null);
            return;
        }
        if (shown < 1) {
            if (plainGlass == null) {
                plainGlass = glass(w, h, card, false);
            }
            g.drawImage(plainGlass, 0, 0, card.width, card.height, null);
        }
        if (shown > 0) {
            if (glass == null) {
                glass = glass(w, h, card, true);
            }
            Graphics2D gp = (Graphics2D) g.create();
            gp.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, shown));
            gp.drawImage(glass, 0, 0, card.width, card.height, null);
            gp.dispose();
        }
        if (shown >= 1) {
            plainGlass = null;
        }
    }

    /**
     * The kept pictures fit one window size, one card place and one screen
     * sharpness; when one of these changes they are made again. They are made
     * for the sharpest screen seen so far (a Retina screen draws two pixels
     * for one), so the card's edge stays crisp there.
     */
    private void keep(Graphics2D g, int w, int h, Rectangle card) {
        double sharp = Math.max(1, Math.min(3, g.getTransform().getScaleX()));
        if (w != keptW || h != keptH || !card.equals(keptCard) || sharp > keptSharp) {
            keptW = w;
            keptH = h;
            keptCard = new Rectangle(card);
            keptSharp = Math.max(sharp, keptSharp);
            back = null;
            plainBack = null;
            glass = null;
            plainGlass = null;
        }
    }

    private BufferedImage canvas(int w, int h, int type) {
        return new BufferedImage((int) Math.ceil(w * keptSharp), (int) Math.ceil(h * keptSharp), type);
    }

    /** Everything that does not move: the dark room, the darker edges and the shadow of the card. */
    private BufferedImage still(int w, int h, Rectangle card, boolean withPicture) {
        BufferedImage img = canvas(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = Theme.quality(img.createGraphics());
        g.scale(keptSharp, keptSharp);
        g.setPaint(new GradientPaint(0, 0, Theme.INK_2, 0, h, Theme.INK));
        g.fill(new Rectangle2D.Double(0, 0, w, h));
        BufferedImage room = soft;
        if (withPicture && room != null) {
            Rectangle2D place = cover(w, h);
            g.drawImage(room, (int) place.getX(), (int) place.getY(), (int) Math.ceil(place.getWidth()),
                    (int) Math.ceil(place.getHeight()), null);
            // late at night: the room is darker and a little more blue-green than on Home
            g.setColor(new Color(22, 9, 4, 96));
            g.fill(new Rectangle2D.Double(0, 0, w, h));
        }
        // darker towards the edges, so the eye stays on the card
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w / 2.0, h * 0.46), (float) (Math.hypot(w, h) * 0.58),
                new float[]{0.32f, 1f}, new Color[]{new Color(12, 5, 2, 0), new Color(12, 5, 2, 205)}));
        g.fill(new Rectangle2D.Double(0, 0, w, h));

        // the shadow under the card: many thin layers, each a bit bigger and lighter
        for (int i = 16; i >= 1; i--) {
            double grow = i * 2.6;
            g.setColor(new Color(9, 2, 2, 9));
            g.fill(new RoundRectangle2D.Double(card.x - grow, card.y - grow + 16, card.width + grow * 2,
                    card.height + grow * 2, CARD_ARC + grow * 2, CARD_ARC + grow * 2));
        }
        g.dispose();
        return img;
    }

    /** The lanterns, the candle and the fireflies: the only things that are drawn again on every frame. */
    private void paintLights(Graphics2D g0, int w, int h) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, shown));
        double t = Quality.still() ? 0 : (System.nanoTime() - born) / 1e9;
        Rectangle2D place = cover(w, h);
        double iw = place.getWidth();
        double ih = place.getHeight();
        for (int i = 0; i < LANTERNS.length; i++) {
            double lx = place.getX() + LANTERNS[i][0] * iw + Math.sin(t * 0.9 + i * 1.7) * iw * 0.003;
            double ly = place.getY() + LANTERNS[i][1] * ih;
            float pulse = (float) (0.34 + 0.12 * Math.sin(t * 1.6 + i * 2.1));
            glow(g, lx, ly, iw * 0.075, LANTERN_COLORS[i], pulse);
        }
        float flicker = (float) (0.26 + 0.09 * Math.sin(t * 11) * Math.sin(t * 7.3 + 1));
        glow(g, place.getX() + CANDLE[0] * iw, place.getY() + CANDLE[1] * ih, iw * 0.06, new Color(0xFFB547), flicker);
        for (double[] f : Quality.low() ? new double[0][] : flies) {
            double fx = place.getX() + f[0] * iw;
            double fy = place.getY() + f[1] * ih;
            float a = (float) (0.3 + 0.7 * Math.max(0, Math.sin(t * 2.2 + f[3] * 3)));
            glow(g, fx, fy, f[4] * 5, new Color(0xFFE9A0), a * 0.45f);
            g.setColor(new Color(1f, 0.95f, 0.7f, a));
            g.fill(new Ellipse2D.Double(fx - f[4] / 2, fy - f[4] / 2, f[4], f[4]));
        }
        g.dispose();
    }

    /**
     * The glass of the card: the part of the room behind it, blurred much
     * more, under a dark tint with a light edge.
     */
    private BufferedImage glass(int w, int h, Rectangle card, boolean withPicture) {
        BufferedImage img = canvas(card.width, card.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Theme.quality(img.createGraphics());
        g.scale(keptSharp, keptSharp);
        RoundRectangle2D shape = new RoundRectangle2D.Double(0, 0, card.width, card.height, CARD_ARC, CARD_ARC);
        BufferedImage blur = frost;
        if (withPicture && blur != null) {
            Graphics2D gi = (Graphics2D) g.create();
            gi.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            Rectangle2D place = cover(w, h);
            gi.drawImage(blur, (int) place.getX() - card.x, (int) place.getY() - card.y,
                    (int) Math.ceil(place.getWidth()), (int) Math.ceil(place.getHeight()), null);
            gi.dispose();
        }
        g.setColor(new Color(30, 14, 6, withPicture ? 158 : 150));
        g.fillRect(0, 0, card.width, card.height);
        g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 32), 0, card.height * 0.7f,
                new Color(255, 255, 255, 4)));
        g.fillRect(0, 0, card.width, card.height);

        // cut the picture to the rounded shape (a clip would leave rough corners)
        BufferedImage mask = canvas(card.width, card.height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D gm = Theme.quality(mask.createGraphics());
        gm.scale(keptSharp, keptSharp);
        gm.setColor(Color.WHITE);
        gm.fill(shape);
        gm.dispose();
        Graphics2D cut = img.createGraphics();
        cut.setComposite(AlphaComposite.DstIn);
        cut.drawImage(mask, 0, 0, null);
        cut.dispose();

        // the edge of the glass catches the light at the top
        g.setStroke(new BasicStroke(1.2f));
        g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 120), 0, card.height,
                new Color(255, 255, 255, 26)));
        g.draw(new RoundRectangle2D.Double(0.6, 0.6, card.width - 1.2, card.height - 1.2, CARD_ARC - 1, CARD_ARC - 1));
        g.dispose();
        return img;
    }

    /** Where the picture goes so that it covers the whole window. */
    private static Rectangle2D cover(int w, int h) {
        double scale = Math.max(w / PICTURE_W, h / PICTURE_H);
        double iw = PICTURE_W * scale;
        double ih = PICTURE_H * scale;
        return new Rectangle2D.Double((w - iw) / 2, (h - ih) / 2, iw, ih);
    }

    private static void glow(Graphics2D g, double cx, double cy, double r, Color c, float alpha) {
        alpha = Math.max(0f, Math.min(1f, alpha));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(cx, cy), (float) r, new float[]{0f, 1f},
                new Color[]{new Color(c.getRed(), c.getGreen(), c.getBlue(), (int) (255 * alpha)),
                    new Color(c.getRed(), c.getGreen(), c.getBlue(), 0)}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
    }

    private static BufferedImage scaled(BufferedImage src, int w, int h) {
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, w, h, null);
        g.dispose();
        return out;
    }

    /** A soft blur: the mean of the pixels around, three times over, along the rows and then the columns. */
    static BufferedImage blurred(BufferedImage src, int radius) {
        int w = src.getWidth();
        int h = src.getHeight();
        int[] a = src.getRGB(0, 0, w, h, null, 0, w);
        int[] b = new int[a.length];
        for (int pass = 0; pass < 3; pass++) {
            for (int y = 0; y < h; y++) {
                boxLine(a, b, y * w, 1, w, radius);
            }
            for (int x = 0; x < w; x++) {
                boxLine(b, a, x, w, h, radius);
            }
        }
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        out.setRGB(0, 0, w, h, a, 0, w);
        return out;
    }

    /** Blurs one row or column of count pixels; pixels past the ends count as the end pixel. */
    private static void boxLine(int[] in, int[] out, int start, int step, int count, int radius) {
        int size = radius * 2 + 1;
        int red = 0;
        int green = 0;
        int blue = 0;
        for (int i = -radius; i <= radius; i++) {
            int p = in[start + Math.max(0, Math.min(count - 1, i)) * step];
            red += (p >> 16) & 0xFF;
            green += (p >> 8) & 0xFF;
            blue += p & 0xFF;
        }
        for (int i = 0; i < count; i++) {
            out[start + i * step] = 0xFF000000 | ((red / size) << 16) | ((green / size) << 8) | (blue / size);
            int leaves = in[start + Math.max(0, i - radius) * step];
            int enters = in[start + Math.min(count - 1, i + radius + 1) * step];
            red += ((enters >> 16) & 0xFF) - ((leaves >> 16) & 0xFF);
            green += ((enters >> 8) & 0xFF) - ((leaves >> 8) & 0xFF);
            blue += (enters & 0xFF) - (leaves & 0xFF);
        }
    }
}
