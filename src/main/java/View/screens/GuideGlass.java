package View.screens;

import View.ui.Theme;

import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.BooleanSupplier;

/**
 * The card behind a page of the guide: dark glass with a light in the color
 * of the chapter. The glass is drawn once per size and the light once per
 * color, and those of the chapters next to the open one are made ahead.
 */
final class GuideGlass {
    private static final int ARC = 36;

    /** What the glass depends on: the size of the page, the width of the picture and the pixels of the screen. */
    record Size(int w, int h, double sceneW, double scale) {
        RoundRectangle2D card() {
            return new RoundRectangle2D.Double(0.5, 0.5, w - 1, h - 1, ARC, ARC);
        }
    }

    private BufferedImage base;
    private Size baseSize;
    /** The light alone on a clear card (while the chapter changes), and the glass with that light. */
    private record Lit(BufferedImage light, BufferedImage glass) { }

    private final Map<Integer, Lit> lights = new HashMap<>();
    private final Runnable onNewSize;

    /** @param onNewSize called when the glass was made for a new size, so what was made ahead is gone */
    GuideGlass(Runnable onNewSize) {
        this.onNewSize = onNewSize;
    }

    /** The glass with the light of the open chapter. */
    void paint(Graphics2D g, Size size, Color accent) {
        g.drawImage(lit(size, accent).glass(), toPixels(size), null);
    }

    /** While the chapter changes: the light of the new one fades in over the old one; mix is 0 to 1. */
    void paintChange(Graphics2D g, Size size, Color from, Color to, float mix) {
        AffineTransform back = toPixels(size);
        g.drawImage(base(size), back, null);
        drawFaded(g, lit(size, from).light(), back, 1 - mix);
        drawFaded(g, lit(size, to).light(), back, mix);
    }

    private static AffineTransform toPixels(Size size) {
        return AffineTransform.getScaleInstance(1 / size.scale(), 1 / size.scale());
    }

    /** Makes the light of one color in the background, if the glass is there and the light isn't. */
    void prepare(Color accent, Executor background, BooleanSupplier wanted) {
        if (base == null || lights.containsKey(accent.getRGB())) {
            return;
        }
        BufferedImage from = base;
        Size size = baseSize;
        background.execute(() -> {
            Lit made = makeLight(from, size, accent);
            SwingUtilities.invokeLater(() -> {
                if (wanted.getAsBoolean() && size.equals(baseSize)) {
                    lights.putIfAbsent(accent.getRGB(), made);
                }
            });
        });
    }

    /** Lets go of the lights of all other colors. */
    void keepOnly(Set<Integer> colors) {
        lights.keySet().retainAll(colors);
    }

    /** Lets go of every image, when the guide is closed. */
    void forget() {
        base = null;
        baseSize = null;
        lights.clear();
    }

    private Lit lit(Size size, Color accent) {
        BufferedImage under = base(size);
        return lights.computeIfAbsent(accent.getRGB(), rgb -> makeLight(under, size, accent));
    }

    /** The light of one color, and the glass with it. Only reads the base, so it can run on any thread. */
    private static Lit makeLight(BufferedImage base, Size size, Color accent) {
        BufferedImage light = new BufferedImage(base.getWidth(), base.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(light.createGraphics());
        g.scale(size.scale(), size.scale());
        g.clip(size.card());
        double r = Math.max(size.sceneW(), size.h()) * 0.75;
        Point2D.Double c = new Point2D.Double(size.sceneW() * 0.5, size.h() * 0.56);
        g.setPaint(new RadialGradientPaint(c, (float) r, new float[]{0f, 0.6f, 1f},
                new Color[]{Theme.alpha(accent, 0.20f), Theme.alpha(accent, 0.05f), Theme.alpha(accent, 0f)}));
        g.fill(new Ellipse2D.Double(c.x - r, c.y - r, r * 2, r * 2));
        g.dispose();
        BufferedImage glass = new BufferedImage(base.getWidth(), base.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D gg = glass.createGraphics();
        gg.drawImage(base, 0, 0, null);
        gg.drawImage(light, 0, 0, null);
        gg.dispose();
        return new Lit(light, glass);
    }

    /** The dark glass of the card, without a light. */
    private BufferedImage base(Size size) {
        if (base == null || !size.equals(baseSize)) {
            lights.clear();
            base = makeBase(size);
            baseSize = size;
            onNewSize.run();
        }
        return base;
    }

    private static BufferedImage makeBase(Size size) {
        int w = size.w();
        int h = size.h();
        double sceneW = size.sceneW();
        double scale = size.scale();
        RoundRectangle2D card = size.card();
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
        return img;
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
}
