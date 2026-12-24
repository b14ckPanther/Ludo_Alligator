package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.FrameClock;
import View.ui.Quality;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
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
    private static final int ARC = 36;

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
        java.util.Arrays.fill(lit, 0);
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
        keepLights();
        prepare();
    }

    /** What the chapters next to the open one need, made in the background. */
    private final Map<GuideChapter, GuideText> texts = new EnumMap<>(GuideChapter.class);
    private int preparing;
    /** The first paint makes the glass; what is next to it is made after that. */
    private boolean prepareAfterPaint;

    private void prepare() {
        int w = getWidth();
        int h = getHeight();
        if (!running || w <= 0 || h <= 0) {
            return;
        }
        double device = deviceScale();
        double sceneW = Math.round(w * 0.56);
        double k = sceneScale(sceneW, h);
        double textX = sceneW + 26;
        double textW = w - sceneW - 26 - 44;
        int ticket = ++preparing;
        for (int d : new int[]{1, -1}) {
            int i = chapter.ordinal() + d;
            if (i < 0 || i >= GuideChapter.values().length) {
                continue;
            }
            GuideChapter of = GuideChapter.values()[i];
            BufferedImage base = glassBase;
            String baseKey = glassBaseKey;
            if (base != null && !lights.containsKey(of.accent().getRGB())) {
                RoundRectangle2D card = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, ARC, ARC);
                PREPARER.execute(() -> {
                    BufferedImage[] made = makeLight(base, w, h, sceneW, of.accent(), device, card);
                    SwingUtilities.invokeLater(() -> {
                        if (ticket == preparing && baseKey.equals(glassBaseKey)) {
                            lights.putIfAbsent(of.accent().getRGB(), made);
                        }
                    });
                });
            }
            boolean needScene = !scenes.containsKey(of);
            GuideText known = texts.get(of);
            boolean needText = known == null || !known.fits(of, textX, textW, h, device);
            if (!needScene && !needText) {
                continue;
            }
            PREPARER.execute(() -> {
                GuideScene scene = null;
                if (needScene) {
                    // a new scene, drawn once where nobody sees it: its still pictures are made
                    scene = GuideScene.of(of);
                    BufferedImage scratch = new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB_PRE);
                    Graphics2D g = Theme.quality(scratch.createGraphics());
                    g.scale(device * k, device * k);
                    // a few moments, so every still part it has is made
                    for (double t = 0; t < scene.length(); t += 0.5) {
                        scene.paint(g, t, 0, k * device);
                    }
                    g.dispose();
                }
                GuideText text = needText ? new GuideText(of, textX, textW, h, device).warm() : null;
                GuideScene made = scene;
                SwingUtilities.invokeLater(() -> {
                    if (ticket != preparing || !running) {
                        return;
                    }
                    if (made != null) {
                        scenes.putIfAbsent(of, made);
                    }
                    if (text != null) {
                        texts.put(of, text);
                    }
                });
            });
        }
    }

    private static final ExecutorService PREPARER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "guide-prepare");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private void describe() {
        getAccessibleContext().setAccessibleName("Chapter " + chapter.number() + " of " + GuideChapter.values().length
                + ": " + chapter.title());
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
        glassBase = null;
        glassBaseKey = "";
        lights.clear();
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
        RoundRectangle2D card = new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, ARC, ARC);
        double sceneW = Math.round(w * 0.56);
        double scale = g.getTransform().getScaleX();
        if (behind != null) {
            Graphics2D gb = (Graphics2D) g0.create();
            behind.accept(gb);
            gb.dispose();
        }
        double textX = sceneW + 26;
        double textW = w - sceneW - 26 - 44;
        if (text == null || !text.fits(chapter, textX, textW, h, scale)) {
            GuideText ready = texts.remove(chapter);
            text = ready != null && ready.fits(chapter, textX, textW, h, scale) ? ready
                    : new GuideText(chapter, textX, textW, h, scale);
        }
        if (leaving != null && (leavingText == null || !leavingText.fits(leaving, textX, textW, h, scale))) {
            leavingText = new GuideText(leaving, textX, textW, h, scale);
        }

        // the card: dark glass with a light in the chapter's color, drawn once per size and color;
        // while the chapter changes, the light of the new one fades in over the old one
        AffineTransform back = AffineTransform.getScaleInstance(1 / scale, 1 / scale);
        if (leaving == null) {
            g.drawImage(glass(w, h, sceneW, chapter.accent(), scale, card), back, null);
        } else {
            float mix = (float) Anim.clamp01(arrived * 1.4);
            g.drawImage(glassBase(w, h, sceneW, scale, card), back, null);
            drawFaded(g, lightOf(w, h, sceneW, leaving.accent(), scale, card), back, 1 - mix);
            drawFaded(g, lightOf(w, h, sceneW, chapter.accent(), scale, card), back, mix);
        }
        // a straight clip: a round one would make every picture below go the slow way
        Graphics2D gc = (Graphics2D) g.create();
        gc.clipRect(1, 1, w - 2, h - 2);

        if (leaving != null && arrived < 0.5) {
            // the old page: a picture of it slides out
            double alpha = 1 - arrived * 2;
            double shift = -direction * arrived * 2 * 46;
            paintLeavingScene(gc, w, h, sceneW, alpha, shift);
            Graphics2D gt = GuideText.faded(gc, alpha);
            for (int b = 0; b < leavingText.blocks(); b++) {
                leavingText.paint(gt, b, 0, shift);
            }
            gt.dispose();
        }
        double in = leaving == null ? 1 : Anim.clamp01(arrived * 1.6 - 0.3);
        double shift = leaving == null ? 0 : direction * (1 - arrived) * 46;
        paintScene(gc, h, sceneW, in, shift);
        for (int b = 0; b < text.blocks(); b++) {
            // while a new page comes in, its blocks come one after the other, each from a little to the side
            double blockIn = leaving == null ? 1 : Anim.clamp01(arrived * 2.1 - 0.35 - b * 0.12);
            if (in * blockIn <= 0.01) {
                continue;
            }
            Graphics2D gt = blockIn * in < 1 ? GuideText.faded(gc, in * blockIn) : gc;
            double on = b >= GuideText.STEPS_FROM ? lit[b - GuideText.STEPS_FROM] : 0;
            text.paint(gt, b, on, shift + direction * (1 - blockIn) * 22);
            if (gt != gc) {
                gt.dispose();
            }
        }
        gc.dispose();
        g.dispose();
        if (prepareAfterPaint) {
            prepareAfterPaint = false;
            SwingUtilities.invokeLater(this::prepare);
        }
    }

    private static void drawFaded(Graphics2D g, BufferedImage image, AffineTransform at, float alpha) {
        if (alpha <= 0.004f) {
            return;
        }
        Graphics2D gf = (Graphics2D) g.create();
        if (alpha < 1) {
            gf.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha));
        }
        gf.drawImage(image, at, null);
        gf.dispose();
    }

    /** The moving picture of the open chapter. */
    /** Makes the glass, the light behind it and the still parts of the scene before the page is seen. */
    void ahead(Graphics2D g) {
        paintComponent(g);
        Graphics2D gs = (Graphics2D) g.create();
        double k = sceneScale(Math.round(getWidth() * 0.56), getHeight());
        gs.scale(k, k);
        scene(chapter).paint(gs, 0, round, k * deviceScale());
        gs.dispose();
    }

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

    private BufferedImage glassBase;
    private String glassBaseKey = "";
    /**
     * Per chapter color: the light alone on a clear card (for the moment the
     * chapter changes) and the glass with that light (while it is open). Both
     * are made in the background for the chapters next to the open one.
     */
    private final Map<Integer, BufferedImage[]> lights = new HashMap<>();

    /** The glass with the light of one color: what is seen while a chapter is open. */
    private BufferedImage glass(int w, int h, double sceneW, Color accent, double scale, RoundRectangle2D card) {
        return lit(w, h, sceneW, accent, scale, card)[1];
    }

    /** The light of one color alone. */
    private BufferedImage lightOf(int w, int h, double sceneW, Color accent, double scale, RoundRectangle2D card) {
        return lit(w, h, sceneW, accent, scale, card)[0];
    }

    private BufferedImage[] lit(int w, int h, double sceneW, Color accent, double scale, RoundRectangle2D card) {
        BufferedImage base = glassBase(w, h, sceneW, scale, card);
        return lights.computeIfAbsent(accent.getRGB(), rgb -> makeLight(base, w, h, sceneW, accent, scale, card));
    }

    /** Only the colors of the open chapter, the one leaving and those next to the open one are kept. */
    private void keepLights() {
        java.util.Set<Integer> keep = new java.util.HashSet<>();
        int at = chapter.ordinal();
        for (GuideChapter of : GuideChapter.values()) {
            if (Math.abs(of.ordinal() - at) <= 1 || of == leaving) {
                keep.add(of.accent().getRGB());
            }
        }
        lights.keySet().retainAll(keep);
    }

    /** The light of one color, and the glass with it. Only reads the base, so it can run on any thread. */
    private static BufferedImage[] makeLight(BufferedImage base, int w, int h, double sceneW, Color accent, double scale,
                                             RoundRectangle2D card) {
        BufferedImage light = new BufferedImage(base.getWidth(), base.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(light.createGraphics());
        g.scale(scale, scale);
        g.clip(card);
        double r = Math.max(sceneW, h) * 0.75;
        Point2D.Double c = new Point2D.Double(sceneW * 0.5, h * 0.56);
        g.setPaint(new RadialGradientPaint(c, (float) r, new float[]{0f, 0.6f, 1f},
                new Color[]{Theme.alpha(accent, 0.20f), Theme.alpha(accent, 0.05f), Theme.alpha(accent, 0f)}));
        g.fill(new Ellipse2D.Double(c.x - r, c.y - r, r * 2, r * 2));
        g.dispose();
        BufferedImage glass = new BufferedImage(base.getWidth(), base.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D gg = glass.createGraphics();
        gg.drawImage(base, 0, 0, null);
        gg.drawImage(light, 0, 0, null);
        gg.dispose();
        return new BufferedImage[]{light, glass};
    }

    /** The dark glass of the card, without a light. */
    private BufferedImage glassBase(int w, int h, double sceneW, double scale, RoundRectangle2D card) {
        String key = w + "x" + h + "@" + scale;
        if (glassBase != null && key.equals(glassBaseKey)) {
            return glassBase;
        }
        // a new size: what was made ready for the chapters next to this one is made again
        lights.clear();
        prepareAfterPaint = true;
        BufferedImage img = new BufferedImage(Math.max(1, (int) Math.ceil(w * scale)), Math.max(1, (int) Math.ceil(h * scale)),
                BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(img.createGraphics());
        g.scale(scale, scale);
        g.setColor(new Color(23, 11, 5, 196));
        g.fill(card);
        g.clip(card);
        g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 16), 0, h * 0.5f, new Color(255, 255, 255, 0)));
        g.fillRect(0, 0, w, h);
        // the side with the text is a little darker, so it reads well
        g.setPaint(new GradientPaint((float) (sceneW - 60), 0, new Color(18, 8, 4, 0), (float) (sceneW + 40), 0,
                new Color(18, 8, 4, 120)));
        g.fillRect((int) (sceneW - 60), 0, (int) (w - sceneW + 60), h);
        g.setClip(null);
        g.setStroke(new BasicStroke(1.2f));
        g.setColor(Theme.LINE_STRONG);
        g.draw(card);
        g.dispose();
        glassBase = img;
        glassBaseKey = key;
        return img;
    }

    private double deviceScale() {
        GraphicsConfiguration gc = getGraphicsConfiguration();
        return gc == null ? 1 : gc.getDefaultTransform().getScaleX();
    }
}
