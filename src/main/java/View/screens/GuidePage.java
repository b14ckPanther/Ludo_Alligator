package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.FrameClock;
import View.ui.Quality;
import View.ui.Theme;
import View.ui.Words;

import javax.accessibility.AccessibleRole;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * One page of the guide: the moving picture of the chapter on the left and
 * its few lines of text on the right. The step that the picture is showing
 * at the moment lights up in the text. When the chapter changes, the old
 * page slides out and the new one slides in.
 */
final class GuidePage extends A11yComponent {
    private final Map<GuideChapter, GuideScene> scenes = new EnumMap<>(GuideChapter.class);
    private final FrameClock timer = new FrameClock(this::tick);
    private GuideChapter chapter = GuideChapter.GOAL;
    private GuideChapter leaving;
    /** The moment of its picture at which the old chapter was left; it stays like that while it slides out. */
    private double leftAt;
    private int leftRound;
    private int direction = 1;
    /** 0 right after the chapter changed, 1 when the new page is in its place. */
    private double arrived = 1;
    private Anim.Tween arriving;
    private long sceneStart = System.nanoTime();
    private int round;
    private boolean running;
    /** How bright each of the three steps is at the moment (0 to 1). */
    private final double[] lit = new double[3];
    /** The text of the open chapter and of the one leaving, laid out and drawn once. */
    private GuideText text;
    private GuideText leavingText;
    /** The picture of the chapter that leaves, as it was when it was left. */
    private BufferedImage leavingScene;
    private String leavingSceneKey = "";

    GuidePage() {
        super(AccessibleRole.PANEL);
        setOpaque(false);
        describe();
    }

    GuideChapter chapter() {
        return chapter;
    }

    /** Paints what is behind the page, in the page's coordinates. */
    private Consumer<Graphics2D> behind;

    /**
     * Gives the page what is behind it. The page then paints it itself and
     * is opaque, so a frame of the picture doesn't make Swing paint the
     * whole window behind it again.
     */
    void behind(Consumer<Graphics2D> painter) {
        behind = painter;
        setOpaque(painter != null);
    }

    /**
     * True when the pictures stand still at their best moment: with reduced
     * motion, and with Low graphics. The page change is then short too (the
     * animations are made shorter by {@link Quality}).
     */
    private static boolean still() {
        return Quality.still();
    }

    /** Turns to a chapter; direction is 1 when going forward and -1 when going back. */
    void show(GuideChapter next, int direction) {
        if (next == chapter) {
            return;
        }
        if (arriving != null) {
            arriving.cancel();
        }
        leftAt = sceneTime();
        leftRound = round;
        leaving = chapter;
        leavingText = text;
        leavingScene = null;
        leavingSceneKey = "";
        chapter = next;
        this.direction = direction;
        sceneStart = System.nanoTime();
        round = 0;
        Arrays.fill(lit, 0);
        describe();
        arriving = Anim.run(560, Anim.Ease.OUT_CUBIC, v -> {
            arrived = v;
            if (!timer.isRunning()) {
                repaint(); // otherwise the next frame of the clock paints it
            }
        }, () -> {
            leaving = null;
            leavingText = null;
            leavingScene = null;
            settle();
            repaint();
        });
    }

    /**
     * After a page change: only the open chapter and the ones next to it keep
     * their pictures, and those next to it are made ready in the background,
     * so the next page change doesn't have to draw them first.
     */
    private void settle() {
        int at = chapter.ordinal();
        scenes.entrySet().removeIf(e -> {
            boolean far = Math.abs(e.getKey().ordinal() - at) > 1;
            if (far) {
                e.getValue().forget();
            }
            return far;
        });
        texts.keySet().removeIf(of -> Math.abs(of.ordinal() - at) > 1);
        Set<Integer> colors = new HashSet<>();
        for (GuideChapter of : GuideChapter.values()) {
            if (Math.abs(of.ordinal() - at) <= 1) {
                colors.add(of.accent().getRGB());
            }
        }
        glass.keepOnly(colors);
        prepare();
    }

    /** What the chapters next to the open one need, made in the background. */
    private final Map<GuideChapter, GuideText> texts = new EnumMap<>(GuideChapter.class);
    private int preparing;
    /** The first paint makes the glass; what is next to it is made after that. */
    private boolean prepareAfterPaint;
    /** A new size: what was made ready for the chapters next to this one is made again. */
    private final GuideGlass glass = new GuideGlass(() -> prepareAfterPaint = true);

    private void prepare() {
        int h = getHeight();
        if (!running || getWidth() <= 0 || h <= 0) {
            return;
        }
        double device = deviceScale();
        Columns at = new Columns(getWidth());
        int ticket = ++preparing;
        for (int d : new int[]{1, -1}) {
            int i = chapter.ordinal() + d;
            if (i < 0 || i >= GuideChapter.values().length) {
                continue;
            }
            GuideChapter of = GuideChapter.values()[i];
            glass.prepare(of.accent(), PREPARER, () -> ticket == preparing);
            boolean needScene = !scenes.containsKey(of);
            GuideText known = texts.get(of);
            boolean needText = known == null || !known.fits(of, at.textX(), at.textW(), h, device);
            if (needScene || needText) {
                PREPARER.execute(() -> {
                    GuideScene scene = needScene ? warmScene(of, sceneScale(at.sceneW(), h), device) : null;
                    GuideText words = needText ? new GuideText(of, at.textX(), at.textW(), h, device).warm() : null;
                    SwingUtilities.invokeLater(() -> keep(of, scene, words, ticket));
                });
            }
        }
    }

    /** A new scene, drawn where nobody sees it: a few moments, so every still part it has is made. */
    private static GuideScene warmScene(GuideChapter of, double k, double device) {
        GuideScene scene = GuideScene.of(of);
        BufferedImage scratch = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(scratch.createGraphics());
        g.scale(device * k, device * k);
        for (double t = 0; t < scene.length(); t += 0.5) {
            scene.paint(g, t, 0, k * device);
        }
        g.dispose();
        return scene;
    }

    /** Keeps what was made in the background, unless the page has moved on since then. */
    private void keep(GuideChapter of, GuideScene scene, GuideText words, int ticket) {
        if (ticket != preparing || !running) {
            return;
        }
        if (scene != null) {
            scenes.putIfAbsent(of, scene);
        }
        if (words != null) {
            texts.put(of, words);
        }
    }

    private static final ExecutorService PREPARER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "guide-prepare");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private void describe() {
        getAccessibleContext().setAccessibleName(Words.say("Chapter " + chapter.number() + " of " + GuideChapter.values().length
                + ": " + chapter.title()));
        getAccessibleContext().setAccessibleDescription(chapter.spoken());
    }

    /** Starts the picture from its beginning. */
    void start() {
        running = true;
        sceneStart = System.nanoTime();
        round = 0;
        if (!still()) {
            timer.start();
        }
        repaint();
        prepareAfterPaint = true;
    }

    /** Stops the picture and lets go of what was drawn for it. */
    void stop() {
        running = false;
        timer.stop();
        for (GuideScene scene : scenes.values()) {
            scene.forget();
        }
        scenes.clear();
        texts.clear();
        preparing++;
        text = null;
        leavingText = null;
        leavingScene = null;
        glass.forget();
    }

    private GuideScene scene(GuideChapter of) {
        return scenes.computeIfAbsent(of, GuideScene::of);
    }

    /** Seconds into the scene; with reduced motion always the one moment that says the most. */
    private double sceneTime() {
        GuideScene scene = scene(chapter);
        if (still() || !running) {
            return scene.poster();
        }
        return Math.min(scene.length(), (System.nanoTime() - sceneStart) / 1e9);
    }

    private void tick() {
        if (!isDisplayable()) {
            timer.stop();
            return;
        }
        GuideScene scene = scene(chapter);
        if ((System.nanoTime() - sceneStart) / 1e9 >= scene.length()) {
            sceneStart = System.nanoTime();
            round++;
        }
        if (leaving != null) {
            repaint();
            return;
        }
        // only the box of the picture moves, and a step of the text while its light comes or goes
        repaint(sceneBox());
        int step = scene.step(sceneTime(), round);
        for (int i = 0; i < lit.length; i++) {
            double target = i == step ? 1 : 0;
            double before = lit[i];
            lit[i] += (target - lit[i]) * 0.14;
            if (Math.abs(target - lit[i]) < 0.01) {
                lit[i] = target;
            }
            if (lit[i] != before && text != null && GuideText.STEPS_FROM + i < text.blocks()) {
                repaint(text.bounds(GuideText.STEPS_FROM + i).getBounds());
            }
        }
    }

    /** Where the picture draws in the page, with a little room round it. */
    private Rectangle sceneBox() {
        int w = getWidth();
        int h = getHeight();
        double sceneW = Math.round(w * 0.56);
        double k = sceneScale(sceneW, h);
        double cx = sceneW / 2 + 8;
        Rectangle2D reach = scene(chapter).reach();
        Rectangle box = new Rectangle((int) Math.floor(cx + reach.getMinX() * k) - 6,
                (int) Math.floor(h / 2.0 + reach.getMinY() * k) - 6,
                (int) Math.ceil(reach.getWidth() * k) + 12, (int) Math.ceil(reach.getHeight() * k) + 12);
        return box.intersection(new Rectangle(0, 0, w, h));
    }

    private static double sceneScale(double sceneW, int h) {
        return Math.min((sceneW - 28) / GuideScene.WIDTH, (h - 36) / GuideScene.HEIGHT);
    }

    /** The picture on the left and the text on the right of it, for a page this wide. */
    private record Columns(double sceneW, double textX, double textW) {
        Columns(int w) {
            this(Math.round(w * 0.56), Math.round(w * 0.56) + 26, w - Math.round(w * 0.56) - 26 - 44);
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (still() || !running) {
            // a still picture: the step it shows is simply lit
            int step = scene(chapter).step(sceneTime(), round);
            for (int i = 0; i < lit.length; i++) {
                lit[i] = i == step ? 1 : 0;
            }
        }
        Graphics2D g = Theme.quality(g0);
        int w = getWidth();
        int h = getHeight();
        Columns at = new Columns(w);
        double scale = g.getTransform().getScaleX();
        if (behind != null) {
            Graphics2D gb = (Graphics2D) g0.create();
            behind.accept(gb);
            gb.dispose();
        }
        layOutText(at, h, scale);
        GuideGlass.Size size = new GuideGlass.Size(w, h, at.sceneW(), scale);
        if (leaving == null) {
            glass.paint(g, size, chapter.accent());
        } else {
            glass.paintChange(g, size, leaving.accent(), chapter.accent(), (float) Anim.clamp01(arrived * 1.4));
        }
        // a straight clip: a round one would make every picture below go the slow way
        Graphics2D gc = (Graphics2D) g.create();
        gc.clipRect(1, 1, w - 2, h - 2);
        if (leaving != null && arrived < 0.5) {
            paintLeavingPage(gc, w, h, at.sceneW());
        }
        paintOpenPage(gc, h, at.sceneW());
        gc.dispose();
        g.dispose();
        if (prepareAfterPaint) {
            prepareAfterPaint = false;
            SwingUtilities.invokeLater(this::prepare);
        }
    }

    /** Lays the text out again when the chapter, the size or the screen is another one. */
    private void layOutText(Columns at, int h, double scale) {
        if (text == null || !text.fits(chapter, at.textX(), at.textW(), h, scale)) {
            GuideText ready = texts.remove(chapter);
            text = ready != null && ready.fits(chapter, at.textX(), at.textW(), h, scale) ? ready
                    : new GuideText(chapter, at.textX(), at.textW(), h, scale);
        }
        if (leaving != null && (leavingText == null || !leavingText.fits(leaving, at.textX(), at.textW(), h, scale))) {
            leavingText = new GuideText(leaving, at.textX(), at.textW(), h, scale);
        }
    }

    /** The old page: a picture of it slides out. */
    private void paintLeavingPage(Graphics2D g, int w, int h, double sceneW) {
        double alpha = 1 - arrived * 2;
        double shift = -direction * arrived * 2 * 46;
        paintLeavingScene(g, w, h, sceneW, alpha, shift);
        Graphics2D gt = GuideText.faded(g, alpha);
        for (int b = 0; b < leavingText.blocks(); b++) {
            leavingText.paint(gt, b, 0, shift);
        }
        gt.dispose();
    }

    /** The open page; while it comes in, its blocks come one after the other, each from a little to the side. */
    private void paintOpenPage(Graphics2D g, int h, double sceneW) {
        double in = leaving == null ? 1 : Anim.clamp01(arrived * 1.6 - 0.3);
        double shift = leaving == null ? 0 : direction * (1 - arrived) * 46;
        paintScene(g, h, sceneW, in, shift);
        for (int b = 0; b < text.blocks(); b++) {
            double blockIn = leaving == null ? 1 : Anim.clamp01(arrived * 2.1 - 0.35 - b * 0.12);
            if (in * blockIn <= 0.01) {
                continue;
            }
            Graphics2D gt = blockIn * in < 1 ? GuideText.faded(g, in * blockIn) : g;
            double on = b >= GuideText.STEPS_FROM ? lit[b - GuideText.STEPS_FROM] : 0;
            text.paint(gt, b, on, shift + direction * (1 - blockIn) * 22);
            if (gt != g) {
                gt.dispose();
            }
        }
    }

    /** Makes the glass, the light behind it and the still parts of the scene before the page is seen. */
    void ahead(Graphics2D g) {
        paintComponent(g);
        Graphics2D gs = (Graphics2D) g.create();
        double k = sceneScale(Math.round(getWidth() * 0.56), getHeight());
        gs.scale(k, k);
        scene(chapter).paint(gs, 0, round, k * deviceScale());
        gs.dispose();
    }

    /** The moving picture of the open chapter. */
    private void paintScene(Graphics2D g, int h, double sceneW, double alpha, double shift) {
        Rectangle clip = g.getClipBounds();
        Rectangle box = sceneBox();
        box.translate((int) Math.round(shift * 0.6), 0);
        if (alpha <= 0.01 || clip != null && !clip.intersects(box)) {
            return;
        }
        GuideScene scene = scene(chapter);
        double t = sceneTime();
        double fade = still() ? 1 : GuideArt.window(t, 0, scene.length(), 0.35);
        double k = sceneScale(sceneW, h);
        Graphics2D gs = (Graphics2D) g.create();
        float seen = (float) Anim.clamp01(alpha * fade);
        if (seen < 1) {
            gs.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, seen));
        }
        gs.translate(sceneW / 2 + 8 + shift * 0.6, h / 2.0);
        gs.scale(k, k);
        scene.paint(gs, t, round, k * deviceScale());
        gs.dispose();
    }

    /**
     * The picture of the chapter that leaves: it stands still at the moment
     * it was left, so it is drawn once and then only moved and faded.
     */
    private void paintLeavingScene(Graphics2D g, int w, int h, double sceneW, double alpha, double shift) {
        if (alpha <= 0.01) {
            return;
        }
        double scale = g.getTransform().getScaleX();
        double k = sceneScale(sceneW, h);
        Rectangle2D reach = scene(leaving).reach();
        double bw = reach.getWidth() * k;
        double bh = reach.getHeight() * k;
        String key = w + "x" + h + "@" + scale;
        if (leavingScene == null || !key.equals(leavingSceneKey)) {
            leavingScene = new BufferedImage(Math.max(1, (int) Math.ceil(bw * scale)), Math.max(1, (int) Math.ceil(bh * scale)),
                    BufferedImage.TYPE_INT_ARGB_PRE);
            Graphics2D raw = leavingScene.createGraphics();
            Graphics2D gi = Theme.quality(raw);
            gi.scale(scale, scale);
            gi.translate(-reach.getMinX() * k, -reach.getMinY() * k);
            gi.scale(k, k);
            scene(leaving).paint(gi, leftAt, leftRound, k * scale);
            gi.dispose();
            raw.dispose();
            leavingSceneKey = key;
        }
        AffineTransform put = AffineTransform.getTranslateInstance(sceneW / 2 + 8 + shift * 0.6 + reach.getMinX() * k,
                h / 2.0 + reach.getMinY() * k);
        put.scale(1 / scale, 1 / scale);
        Graphics2D gl = GuideText.faded(g, alpha);
        AffineTransform device = gl.getTransform();
        device.concatenate(put);
        gl.setTransform(new AffineTransform());
        gl.drawImage(leavingScene, (int) Math.round(device.getTranslateX()), (int) Math.round(device.getTranslateY()), null);
        gl.dispose();
    }

    private double deviceScale() {
        GraphicsConfiguration gc = getGraphicsConfiguration();
        return gc == null ? 1 : gc.getDefaultTransform().getScaleX();
    }
}
