package View;

import Model.PlayerColor;
import View.ui.Theme;

import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.Ellipse2D;
import java.awt.geom.GeneralPath;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;

/**
 * Window and dock icon: the alligator captain picture in images/app-icon.png.
 * If the picture can't be read, the old icon drawn in code is used, so the game always has one.
 */
public final class AppIcon {
    private static final String PICTURE = "/images/app-icon.png";
    private static final Map<Integer, BufferedImage> SIZES = new HashMap<>();
    private static BufferedImage picture;
    private static boolean loaded;

    private AppIcon() { }

    /** The icon at size x size pixels; each size is made once. */
    public static synchronized BufferedImage render(int size) {
        return SIZES.computeIfAbsent(size, s -> {
            BufferedImage art = picture();
            return art != null ? scale(art, s) : drawn(s);
        });
    }

    private static BufferedImage picture() {
        if (!loaded) {
            loaded = true;
            try (InputStream in = AppIcon.class.getResourceAsStream(PICTURE)) {
                picture = in == null ? null : ImageIO.read(in);
            } catch (IOException e) {
                picture = null;
            }
        }
        return picture;
    }

    /** Halves the picture step by step, so small sizes stay sharp instead of grainy. */
    private static BufferedImage scale(BufferedImage art, int size) {
        BufferedImage img = art;
        int w = art.getWidth();
        do {
            w = Math.max(size, w / 2);
            BufferedImage next = new BufferedImage(w, w, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(img, 0, 0, w, w, null);
            g.dispose();
            img = next;
        } while (w > size);
        return img;
    }

    /** The old icon, drawn in code: four colored triangles with a piece in the middle. */
    static BufferedImage drawn(int size) {
        BufferedImage img = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = Theme.quality(img.getGraphics());
        double s = size;
        double r = s * 0.22;
        g.setPaint(new GradientPaint(0, 0, Theme.INK_3, 0, (float) s, Theme.INK));
        g.fill(new RoundRectangle2D.Double(0, 0, s, s, r, r));
        double c = s / 2;
        double m = s * 0.16;
        PlayerColor[] order = {PlayerColor.RED, PlayerColor.GREEN, PlayerColor.YELLOW, PlayerColor.BLUE};
        double[][] corners = {{m, m}, {s - m, m}, {s - m, s - m}, {m, s - m}};
        for (int i = 0; i < 4; i++) {
            double[] a = corners[(i + 3) % 4];
            double[] b = corners[i];
            GeneralPath tri = new GeneralPath();
            tri.moveTo(a[0], a[1]);
            tri.lineTo(b[0], b[1]);
            tri.lineTo(c, c);
            tri.closePath();
            g.setColor(Theme.player(order[i]));
            g.fill(tri);
        }
        double tr = s * 0.17;
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(new Ellipse2D.Double(c - tr, c - tr + s * 0.03, tr * 2, tr * 2));
        g.setPaint(new RadialGradientPaint(new Point2D.Double(c - tr * 0.4, c - tr * 0.4), (float) (tr * 1.8),
                new float[]{0, 1}, new Color[]{Color.WHITE, Theme.SLAB}));
        g.fill(new Ellipse2D.Double(c - tr, c - tr, tr * 2, tr * 2));
        g.dispose();
        return img;
    }
}
