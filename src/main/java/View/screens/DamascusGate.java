package View.screens;

import Model.PlayerColor;
import Model.Scar;
import View.ui.Anim;
import View.ui.AutoGraphics;
import View.ui.FrameClock;
import View.ui.GlowAtlas;
import View.ui.Kept;
import View.ui.Quality;
import View.ui.StillFrame;
import View.ui.Theme;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.PointerInfo;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The scene of the Home screen: the gate of an old Damascus quarter at night
 * with the four players in it. Nothing in it stands still: the lanterns
 * flicker, smoke drifts out of the courtyard, sparks rise, the men breathe,
 * and the gate and the men move apart when the mouse moves, like in a film.
 *
 * <p>All of it is ready pictures that are only moved, so a frame is cheap.
 */
final class DamascusGate extends JComponent {
    /** Where every man stands in the gate picture (left, top, right, bottom, from 0 to 1). */
    private static final Map<PlayerColor, double[]> MEN = Map.of(
            PlayerColor.RED, new double[]{0.43672, 0.37917, 0.56094, 0.87778},
            PlayerColor.GREEN, new double[]{0.55000, 0.42917, 0.64687, 0.87222},
            PlayerColor.YELLOW, new double[]{0.68203, 0.42361, 0.78281, 0.87361},
            PlayerColor.BLUE, new double[]{0.78750, 0.41389, 0.88047, 0.87500});
    /** The lights: x, y, radius (from 0 to 1 of the picture's width) and strength. */
    private static final double[][] LIGHTS = {{0.4125, 0.325, 0.075, 0.75}, {0.939, 0.315, 0.075, 0.75},
            {0.260, 0.300, 0.030, 0.55}, {0.7055, 0.330, 0.045, 0.5}, {0.677, 0.518, 0.040, 0.55},
            {0.543, 0.455, 0.030, 0.5}, {0.799, 0.495, 0.030, 0.5}, {0.675, 0.715, 0.090, 0.45}};
    private static final int FLAME = 0xFFA040;
    private static final int SMOKE = 0xD8924A;
    private static final int SPARK = 0xFFD08A;
    /** The eye over the gate opens after the menu has come in. */
    private static final int EYE_MS = 1700;
    /** The picture is a little bigger than the window, so it can move. */
    private static final double ZOOM = 1.06;

    /** The pictures, read once and kept while the game runs. */
    private static final List<String> PICTURES = List.of("gate.jpg", "red.png", "green.png", "yellow.png", "blue.png");
    private static final Map<String, BufferedImage> READ = new ConcurrentHashMap<>();
    private static final Map<Integer, BufferedImage> SOFT = new ConcurrentHashMap<>();

    private final FrameClock clock = new FrameClock(this::tick);
    private final double[][] puffs = new double[22][];
    private final double[][] sparks = new double[44][];
    private final double[] step = new double[PlayerColor.values().length];
    private final Map<PlayerColor, BufferedImage> men = new EnumMap<>(PlayerColor.class);
    private BufferedImage gate;
    private BufferedImage shade;
    private long madeFor;
    private double time;
    private long last;
    private double mouseX;
    private double mouseY;
    private PlayerColor called;
    /** How far the camera has gone through the gate, 0 to 1. */
    private double entering;
    /** How far the scene has come out of the dark, 0 to 1. */
    private double shown;
    private boolean asked;
    /** The carved alligator after a hunt; null as long as it has nothing to remember. */
    private StoneEye stone;
    /** How far its eye is open, 0 to 1. */
    private double awake;
    /** One picture of the whole scene, for when it stands still. */
    private final StillFrame still = new StillFrame();

    DamascusGate() {
        setOpaque(true);
        shown = READ.keySet().containsAll(PICTURES) ? 1 : 0;
        Random r = new Random(3);
        for (int i = 0; i < puffs.length; i++) {
            puffs[i] = new double[]{r.nextDouble(), r.nextDouble(), 0.6 + r.nextDouble(), r.nextDouble() * 7};
        }
        for (int i = 0; i < sparks.length; i++) {
            sparks[i] = new double[]{r.nextDouble(), r.nextDouble(), 0.5 + r.nextDouble(), r.nextDouble() * 7};
        }
    }

    /** Reads the pictures now. Slow: not on the Swing thread. */
    static void preload() {
        PICTURES.parallelStream().forEach(DamascusGate::read);
    }

    static BufferedImage read(String name) {
        return READ.computeIfAbsent(name, n -> {
            URL url = DamascusGate.class.getResource(n.startsWith("/") ? n : "/damascus/gate/" + n);
            try {
                return ImageIO.read(url);
            } catch (IOException | IllegalArgumentException e) {
                throw new IllegalStateException("Missing picture " + n, e);
            }
        });
    }

    void remember(List<Scar> scars) {
        stone = scars.isEmpty() ? null : new StoneEye(scars);
    }

    private void wakeStone() {
        awake = Quality.roomsStill() ? 1 : 0;
        if (stone != null && awake == 0) {
            StoneEye mine = stone;
            Anim.delay(EYE_MS, () -> Anim.run(1100, Anim.Ease.IN_OUT_CUBIC, t -> {
                if (stone == mine) {
                    awake = t;
                }
            }));
        }
    }

    void start() {
        wakeStone();
        entering = 0;
        still.clear();
        last = System.nanoTime();
        if (READ.keySet().containsAll(PICTURES)) {
            shown = 1;
        } else if (!asked) {
            // Home opens at once, dark; the scene comes in when its pictures are read
            asked = true;
            Thread reader = new Thread(() -> {
                preload();
                SwingUtilities.invokeLater(() -> Anim.run(600, Anim.Ease.OUT_CUBIC, t -> {
                    shown = Math.max(0.01, t);
                    repaint();
                }));
            }, "gate-pictures");
            reader.setDaemon(true);
            reader.start();
        }
        if (!Quality.roomsStill()) {
            clock.start();
        }
        repaint();
    }

    void stop() {
        clock.stop();
    }

    /** Stops where it is; {@link #resume} goes on from there without a jump. */
    void pause() {
        clock.stop();
    }

    void resume() {
        last = System.nanoTime();
        if (!Quality.roomsStill()) {
            clock.start();
        }
    }

    /** One of the men steps forward, while a button of the menu is pointed at. Null: all go back. */
    void call(PlayerColor man) {
        called = man;
    }

    /** The camera goes through the gate, then calls done. */
    void enter(Runnable done) {
        if (Quality.roomsStill()) {
            done.run();
            return;
        }
        if (entering > 0) {
            return; // on the way already
        }
        Anim.run(520, Anim.Ease.LINEAR, t -> entering = Math.max(0.0001, t * t), done);
    }

    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        time += dt;
        // a computer without a screen has no mouse to ask for
        PointerInfo pointer = GraphicsEnvironment.isHeadless() ? null : MouseInfo.getPointerInfo();
        if (pointer != null && isShowing() && getWidth() > 0 && getHeight() > 0) {
            Point p = pointer.getLocation();
            SwingUtilities.convertPointFromScreen(p, this);
            double k = 1 - Math.exp(-dt * 3);
            mouseX += (Math.max(-1, Math.min(1, p.x * 2.0 / getWidth() - 1)) - mouseX) * k;
            mouseY += (Math.max(-1, Math.min(1, p.y * 2.0 / getHeight() - 1)) - mouseY) * k;
        }
        for (PlayerColor man : PlayerColor.values()) {
            double goal = man == called ? 1 : 0;
            step[man.ordinal()] += (goal - step[man.ordinal()]) * (1 - Math.exp(-dt * 7));
        }
        repaint();
        AutoGraphics.frame(now);
    }

    // ------------------------------------------------------------------ drawing

    @Override
    protected void paintComponent(Graphics g0) {
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) {
            return;
        }
        if (Quality.roomsStill() && shown >= 1 && entering <= 0) {
            still.paintOnCard(g0, w, h, g -> paintScene(g, w, h));
        } else {
            still.clear();
            paintScene(g0, w, h);
        }
    }

    private void paintScene(Graphics g0, int w, int h) {
        if (shown <= 0) {
            g0.setColor(Theme.INK);
            g0.fillRect(0, 0, w, h);
            return;
        }
        Graphics2D g = (Graphics2D) g0.create();
        double px = GlowAtlas.scale(g);
        prepare(w, h, px);
        g.scale(1 / px, 1 / px); // from here on in the pixels of the screen
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        double sw = w * px;
        double sh = h * px;
        if (entering > 0) {
            double z = 1 + entering * 1.5;
            g.translate(sw * 0.67, sh * 0.62);
            g.scale(z, z);
            g.translate(-sw * 0.67, -sh * 0.62);
        }
        double iw = gate.getWidth();
        double ih = gate.getHeight();
        // the camera drifts a little on its own, and follows the mouse
        double driftX = (Math.sin(time * 0.23) * 0.004 - mouseX * 0.009) * iw;
        double driftY = (Math.sin(time * 0.31 + 1) * 0.003 - mouseY * 0.007) * ih;
        double x = (sw - iw) / 2 + driftX;
        double y = (sh - ih) / 2 + driftY;
        g.drawImage(gate, AffineTransform.getTranslateInstance(x, y), null);
        paintLights(g, x, y, iw, ih);
        paintStone(g, x, y, iw);
        paintSmoke(g, x, y, iw, ih, 0, puffs.length / 2);
        for (PlayerColor man : PlayerColor.values()) {
            paintMan(g, man, x, y, iw, ih, driftX, driftY);
        }
        paintSmoke(g, x + driftX, y + driftY, iw, ih, puffs.length / 2, puffs.length);
        paintSparks(g, x + driftX * 1.6, y + driftY * 1.6, iw, ih);
        g.dispose();

        Graphics2D top = (Graphics2D) g0.create();
        top.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        top.drawImage(shade, 0, 0, w, h, null);
        double dark = Math.max(1 - shown, Math.min(1, (entering - 0.25) / 0.6));
        if (dark > 0) {
            top.setColor(Theme.alpha(Theme.INK, (float) dark));
            top.fillRect(0, 0, w, h);
        }
        top.dispose();
    }

    private void paintStone(Graphics2D g, double x, double y, double iw) {
        if (stone == null) {
            return;
        }
        double k = iw / read("gate.jpg").getWidth();
        // now and then it blinks
        double blink = time % 5.3 < 0.16 ? Math.abs(time % 5.3 / 0.08 - 1) : 1;
        double open = awake * (awake < 1 ? 1 : 0.08 + 0.92 * blink);
        Graphics2D s = (Graphics2D) g.create();
        s.translate(x, y);
        s.scale(k, k);
        stone.paint(s, awake, open, mouseX);
        s.dispose();
        light(g, FLAME, x + StoneEye.X * k, y + StoneEye.Y * k, 46 * k, 38 * k, 0.5 * open);
    }

    /** The men breathe and sway very little, and the one that is called comes a step forward. */
    private void paintMan(Graphics2D g, PlayerColor color, double x, double y, double iw, double ih,
                          double driftX, double driftY) {
        BufferedImage picture = men.get(color);
        double[] at = MEN.get(color);
        int i = color.ordinal();
        double forward = step[i];
        double breath = 1 + 0.0045 * Math.sin(time * (1.5 + i * 0.13) + i * 1.9);
        double size = 1 + 0.09 * forward;
        // the feet stay on the ground
        double footX = x + (at[0] + at[2]) / 2 * iw + driftX * (0.7 + 0.5 * forward);
        double footY = y + at[3] * ih + driftY * (0.7 + 0.5 * forward) + forward * ih * 0.022;
        if (forward > 0.02) {
            // light behind the one who steps forward, in his color
            double r = picture.getHeight() * 0.62;
            light(g, Theme.player(color).getRGB() & 0xFFFFFF, footX, footY - picture.getHeight() * 0.62, r, r, 0.42 * forward);
        }
        AffineTransform t = new AffineTransform();
        t.translate(footX, footY);
        t.shear(0.0025 * Math.sin(time * 0.7 + i * 2.3), 0);
        t.scale(size * (1 + (breath - 1) * 0.5), size * breath);
        t.translate(-picture.getWidth() / 2.0, -picture.getHeight());
        g.drawImage(picture, t, null);
    }

    private void paintLights(Graphics2D g, double x, double y, double iw, double ih) {
        for (int i = 0; i < LIGHTS.length; i++) {
            double[] l = LIGHTS[i];
            double beat = 0.62 + 0.18 * Math.sin(time * 2.3 + i * 2.1) + 0.13 * Math.sin(time * 7.9 + i * 4.7)
                    + 0.07 * Math.sin(time * 15.1 + i);
            double r = l[2] * iw * (0.9 + 0.2 * beat);
            light(g, FLAME, x + l[0] * iw, y + l[1] * ih, r, r, l[3] * beat);
        }
    }

    /** Smoke that comes out of the courtyard, low over the ground. */
    private void paintSmoke(Graphics2D g, double x, double y, double iw, double ih, int from, int to) {
        for (int i = from; i < to; i++) {
            double[] p = puffs[i];
            double life = (p[0] + time * 0.045 * p[2]) % 1;
            double wide = iw * (0.09 + 0.12 * life) * p[2];
            double cx = x + iw * (0.50 + 0.36 * p[1] + 0.03 * Math.sin(time * 0.3 + p[3]) - 0.05 * life);
            double cy = y + ih * (0.86 - 0.24 * life);
            light(g, SMOKE, cx, cy, wide, wide * 0.42, 0.26 * Math.sin(Math.PI * life));
        }
    }

    /**
     * Sparks and dust that rise through the light. Each one is a small picture that is soft already,
     * so it is copied without smoothing it again: it looks the same and takes less of the processor.
     */
    private void paintSparks(Graphics2D g0, double x, double y, double iw, double ih) {
        Graphics2D g = (Graphics2D) g0.create();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        for (double[] p : sparks) {
            double life = (p[0] + time * 0.05 * p[2]) % 1;
            double cx = x + iw * (0.36 + 0.62 * p[1] + 0.012 * Math.sin(time * 0.9 * p[2] + p[3]));
            double cy = y + ih * (0.95 - 0.85 * life);
            double blink = 0.55 + 0.45 * Math.sin(time * 3.1 * p[2] + p[3]);
            double r = iw * (0.0012 + 0.0022 * p[2]);
            light(g, SPARK, cx, cy, r, r, Math.sin(Math.PI * life) * blink);
        }
        g.dispose();
    }

    private static void light(Graphics2D g, int rgb, double cx, double cy, double rx, double ry, double alpha) {
        GlowAtlas.of(SOFT.computeIfAbsent(rgb, GlowAtlas::soft)).draw(g, cx - rx, cy - ry, rx * 2, ry * 2, alpha);
    }

    // ------------------------------------------------------------------ pictures

    /** The pictures in the size of the window, made again only when it changes. */
    private void prepare(int w, int h, double px) {
        long key = (long) (w * px) << 32 | (long) (h * px);
        if (gate != null && key == madeFor) {
            return;
        }
        madeFor = key;
        BufferedImage raw = read("gate.jpg");
        double k = Math.max(w * px / raw.getWidth(), h * px / raw.getHeight()) * ZOOM;
        gate = Kept.get("gate/" + k, () -> scaled(raw, k, BufferedImage.TYPE_INT_RGB));
        for (PlayerColor color : PlayerColor.values()) {
            men.put(color, Kept.get("gate/" + color + "/" + k,
                    () -> scaled(read(color.name().toLowerCase(Locale.ROOT) + ".png"), k, BufferedImage.TYPE_INT_ARGB_PRE)));
        }
        if (shade == null) {
            shade = shade();
        }
    }

    private static BufferedImage scaled(BufferedImage raw, double k, int type) {
        BufferedImage out = new BufferedImage((int) Math.ceil(raw.getWidth() * k), (int) Math.ceil(raw.getHeight() * k), type);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(raw, 0, 0, out.getWidth(), out.getHeight(), null);
        g.dispose();
        return out;
    }

    /** Dark on the left, where the menu is, and at the edges. Small, and stretched over the window. */
    private static BufferedImage shade() {
        int w = 240;
        int h = 150;
        BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                double u = (x + 0.5) / w;
                double v = (y + 0.5) / h;
                double left = 0.62 * Math.max(0, 1 - u / 0.46);
                double edge = 0.55 * Math.pow(Math.min(1, Math.hypot((u - 0.55) / 0.75, (v - 0.5) / 0.78)), 4);
                double a = 1 - (1 - left) * (1 - edge);
                img.setRGB(x, y, (int) Math.round(a * 255) << 24 | 0x080402);
            }
        }
        return img;
    }
}
