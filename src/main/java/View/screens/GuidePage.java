package View.screens;

import View.ui.A11yComponent;
import View.ui.Anim;
import View.ui.Theme;

import javax.accessibility.AccessibleRole;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.GraphicsConfiguration;
import java.awt.RadialGradientPaint;
import java.awt.font.TextAttribute;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * One page of the guide: the moving picture of the chapter on the left and
 * its few lines of text on the right. The step that the picture is showing
 * at the moment lights up in the text. When the chapter changes, the old
 * page slides out and the new one slides in.
 */
final class GuidePage extends A11yComponent {
    private static final int ARC = 36;

    private final Map<GuideChapter, GuideScene> scenes = new EnumMap<>(GuideChapter.class);
    private final Timer timer = new Timer(1000 / 30, e -> tick());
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

    GuidePage() {
        super(AccessibleRole.PANEL);
        setOpaque(false);
        describe();
    }

    GuideChapter chapter() {
        return chapter;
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
        chapter = next;
        this.direction = direction;
        sceneStart = System.nanoTime();
        round = 0;
        java.util.Arrays.fill(lit, 0);
        describe();
        arriving = Anim.run(560, Anim.Ease.OUT_CUBIC, v -> {
            arrived = v;
            repaint();
        }, () -> {
            leaving = null;
            // only the chapter that is open keeps its pictures
            scenes.forEach((of, scene) -> {
                if (of != chapter) {
                    scene.forget();
                }
            });
            repaint();
        });
    }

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
        if (!Anim.reducedMotion()) {
            timer.start();
        }
        repaint();
    }

    /** Stops the picture and lets go of what was drawn for it. */
    void stop() {
        running = false;
        timer.stop();
        for (GuideScene scene : scenes.values()) {
            scene.forget();
        }
        scenes.clear();
    }

    private GuideScene scene(GuideChapter of) {
        return scenes.computeIfAbsent(of, GuideScene::of);
    }

    /** Seconds into the scene; with reduced motion always the one moment that says the most. */
    private double sceneTime() {
        GuideScene scene = scene(chapter);
        if (Anim.reducedMotion() || !running) {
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
        int step = scene.step(sceneTime(), round);
        boolean textMoves = leaving != null;
        for (int i = 0; i < lit.length; i++) {
            double before = lit[i];
            lit[i] += ((i == step ? 1 : 0) - lit[i]) * 0.14;
            textMoves |= Math.abs(lit[i] - before) > 0.002;
        }
        if (textMoves) {
            repaint();
        } else {
            // only the picture moves: the text column stays as it is
            repaint(0, 0, (int) Math.round(getWidth() * 0.56) + 8, getHeight());
        }
    }

    @Override
    protected void paintComponent(Graphics g0) {
        if (Anim.reducedMotion() || !running) {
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
        Color accent = leaving == null ? chapter.accent()
                : Theme.mix(leaving.accent(), chapter.accent(), (float) Anim.clamp01(arrived * 1.4));

        // the card: dark glass with a light in the chapter's color, drawn once per size and color
        double scale = g.getTransform().getScaleX();
        BufferedImage glass = glass(w, h, sceneW, accent, scale, card);
        AffineTransform back = AffineTransform.getScaleInstance(1 / scale, 1 / scale);
        g.drawImage(glass, back, null);
        Graphics2D gc = (Graphics2D) g.create();
        gc.clip(card);

        if (leaving != null && arrived < 0.5) {
            paintPage(gc, leaving, w, h, sceneW, 1 - arrived * 2, -direction * arrived * 2 * 46, leftAt, false);
        }
        double in = leaving == null ? 1 : Anim.clamp01(arrived * 1.6 - 0.3);
        paintPage(gc, chapter, w, h, sceneW, in, leaving == null ? 0 : direction * (1 - arrived) * 46, sceneTime(), true);
        gc.dispose();

        g.setStroke(new BasicStroke(1.2f));
        g.setColor(Theme.LINE_STRONG);
        g.draw(card);
        g.dispose();
    }

    private BufferedImage glassImage;
    private String glassKey = "";

    private BufferedImage glass(int w, int h, double sceneW, Color accent, double scale, RoundRectangle2D card) {
        String key = w + "x" + h + "@" + scale + ":" + accent.getRGB();
        if (glassImage != null && key.equals(glassKey)) {
            return glassImage;
        }
        BufferedImage img = new BufferedImage(Math.max(1, (int) Math.ceil(w * scale)), Math.max(1, (int) Math.ceil(h * scale)),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Theme.quality(img.createGraphics());
        g.scale(scale, scale);
        g.setColor(new Color(5, 19, 23, 196));
        g.fill(card);
        g.clip(card);
        double r = Math.max(sceneW, h) * 0.75;
        Point2D.Double c = new Point2D.Double(sceneW * 0.5, h * 0.56);
        g.setPaint(new RadialGradientPaint(c, (float) r, new float[]{0f, 0.6f, 1f},
                new Color[]{Theme.alpha(accent, 0.20f), Theme.alpha(accent, 0.05f), Theme.alpha(accent, 0f)}));
        g.fill(new Ellipse2D.Double(c.x - r, c.y - r, r * 2, r * 2));
        g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 16), 0, h * 0.5f, new Color(255, 255, 255, 0)));
        g.fillRect(0, 0, w, h);
        // the side with the text is a little darker, so it reads well
        g.setPaint(new GradientPaint((float) (sceneW - 60), 0, new Color(4, 14, 18, 0), (float) (sceneW + 40), 0,
                new Color(4, 14, 18, 120)));
        g.fillRect((int) (sceneW - 60), 0, (int) (w - sceneW + 60), h);
        g.dispose();
        glassImage = img;
        glassKey = key;
        return img;
    }

    /**
     * Draws the picture and the text of one chapter.
     *
     * @param alpha how much of it is to be seen
     * @param shift how far it stands to the side while it slides in or out
     * @param t     seconds into the scene
     */
    private void paintPage(Graphics2D g0, GuideChapter of, int w, int h, double sceneW, double alpha, double shift,
                           double t, boolean current) {
        if (alpha <= 0.01) {
            return;
        }
        GuideScene scene = scene(of);
        Graphics2D g = (Graphics2D) g0.create();

        // the picture
        double fade = Anim.reducedMotion() || !current ? 1 : GuideArt.window(t, 0, scene.length(), 0.35);
        double k = Math.min((sceneW - 28) / GuideScene.WIDTH, (h - 36) / GuideScene.HEIGHT);
        Graphics2D gs = (Graphics2D) g.create();
        gs.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(alpha * fade)));
        gs.translate(sceneW / 2 + 8 + shift * 0.6, h / 2.0);
        gs.scale(k, k);
        scene.paint(gs, t, current ? round : leftRound, k * deviceScale());
        gs.dispose();

        paintText(g, of, sceneW + 26 + shift, w - sceneW - 26 - 44, h, alpha, current);
        g.dispose();
    }

    private double deviceScale() {
        GraphicsConfiguration gc = getGraphicsConfiguration();
        return gc == null ? 1 : gc.getDefaultTransform().getScaleX();
    }

    /** The text of a chapter, in a column that starts at x and is this wide. */
    private void paintText(Graphics2D g, GuideChapter of, double x, double width, int h, double alpha, boolean current) {
        // bigger letters in a big window; smaller ones if the text would not fit
        float k = (float) Math.max(0.85, Math.min(1.2, Math.min(width / 440.0, h / 470.0)));
        while (k > 0.7f && textHeight(g, of, width, k) > h - 30) {
            k -= 0.05f;
        }
        Font kicker = Theme.ui(700, size(13f * k)).deriveFont(Map.of(TextAttribute.TRACKING, 0.1f));
        Font headline = headlineFont(k);
        Font lead = leadFont(k);
        Font stepTitle = stepTitleFont(k);
        Font stepText = stepTextFont(k);
        FontMetrics hm = g.getFontMetrics(headline);
        FontMetrics lm = g.getFontMetrics(lead);
        FontMetrics tm = g.getFontMetrics(stepText);
        FontMetrics sm = g.getFontMetrics(stepTitle);

        double badge = 32 * k;
        double indent = badge + 14 * k;
        List<String> headLines = wrap(of.headline(), hm, width);
        List<String> leadLines = wrap(of.lead(), lm, width);
        List<List<String>> stepLines = new ArrayList<>();
        for (GuideChapter.Step step : of.steps()) {
            stepLines.add(wrap(step.text(), tm, width - indent - 12 * k));
        }
        double height = textHeight(g, of, width, k);
        double y = Math.max(22, (h - height) / 2 + 4);

        // the chapter number, very big and very faint, behind the text
        Graphics2D gn = block(g, alpha, 0, current);
        gn.setFont(Theme.display(900, size(150f * k)));
        gn.setColor(Theme.alpha(of.accent(), 0.09f));
        String number = "0" + of.number();
        gn.drawString(number, (float) (x + width - gn.getFontMetrics().stringWidth(number) + 16 * k),
                (float) (y + 96 * k));
        gn.dispose();

        Graphics2D gk = block(g, alpha, 0, current);
        gk.setFont(kicker);
        gk.setColor(Theme.mix(of.accent(), Color.WHITE, 0.2f));
        gk.drawString("CHAPTER " + of.number() + "  /  " + of.title().toUpperCase(), (float) x, (float) (y + 13 * k));
        gk.dispose();
        y += 20 * k;

        Graphics2D gh = block(g, alpha, 1, current);
        gh.setFont(headline);
        gh.setColor(Theme.CHALK);
        for (String line : headLines) {
            y += hm.getHeight() * 0.92;
            gh.drawString(line, (float) x, (float) (y - hm.getDescent() * 0.6));
        }
        gh.dispose();
        y += 12 * k;

        Graphics2D gl = block(g, alpha, 2, current);
        gl.setFont(lead);
        gl.setColor(Theme.mix(Theme.CHALK, Theme.CHALK_DIM, 0.35f));
        for (String line : leadLines) {
            y += lm.getHeight();
            gl.drawString(line, (float) x, (float) (y - lm.getDescent()));
        }
        gl.dispose();
        y += 22 * k;

        for (int i = 0; i < of.steps().size(); i++) {
            GuideChapter.Step step = of.steps().get(i);
            List<String> lines = stepLines.get(i);
            double rowH = sm.getHeight() + lines.size() * tm.getHeight() + 14 * k;
            double on = current ? lit[i] : 0;
            Graphics2D gr = block(g, alpha, 3 + i, current);
            RoundRectangle2D row = new RoundRectangle2D.Double(x - 12 * k, y - 2 * k, width + 12 * k, rowH, 20 * k, 20 * k);
            gr.setColor(Theme.alpha(of.accent(), (float) (0.13 * on)));
            gr.fill(row);
            gr.setColor(Theme.alpha(of.accent(), (float) (0.45 * on)));
            gr.setStroke(new BasicStroke(1.2f));
            gr.draw(row);

            double by = y + 6 * k;
            Ellipse2D circle = new Ellipse2D.Double(x, by, badge, badge);
            gr.setColor(Theme.mix(Theme.alpha(of.accent(), 0.2f), of.accent(), (float) on));
            gr.fill(circle);
            gr.setColor(Theme.alpha(of.accent(), 0.8f));
            gr.setStroke(new BasicStroke(1.4f));
            gr.draw(circle);
            gr.setFont(Theme.display(700, size(13f * k)));
            gr.setColor(Theme.mix(Theme.mix(of.accent(), Color.WHITE, 0.45f), Theme.INK, (float) on));
            String n = String.valueOf(i + 1);
            gr.drawString(n, (float) (x + badge / 2 - gr.getFontMetrics().stringWidth(n) / 2.0),
                    (float) (by + badge / 2 + gr.getFontMetrics().getAscent() * 0.36));

            gr.setFont(stepTitle);
            gr.setColor(Theme.CHALK);
            double ty = y + 4 * k + sm.getAscent();
            gr.drawString(step.title(), (float) (x + indent), (float) ty);
            gr.setFont(stepText);
            gr.setColor(Theme.mix(Theme.CHALK_DIM, Theme.CHALK, (float) (0.45 * on)));
            ty += sm.getDescent();
            for (String line : lines) {
                ty += tm.getHeight();
                gr.drawString(line, (float) (x + indent), (float) (ty - tm.getDescent()));
            }
            gr.dispose();
            y += rowH + 8 * k;
        }
    }

    private static Font headlineFont(float k) {
        return Theme.display(900, size(36f * k));
    }

    private static Font leadFont(float k) {
        return Theme.ui(500, size(16.5f * k));
    }

    private static Font stepTitleFont(float k) {
        return Theme.ui(700, size(16.5f * k));
    }

    private static Font stepTextFont(float k) {
        return Theme.ui(500, size(14.5f * k));
    }

    /** How high the text of a chapter is in a column of this width, with letters k times the normal size. */
    private static double textHeight(Graphics2D g, GuideChapter of, double width, float k) {
        FontMetrics hm = g.getFontMetrics(headlineFont(k));
        FontMetrics lm = g.getFontMetrics(leadFont(k));
        FontMetrics tm = g.getFontMetrics(stepTextFont(k));
        FontMetrics sm = g.getFontMetrics(stepTitleFont(k));
        double indent = 46 * k;
        double height = 20 * k + wrap(of.headline(), hm, width).size() * hm.getHeight() * 0.92 + 12 * k
                + wrap(of.lead(), lm, width).size() * lm.getHeight() + 22 * k;
        for (GuideChapter.Step step : of.steps()) {
            height += sm.getHeight() + wrap(step.text(), tm, width - indent - 12 * k).size() * tm.getHeight() + 22 * k;
        }
        return height;
    }

    /**
     * Graphics for one block of the text. While a new page comes in, its
     * blocks come one after the other, each from a little to the side.
     */
    private Graphics2D block(Graphics2D g, double alpha, int index, boolean current) {
        Graphics2D copy = (Graphics2D) g.create();
        double in = 1;
        if (current && leaving != null) {
            in = Anim.clamp01(arrived * 2.1 - 0.35 - index * 0.12);
            copy.translate(direction * (1 - in) * 22, 0);
        }
        copy.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, (float) Anim.clamp01(alpha * in)));
        return copy;
    }

    /** Font sizes in half points, so a window that is dragged bigger doesn't make hundreds of fonts. */
    private static float size(float wanted) {
        return Math.round(wanted * 2) / 2f;
    }

    /** Breaks a text into lines that fit the width. */
    static List<String> wrap(String text, FontMetrics fm, double width) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String longer = line.isEmpty() ? word : line + " " + word;
            if (fm.stringWidth(longer) > width && !line.isEmpty()) {
                lines.add(line);
                line = word;
            } else {
                line = longer;
            }
        }
        if (!line.isEmpty()) {
            lines.add(line);
        }
        return lines;
    }
}
