package View.game;

import View.ui.GlowAtlas;
import View.ui.Theme;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Composite;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Soft light as a stretched picture: much cheaper than a gradient in every frame. */
final class SoftLight {
    private static final Map<Color, BufferedImage> GLOWS = new ConcurrentHashMap<>();

    private SoftLight() { }

    /** Soft light as a stretched picture: much cheaper than a gradient in every frame. */
    static void paint(Graphics2D g, Color color, double x, double y, double rx, double ry, double alpha) {
        if (alpha <= 0.01) {
            return;
        }
        BufferedImage picture = GLOWS.computeIfAbsent(color, c -> picture(c, 128));
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.SrcOver.derive((float) Math.min(1, alpha)));
        stretch(g, picture, x, y, rx * 2, ry * 2);
        g.setComposite(old);
    }

    private static void drawAt(Graphics2D g, BufferedImage picture, double x, double y, double w, double h) {
        g.drawImage(picture, new AffineTransform(w / picture.getWidth(), 0, 0, h / picture.getHeight(), x - w / 2, y - h / 2), null);
    }

    /** The same for a soft light or shadow. */
    static void stretch(Graphics2D g, BufferedImage picture, double x, double y, double w, double h) {
        Object before = GlowAtlas.asItIs(g);
        drawAt(g, picture, x, y, w, h);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, before);
    }

    static BufferedImage picture(Color c, int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = img.createGraphics();
        g.setPaint(new RadialGradientPaint(new Point2D.Double(size / 2.0, size / 2.0), size / 2f, new float[]{0f, 0.35f, 1f},
                new Color[]{Theme.alpha(c, 1f), Theme.alpha(c, 0.42f), Theme.alpha(c, 0f)}));
        g.fillRect(0, 0, size, size);
        g.dispose();
        return img;
    }
}
