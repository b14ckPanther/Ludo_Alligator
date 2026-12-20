package View.screens;

import View.ui.Anim;
import View.ui.Theme;

import javax.swing.SwingUtilities;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * What is behind the guide: the room picture, darker, with a little light
 * in the color of the chapter. The room stands still here, so it is drawn
 * once into a picture, and once more per light color. The picture for a new
 * color is made in the background; when it is ready it fades in over the
 * old one, so turning a page never waits for it.
 */
final class GuideBackdrop {
    private static final ExecutorService MAKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "guide-backdrop");
        t.setDaemon(true);
        return t;
    });

    private final HomeRoom room;
    private final Runnable repaint;
    /** The room with the dark shade, without a light; made on the event thread. */
    private BufferedImage base;
    private String baseKey = "";
    /** The base with the light of a color, per color; only the last few are kept. */
    private final Map<Integer, BufferedImage> lit = new LinkedHashMap<>(4, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Integer, BufferedImage> eldest) {
            return size() > 3;
        }
    };
    private Color light;
    /** The light that fades out while the new one comes (in goes from 0 to 1). */
    private Color before;
    private float in = 1;
    private Anim.Tween fade;
    private Integer making;

    GuideBackdrop(HomeRoom room, Color light, Runnable repaint) {
        this.room = room;
        this.light = light;
        this.before = light;
        this.repaint = repaint;
    }

    /** The light changes to this color. */
    void light(Color next) {
        if (next.equals(light)) {
            return;
        }
        if (fade != null) {
            fade.cancel();
        }
        // what is seen most at this moment is what fades out
        before = in >= 0.5f ? light : before;
        light = next;
        in = 0;
        if (lit.containsKey(next.getRGB())) {
            fadeIn();
        }
        repaint.run();
    }

    private void fadeIn() {
        fade = Anim.run(500, Anim.Ease.OUT_CUBIC, t -> {
            in = (float) t;
            repaint.run();
        });
    }

    void paint(Graphics2D g, int w, int h) {
        double scale = g.getTransform().getScaleX();
        if (!room.settled()) {
            // the picture is still coming in: draw it as it is now
            room.setBounds(0, 0, w, h);
            room.paint(g);
            shade(g, w, h, light);
            return;
        }
        String key = w + "x" + h + "@" + scale;
        if (!key.equals(baseKey)) {
            base = makeBase(w, h, scale);
            baseKey = key;
            lit.clear();
            making = null;
        }
        BufferedImage now = lit.get(light.getRGB());
        BufferedImage old = lit.get(before.getRGB());
        if (now == null && old == null) {
            // the very first picture: made right away
            now = withLight(base, w, h, scale, light);
            lit.put(light.getRGB(), now);
            in = 1;
        } else if (now == null) {
            make(key, w, h, scale, light);
        }
        AffineTransform back = AffineTransform.getScaleInstance(1 / scale, 1 / scale);
        if (now == null || in < 1) {
            g.drawImage(old != null ? old : base, back, null);
        }
        if (now != null && in > 0) {
            Graphics2D gi = (Graphics2D) g.create();
            if (in < 1) {
                gi.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, in));
            }
            gi.drawImage(now, back, null);
            gi.dispose();
        }
    }

    /** Makes the picture for a color in the background, then fades it in. */
    private void make(String key, int w, int h, double scale, Color of) {
        if (making != null && making == of.getRGB()) {
            return;
        }
        making = of.getRGB();
        BufferedImage from = base;
        MAKER.execute(() -> {
            BufferedImage made = withLight(from, w, h, scale, of);
            SwingUtilities.invokeLater(() -> {
                if (!key.equals(baseKey) || making == null || making != of.getRGB()) {
                    return;
                }
                making = null;
                lit.put(of.getRGB(), made);
                if (of.equals(light)) {
                    fadeIn();
                }
                repaint.run();
            });
        });
    }

    /** Lets go of the pictures, when the guide is closed. */
    void forget() {
        base = null;
        baseKey = "";
        lit.clear();
        making = null;
    }

    private BufferedImage makeBase(int w, int h, double scale) {
        BufferedImage image = new BufferedImage(Math.max(1, (int) Math.ceil(w * scale)),
                Math.max(1, (int) Math.ceil(h * scale)), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.scale(scale, scale);
        room.setBounds(0, 0, w, h);
        room.paint(g);
        Graphics2D gd = Theme.quality(g);
        gd.setColor(new Color(4, 14, 18, 172));
        gd.fill(new Rectangle2D.Double(0, 0, w, h));
        gd.dispose();
        g.dispose();
        return image;
    }

    /** The base with the light of a color over it. Only reads the base, so it can run on any thread. */
    private static BufferedImage withLight(BufferedImage base, int w, int h, double scale, Color of) {
        BufferedImage image = new BufferedImage(base.getWidth(), base.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.drawImage(base, 0, 0, null);
        g.scale(scale, scale);
        light(g, w, h, of);
        g.dispose();
        return image;
    }

    /** The dark shade and the light, drawn straight (while the room picture is still coming in). */
    private static void shade(Graphics2D g0, int w, int h, Color of) {
        Graphics2D g = Theme.quality(g0);
        g.setColor(new Color(4, 14, 18, 172));
        g.fill(new Rectangle2D.Double(0, 0, w, h));
        g.dispose();
        light(g0, w, h, of);
    }

    private static void light(Graphics2D g0, int w, int h, Color of) {
        Graphics2D g = Theme.quality(g0);
        float r = (float) (Math.max(w, h) * 0.6);
        g.setPaint(new RadialGradientPaint(new Point2D.Double(w * 0.3, h * 0.5), r, new float[]{0f, 1f},
                new Color[]{Theme.alpha(of, 0.13f), Theme.alpha(of, 0f)}));
        g.fill(new Rectangle2D.Double(0, 0, w, h));
        g.dispose();
    }
}
