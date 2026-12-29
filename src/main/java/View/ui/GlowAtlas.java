package View.ui;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.util.IdentityHashMap;
import java.util.Map;

/**
 * Soft lights (glows, shadows, dots) drawn fast. A light is one small
 * picture; this keeps it in 64 strengths, from almost clear to full, side by
 * side in one bigger picture. A light of any strength is then one copy of a
 * part of that picture: the drawing settings never change between lights,
 * so the graphics card gets them one after the other without having to stop
 * and switch. Changing the see-through value for every light, as before, made
 * each of them cost much more than the light itself.
 */
public final class GlowAtlas {
    private static final int LEVELS = 64;
    private static final int GRID = 8;
    private static final Map<BufferedImage, GlowAtlas> MADE = new IdentityHashMap<>();

    private final BufferedImage atlas;
    private final int cell;

    private GlowAtlas(BufferedImage light) {
        cell = light.getWidth();
        atlas = new BufferedImage(cell * GRID, cell * GRID, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = atlas.createGraphics();
        for (int level = 1; level < LEVELS; level++) {
            g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, level / (float) (LEVELS - 1)));
            g.drawImage(light, (level % GRID) * cell, (level / GRID) * cell, null);
        }
        g.dispose();
    }

    /** The light {@code light} (a square picture, made once and kept) in all its strengths. */
    public static synchronized GlowAtlas of(BufferedImage light) {
        return MADE.computeIfAbsent(light, GlowAtlas::new);
    }

    /**
     * Draws the light over {@code x, y, w, h} with strength {@code alpha} (0-1). The
     * coordinates are those of {@code g}; use {@link #pixels} to draw in screen pixels.
     */
    public void draw(Graphics2D g, double x, double y, double w, double h, double alpha) {
        int level = (int) Math.round(Math.max(0, Math.min(1, alpha)) * (LEVELS - 1));
        if (level <= 0 || w < 0.5 || h < 0.5) {
            return;
        }
        int sx = (level % GRID) * cell;
        int sy = (level / GRID) * cell;
        int x1 = (int) Math.round(x);
        int y1 = (int) Math.round(y);
        int x2 = (int) Math.round(x + w);
        int y2 = (int) Math.round(y + h);
        if (x2 <= x1 || y2 <= y1) {
            return;
        }
        Object before = asItIs(g);
        g.drawImage(atlas, x1, y1, x2, y2, sx, sy, sx + cell, sy + cell, null);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, before);
    }

    /** Lets go of the lights of the screens that were left. A light that is used again is made again at once. */
    public static synchronized void letGo() {
        MADE.clear();
    }

    /** Like {@link #draw}, but exactly at this place and in this size, for small lights that move slowly. */
    public void drawExactly(Graphics2D g, double x, double y, double w, double h, double alpha) {
        int level = (int) Math.round(Math.max(0, Math.min(1, alpha)) * (LEVELS - 1));
        if (level <= 0 || w <= 0 || h <= 0) {
            return;
        }
        int sx = (level % GRID) * cell;
        int sy = (level / GRID) * cell;
        AffineTransform still = g.getTransform();
        Object before = asItIs(g);
        g.translate(x, y);
        g.scale(w / cell, h / cell);
        g.drawImage(atlas, 0, 0, cell, cell, sx, sy, sx + cell, sy + cell, null);
        g.setTransform(still);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, before);
    }

    /**
     * Lights are soft already, so {@code g} copies them without smoothing them again: nobody sees a difference, and
     * on a Mac the graphics card then gets all of them in one go. Returns the setting to put back afterwards.
     */
    public static Object asItIs(Graphics2D g) {
        Object before = g.getRenderingHint(RenderingHints.KEY_INTERPOLATION);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        return before == null ? RenderingHints.VALUE_INTERPOLATION_BILINEAR : before;
    }

    /**
     * A copy of {@code g} that draws in screen pixels (2 per point on sharp screens), so
     * lights land on whole screen pixels and still move smoothly. Lights drawn with it are
     * given in the coordinates of {@code g} times {@link #scale}. Dispose it after use.
     */
    public static Graphics2D pixels(Graphics2D g) {
        Graphics2D p = (Graphics2D) g.create();
        double s = scale(g);
        p.scale(1 / s, 1 / s);
        p.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return p;
    }

    /** Screen pixels per point of {@code g}. */
    public static double scale(Graphics2D g) {
        return Math.max(1, g.getTransform().getScaleX());
    }

    /** A round soft light. */
    public static BufferedImage soft(int rgb) {
        int size = 96;
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                double d = Math.hypot(x - size / 2.0 + 0.5, y - size / 2.0 + 0.5) / (size / 2.0);
                double a = d >= 1 ? 0 : Math.pow(1 - d, 1.7);
                img.setRGB(x, y, (int) Math.round(a * 255) << 24 | rgb);
            }
        }
        return img;
    }
}
