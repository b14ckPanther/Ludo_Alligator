package View.ui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsDevice;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Discs and straight lines with smooth edges for things that move. The graphics card stretches a small
 * picture to the right place, so the processor doesn't work out the edge again in every frame.
 */
public final class SoftShapes {
    private static final int MOST = 48;
    /** A disc of fewer pixels than this is drawn faster than its picture is moved. */
    private static final int SMALL = 48;
    private static final Map<Long, BufferedImage> PICTURES = new LinkedHashMap<>(16, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, BufferedImage> eldest) {
            return size() > MOST;
        }
    };

    private SoftShapes() { }

    /** A filled disc or oval in this color; {@code alpha} from 0 to 1. */
    public static void disc(Graphics2D g, Color color, double alpha, double cx, double cy, double rx, double ry) {
        double pixels = Math.max(rx, ry) * 2 * Math.abs(g.getTransform().getScaleX());
        if (pixels < SMALL || !onScreen(g)) {
            g.setColor(Theme.alpha(color, (float) Math.max(0, Math.min(1, alpha))));
            g.fill(new Ellipse2D.Double(cx - rx, cy - ry, rx * 2, ry * 2));
            return;
        }
        // near the size it has on the screen, so its edge is as sharp as a drawn one
        int size = 16;
        while (size < pixels && size < 512) {
            size *= 2;
        }
        int side = size;
        BufferedImage picture;
        synchronized (PICTURES) {
            picture = PICTURES.computeIfAbsent((long) size << 32 | color.getRGB() & 0xFFFFFFL, k -> makeDisc(color, side));
        }
        double sx = rx * 2 / size;
        double sy = ry * 2 / size;
        draw(g, picture, alpha, new AffineTransform(sx, 0, 0, sy, cx - rx - 2 * sx, cy - ry - 2 * sy));
    }

    private static BufferedImage makeDisc(Color color, int size) {
        BufferedImage picture = new BufferedImage(size + 4, size + 4, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = Theme.quality(picture.createGraphics());
        g.setColor(new Color(color.getRGB() & 0xFFFFFF));
        g.fill(new Ellipse2D.Double(2, 2, size, size));
        g.dispose();
        return picture;
    }

    /**
     * A white bar: it starts at (x, y), runs along (alongX, alongY) and is (wideX, wideY) thick. Its two long sides
     * are smooth.
     */
    public static void whiteBar(Graphics2D g, double x, double y, double alongX, double alongY, double wideX, double wideY) {
        if (!onScreen(g)) {
            Path2D.Double bar = new Path2D.Double();
            bar.moveTo(x, y);
            bar.lineTo(x + alongX, y + alongY);
            bar.lineTo(x + alongX + wideX, y + alongY + wideY);
            bar.lineTo(x + wideX, y + wideY);
            bar.closePath();
            g.setColor(Color.WHITE);
            g.fill(bar);
            return;
        }
        int thick = (int) Math.max(1, Math.round(Math.hypot(wideX, wideY) * Math.abs(g.getTransform().getScaleX())));
        BufferedImage picture;
        synchronized (PICTURES) {
            picture = PICTURES.computeIfAbsent(-1L - thick, k -> makeBar(thick));
        }
        double w = picture.getWidth();
        draw(g, picture, 1, new AffineTransform(alongX / w, alongY / w, wideX / thick, wideY / thick,
                x - 2 * wideX / thick, y - 2 * wideY / thick));
    }

    private static BufferedImage makeBar(int thick) {
        BufferedImage picture = new BufferedImage(8, thick + 4, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = picture.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 2, 8, thick);
        g.dispose();
        return picture;
    }

    private static void draw(Graphics2D g, BufferedImage picture, double alpha, AffineTransform at) {
        Graphics2D c = (Graphics2D) g.create();
        float whole = g.getComposite() instanceof AlphaComposite a ? a.getAlpha() : 1;
        c.setComposite(AlphaComposite.SrcOver.derive((float) Math.max(0, Math.min(1, alpha)) * whole));
        c.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        c.drawImage(picture, at, null);
        c.dispose();
    }

    private static boolean onScreen(Graphics2D g) {
        return g.getDeviceConfiguration().getDevice().getType() == GraphicsDevice.TYPE_RASTER_SCREEN;
    }
}
