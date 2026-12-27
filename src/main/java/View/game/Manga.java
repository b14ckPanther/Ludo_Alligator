package View.game;

import Model.Player;
import Model.PlayerColor;
import View.ui.Anim;
import View.ui.StillFrame;
import View.ui.Theme;
import View.ui.Words;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.Shape;
import java.awt.font.FontRenderContext;
import java.awt.font.TextLayout;
import java.awt.geom.AffineTransform;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Random;
import java.util.function.Consumer;

/** What the big scenes over the board are drawn with: faces, cuts, speed lines and leaning letters. */
final class Manga {
    static final Color GOLD = new Color(0xFFC85A);
    static final Color INK = new Color(14, 7, 4);

    private Manga() { }

    /** Where the bright eye and the middle of the face are in the picture of a player, as parts of it. */
    record Eye(double x, double y, double middleX, double middleY) {
        static Eye of(PlayerColor color) {
            return switch (color) {
                case RED -> new Eye(0.38, 0.30, 0.49, 0.42);
                case GREEN -> new Eye(0.27, 0.42, 0.45, 0.42);
                case YELLOW -> new Eye(0.40, 0.38, 0.50, 0.38);
                case BLUE -> new Eye(0.66, 0.40, 0.52, 0.44);
            };
        }
    }

    static void face(Graphics2D g, Shape clip, PlayerColor color, boolean flip, double x, double y, double zoom,
                             float grey, int w, int h) {
        Eye eye = Eye.of(color);
        picture(g, clip, CaptureCutIn.face(color, "attack"), eye.middleX, eye.middleY, x, y, zoom, flip, Theme.player(color),
                grey, w, h);
    }

    /**
     * A picture that fills the shape: the point (fx, fy) of it, as parts of the picture, lies at (x, y) when the
     * picture is big enough for that. It is never smaller than the window is high.
     */
    static void picture(Graphics2D g0, Shape clip, BufferedImage f, double fx, double fy, double x, double y,
                                double zoom, boolean flip, Color tint, float grey, int w, int h) {
        Rectangle2D box = clip.getBounds2D().createIntersection(new Rectangle2D.Double(0, 0, w, h));
        double mx = flip ? 1 - fx : fx;
        double k = Math.max(box.getWidth() / f.getWidth(), h / (double) f.getHeight()) * zoom;
        double wide = f.getWidth() * k;
        double high = f.getHeight() * k;
        // moved back a little when the side of the picture would show
        double px = Math.max(box.getMaxX() - wide, Math.min(box.getX(), x - mx * wide));
        double py = Math.max(h - high, Math.min(0, y - fy * high));
        Graphics2D g = (Graphics2D) g0.create();
        g.clip(clip);
        AffineTransform at = AffineTransform.getTranslateInstance(flip ? px + wide : px, py);
        at.scale(flip ? -k : k, k);
        g.drawImage(f, at, null);
        g.setPaint(new LinearGradientPaint(0, 0, 0, h, new float[]{0, 0.45f, 1},
                new Color[]{Theme.alpha(tint, 0.12f), Theme.alpha(tint, 0), Theme.alpha(tint, 0.32f)}));
        g.fill(clip);
        if (grey > 0) {
            g.setColor(Theme.alpha(new Color(12, 8, 8), grey));
            g.fill(clip);
        }
        g.dispose();
    }

    /** Dark at the bottom, so the letters can be read on every face. */
    static void shade(Graphics2D g0, Shape clip, double from, int h) {
        Graphics2D g = (Graphics2D) g0.create();
        g.clip(clip);
        g.setPaint(new LinearGradientPaint(0, (float) from, 0, h, new float[]{0, 1},
                new Color[]{new Color(8, 4, 2, 0), new Color(8, 4, 2, 228)}));
        g.fill(clip);
        g.dispose();
    }

    /** Speed lines that point at a face. */
    static void rays(Graphics2D g0, Shape clip, double x, double y, int h, long seed) {
        Graphics2D g = (Graphics2D) g0.create();
        g.clip(clip);
        Random r = new Random(seed);
        double far = h * 2.2;
        for (int i = 0; i < 80; i++) {
            double a = r.nextDouble() * Math.PI * 2;
            double from = h * 0.49 * (1 + r.nextDouble() * 0.5);
            double thin = 0.002 + r.nextDouble() * 0.007;
            g.setColor(new Color(1f, 0.95f, 0.85f, 0.2f + 0.35f * r.nextFloat()));
            g.fill(shape(x + Math.cos(a) * from * 1.3, y + Math.sin(a) * from, x + Math.cos(a - thin) * far,
                    y + Math.sin(a - thin) * far, x + Math.cos(a + thin) * far, y + Math.sin(a + thin) * far));
        }
        g.dispose();
    }

    /** The cut between two pictures: black outside, then gold, and white in the middle. */
    static void slash(Graphics2D g, double x0, double y0, double x1, double y1, double thick) {
        double a = Math.atan2(y1 - y0, x1 - x0);
        double nx = -Math.sin(a);
        double ny = Math.cos(a);
        double mx = (x0 + x1) / 2;
        double my = (y0 + y1) / 2;
        double b = thick * 1.6;
        g.setColor(INK);
        g.fill(shape(x0 - nx * b, y0 - ny * b, x1 - nx * b, y1 - ny * b, x1 + nx * b, y1 + ny * b, x0 + nx * b, y0 + ny * b));
        g.setColor(GOLD);
        g.fill(shape(x0, y0, mx - nx * thick, my - ny * thick, x1, y1, mx + nx * thick, my + ny * thick));
        double c = thick * 0.35;
        g.setColor(Color.WHITE);
        g.fill(shape(x0, y0, mx - nx * c, my - ny * c, x1, y1, mx + nx * c, my + ny * c));
    }

    static Color bright(Player player) {
        return Theme.mix(Theme.player(player.color()), Color.WHITE, 0.28f);
    }

    /** Manga letters that lean: {@code side} 0 begins at x, 1 ends there and 0.5 has its middle there. */
    static Shape letters(String text, double size, double x, double y, double side, double most) {
        String said = Words.name(text).toUpperCase(Locale.ROOT);
        Font font = Words.fontFor(Theme.manga((float) size), said);
        Shape outline = new TextLayout(said, font, new FontRenderContext(null, true, true)).getOutline(null);
        Rectangle2D box = outline.getBounds2D();
        double k = Math.min(1, most / box.getWidth());
        AffineTransform at = AffineTransform.getTranslateInstance(x - box.getWidth() * k * side, y);
        at.scale(k, k);
        at.shear(-0.12, 0);
        at.translate(-box.getX(), 0);
        return at.createTransformedShape(outline);
    }

    static void ink(Graphics2D g, Shape letters, double line, Color color) {
        g.setStroke(new BasicStroke((float) line, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(INK);
        g.draw(letters);
        g.setColor(color);
        g.fill(letters);
    }

    static void half(Graphics2D g, StillFrame still, double x, int w, int h, Consumer<Graphics2D> painter) {
        g.translate(x, 0);
        still.paint(g, w, h, raw -> {
            Graphics2D gs = Theme.quality(raw);
            painter.accept(gs);
            gs.dispose();
        });
        g.translate(-x, 0);
    }

    /** Under a picture that shakes, so the board doesn't show at its edge. */
    static void dark(Graphics2D g, int w, int h) {
        g.setColor(INK);
        g.fillRect(0, 0, w, h);
    }

    static void flash(Graphics2D g, double white, int w, int h) {
        if (white > 0.01) {
            g.setColor(Theme.alpha(Color.WHITE, (float) Math.min(1, white)));
            g.fillRect(0, 0, w, h);
        }
    }

    static Shape shape(double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        path.closePath();
        return path;
    }

    /** Big golden words that come down on the picture. */
    static void slam(Graphics2D g, Shape words, double since, double line) {
        double big = 1 + 1.4 * (1 - Anim.Ease.OUT_CUBIC.apply(Anim.clamp01(since / 0.12)));
        Rectangle2D box = words.getBounds2D();
        AffineTransform at = AffineTransform.getTranslateInstance(box.getCenterX(), box.getCenterY());
        at.scale(big, big);
        at.translate(-box.getCenterX(), -box.getCenterY());
        ink(g, at.createTransformedShape(words), line, GOLD);
    }
}
